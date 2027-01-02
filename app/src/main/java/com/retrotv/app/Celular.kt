package com.retrotv.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Celular como controle: a TV abre uma página no Wi-Fi de casa; o celular entra pelo navegador (código QR) e
 * cada celular vira um jogador. Nada é instalado no celular e nada sai da rede de casa.
 */
object Celular {
    const val PORTA = 8090
    private const val TAG = "RetroTV-Celular"

    data class Aparelho(val chave: String, val nome: String)

    /** Celulares ligados agora, na ordem em que entraram. */
    val ligados = ConcurrentHashMap<String, Aparelho>()
    private val saidas = ConcurrentHashMap<String, OutputStream>()
    private val principal = Handler(Looper.getMainLooper())

    /** Quem ouve celular entrando/saindo (tela de jogos e jogo). */
    val ouvintes = mutableListOf<() -> Unit>()
    /** Os botões do celular entram como botões de verdade na tela da frente do Retro TV; o número do jogador vai no scanCode. */
    private const val MARCA = 0x7700
    private val injetor = android.app.Instrumentation()
    fun vagaDoToque(e: android.view.KeyEvent): Int? = (e.scanCode - MARCA).takeIf { it in 0..3 }

    private var servidor: ServerSocket? = null
    private var pagina = ""

    fun iniciar(c: Context) {
        if (servidor != null) return
        pagina = c.assets.open("celular.html").bufferedReader().readText()
        Thread({
            try {
                val s = ServerSocket(PORTA).also { servidor = it }
                while (true) { val cli = s.accept(); Thread({ atender(cli) }, "celular-cli").start() }
            } catch (e: Exception) { Log.e(TAG, "servidor parou", e); servidor = null }
        }, "celular").start()
    }

    /** Endereço que o celular abre: http://IP-da-TV:8090 */
    fun endereco(): String? {
        val ip = runCatching {
            NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
                .sortedBy { if (it.name.startsWith("wlan") || it.name.startsWith("eth")) 0 else 1 }
                .flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>().firstOrNull { it.isSiteLocalAddress }?.hostAddress
        }.getOrNull() ?: return null
        return "http://$ip:$PORTA"
    }

    /** Avisa o celular qual jogador ele é (número e cor aparecem na tela do celular). */
    private val contado = ConcurrentHashMap<String, Int>()
    fun contarJogador(chave: String, numero: Int) { if (contado.put(chave, numero) == numero) return; saidas[chave]?.let { o -> envio.execute { runCatching { enviar(o, "j $numero") } } } }
    private val envio = java.util.concurrent.Executors.newSingleThreadExecutor()

    private fun avisarMudanca() = principal.post { ouvintes.toList().forEach { it() } }

