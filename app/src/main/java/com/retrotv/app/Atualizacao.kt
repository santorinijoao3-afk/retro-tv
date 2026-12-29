package com.retrotv.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Atualização pelo próprio app: lê um arquivinho (versao.json) publicado junto com o APK no GitHub,
 * baixa o APK novo e abre o instalador do Android (a pessoa só confirma; nenhum app instala escondido).
 */
object Atualizacao {
    data class Nova(val codigo: Int, val nome: String, val apk: String, val novidades: String)

    /** Endereço do versao.json. Vazio = atualização desligada (versão de testes). */
    fun endereco(teste: String?) = teste ?: BuildConfig.ATUALIZACAO

    fun procurar(endereco: String): Nova? = runCatching {
        if (endereco.isBlank()) return null
        val j = JSONObject(baixarTexto(endereco))
        Nova(j.getInt("versionCode"), j.getString("versionName"), j.getString("apk"), j.optString("novidades"))
            .takeIf { it.codigo > BuildConfig.VERSION_CODE }
    }.onFailure { Log.w("RetroTV", "atualização: ${it.message}") }.getOrNull()

    /** Baixa o APK para a memória do app; [progresso] recebe de 0 a 100. */
    fun baixar(c: Context, n: Nova, progresso: (Int) -> Unit): File {
        val destino = File(c.cacheDir, "atualizacao/RetroTV-${n.nome}.apk").apply { parentFile?.mkdirs(); delete() }
        val con = abrir(n.apk)
        val total = con.contentLengthLong
        con.inputStream.use { i -> destino.outputStream().use { o ->
            val buf = ByteArray(1 shl 16); var lido = 0L; var ultimo = -1
            while (true) {
                val k = i.read(buf); if (k < 0) break
                o.write(buf, 0, k); lido += k
                if (total > 0) { val p = (lido * 100 / total).toInt(); if (p != ultimo) { ultimo = p; progresso(p) } }
            }
        } }
        check(total <= 0 || destino.length() == total) { "download incompleto" }
        return destino
    }

    /** O Android pede uma vez que a pessoa libere "instalar apps" para o Retro TV. */
    fun podeInstalar(c: Context) = Build.VERSION.SDK_INT < 26 || c.packageManager.canRequestPackageInstalls()

    fun pedirLiberacao(c: Context) {
        runCatching { c.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun instalar(c: Context, apk: File) {
        val uri = FileProvider.getUriForFile(c, "${c.packageName}.arquivos", apk)
        c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun abrir(endereco: String): HttpURLConnection {
        var url = URL(endereco)
        // o GitHub manda para outro endereço (redirecionamento); segue até 5 vezes
        repeat(5) {
            val con = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000; readTimeout = 30_000; instanceFollowRedirects = false
                setRequestProperty("User-Agent", "RetroTV/${BuildConfig.VERSION_NAME}")
            }
            if (con.responseCode in 300..399) { url = URL(url, con.getHeaderField("Location")); con.disconnect() } else {
                check(con.responseCode == 200) { "HTTP ${con.responseCode}" }
                return con
            }
        }
        error("muitos redirecionamentos")
    }

    private fun baixarTexto(endereco: String) = abrir(endereco).inputStream.bufferedReader().use { it.readText() }
}