    private fun atender(s: Socket) {
        var chave: String? = null
        try {
            s.tcpNoDelay = true
            val ent = BufferedInputStream(s.getInputStream())
            val sai = s.getOutputStream()
            val linhas = generateSequence { linha(ent)?.takeIf { it.isNotEmpty() } }.toList()
            val caminho = linhas.firstOrNull()?.split(" ")?.getOrNull(1) ?: return
            val cab = linhas.drop(1).associate { it.substringBefore(":").trim().lowercase() to it.substringAfter(":").trim() }
            if (!caminho.startsWith("/ws") || cab["upgrade"]?.lowercase() != "websocket") {
                val corpo = (if (caminho == "/" || caminho.startsWith("/?")) pagina else "").toByteArray()
                val estado = if (corpo.isEmpty()) "404 Not Found" else "200 OK"
                sai.write("HTTP/1.1 $estado\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nContent-Length: ${corpo.size}\r\nConnection: close\r\n\r\n".toByteArray())
                sai.write(corpo); sai.flush(); return
            }
            val aceite = Base64.encodeToString(MessageDigest.getInstance("SHA-1")
                .digest((cab["sec-websocket-key"] + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()), Base64.NO_WRAP)
            sai.write("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $aceite\r\n\r\n".toByteArray()); sai.flush()
            // o celular manda um sinal a cada 2 s; se sumir (tela apagou, saiu do Wi-Fi), o jogador sai
            s.soTimeout = 7000
            while (true) {
                val msg = quadro(ent, sai) ?: break
                val partes = msg.split(" ")
                when (partes[0]) {
                    "oi" -> {
                        val id = partes.getOrNull(1)?.take(40) ?: "x"
                        val k = "celular:$id"
                        chave?.let { ligados.remove(it); saidas.remove(it) }
                        chave = k
                        val nome = synchronized(this) { if (ligados.isEmpty()) "Celular" else "Celular ${ligados.size + 1}" }
                        saidas[k] = sai; contado.remove(k)
                        ligados[k] = Aparelho(k, nome)
                        Log.i(TAG, "entrou $k (${s.inetAddress.hostAddress})")
                        avisarMudanca()
                    }
                    "d", "u" -> {
                        val k = chave ?: continue
                        val codigo = partes.getOrNull(1)?.toIntOrNull() ?: continue
                        val t = android.os.SystemClock.uptimeMillis()
                        val acao = if (partes[0] == "d") android.view.KeyEvent.ACTION_DOWN else android.view.KeyEvent.ACTION_UP
                        // se outro app estiver na frente, o Android recusa: o celular só comanda o Retro TV
                        runCatching { injetor.sendKeySync(android.view.KeyEvent(t, t, acao, codigo, 0, 0, android.view.KeyCharacterMap.VIRTUAL_KEYBOARD,
                            MARCA + Controle.vagaDe(k), 0, android.view.InputDevice.SOURCE_GAMEPAD)) }
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            chave?.let { if (saidas[it] != null) { ligados.remove(it); saidas.remove(it); contado.remove(it); Log.i(TAG, "saiu $it"); avisarMudanca() } }
            runCatching { s.close() }
        }
    }

    private fun linha(e: InputStream): String? {
        val b = StringBuilder()
        while (true) {
            val c = e.read(); if (c < 0) return if (b.isEmpty()) null else b.toString()
            if (c == '\n'.code) return b.toString().trimEnd('\r')
            b.append(c.toChar()); if (b.length > 4000) return null
        }
    }

    private fun ler(e: InputStream, n: Int): ByteArray {
        val b = ByteArray(n); var i = 0
        while (i < n) { val r = e.read(b, i, n - i); if (r < 0) throw java.io.EOFException(); i += r }
        return b
    }

    /** Lê um quadro do WebSocket; devolve o texto, ou null quando o celular fechou. */
    private fun quadro(e: InputStream, s: OutputStream): String? {
        while (true) {
            val h = ler(e, 2)
            val op = h[0].toInt() and 0x0F
            var n = (h[1].toInt() and 0x7F).toLong()
            if (n == 126L) n = ler(e, 2).let { ((it[0].toInt() and 0xFF) shl 8 or (it[1].toInt() and 0xFF)).toLong() }
            else if (n == 127L) n = ler(e, 8).fold(0L) { a, x -> (a shl 8) or (x.toLong() and 0xFF) }
            if (n > 4096) return null
            val mascara = if (h[1].toInt() and 0x80 != 0) ler(e, 4) else null
            val dados = ler(e, n.toInt())
            if (mascara != null) for (i in dados.indices) dados[i] = (dados[i].toInt() xor mascara[i % 4].toInt()).toByte()
            when (op) {
                0x8 -> return null
                0x9 -> synchronized(s) { s.write(byteArrayOf(0x8A.toByte(), dados.size.toByte())); s.write(dados); s.flush() }
                0x1 -> return String(dados)
            }
        }
    }

    private fun enviar(s: OutputStream, t: String) {
        val b = t.toByteArray()
        synchronized(s) { s.write(byteArrayOf(0x81.toByte(), b.size.toByte())); s.write(b); s.flush() }
    }
}
