package com.retrotv.app

import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Jogo compactado que precisa ser aberto antes de jogar: qualquer .7z, e CD de PlayStation em .zip. */
object Pacote {
    /** O que tirar de dentro: [arquivos] = caminho dentro do pacote -> nome na pasta de jogos. */
    class Dentro(val plataforma: Plataforma, val arquivos: Map<String, String>, val tamanho: Long, val virarZip: Boolean = false,
        /** Bytes do pacote que não viram jogo na lista: se for bastante coisa, o pacote não é apagado. */
        val sobra: Long = 0)

    private class Item(val nome: String, val tamanho: Long) {
        val curto = nome.replace('\\', '/').substringAfterLast('/')
        val ext = curto.substringAfterLast('.', "").lowercase()
    }

    private val jaVistos = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<Dentro>>()

    /** Só estes podem ser jogo ou pacote de jogo. Um .apk, .docx ou .jar também é zip por dentro, mas NUNCA é nosso. */
    private val possiveis = setOf("", "zip", "7z", "rar", "bin") + Plataforma.entries.flatMap { it.extensoes }

    /** .md também é a extensão de textos (README.md): jogo de Mega Drive tem "SEGA" no começo, ou ao menos não é texto. */
    fun ehMega(ext: String, tamanho: Long, comeco: InputStream): Boolean {
        if (ext != "md" && ext != "bin") return true
        if (tamanho < 32 * 1024) return false
        val b = ByteArray(0x200); var n = 0
        while (n < b.size) { val r = comeco.read(b, n, b.size - n); if (r < 0) return false; n += r }
        return "SEGA" in String(b, 0x100, 0x20, Charsets.ISO_8859_1) || (ext == "md" && b.any { it == 0.toByte() })
    }
    fun ehMega(f: File) = runCatching { f.inputStream().use { ehMega(f.extension.lowercase(), f.length(), it) } }.getOrDefault(false)
    /** Os .md e .bin deste .zip que não são jogo de Mega Drive (textos e outros). */
    fun naoJogos(z: ZipFile): Set<String> = z.entries().asSequence().filter { e -> !e.isDirectory && e.name.substringAfterLast('.').lowercase() in setOf("md", "bin") }
        .filter { e -> !runCatching { z.getInputStream(e).use { ehMega(e.name.substringAfterLast('.').lowercase(), e.size, it) } }.getOrDefault(false) }.map { it.name }.toSet()

    /**
     * O tipo de verdade, pelos primeiros bytes. Quando o site não manda o nome, o app Downloader
     * salva o .zip como "output.bin": pelo nome pareceria Mega Drive, mas é um pacote.
     */
    fun tipo(f: File): String {
        val ext = f.extension.lowercase()
        if (ext !in possiveis) return ext
        val c = ByteArray(6)
        val lidos = runCatching { f.inputStream().use { it.read(c) } }.getOrDefault(0)
        if (lidos < 6) return ext
        fun b(i: Int) = c[i].toInt() and 0xFF
        return when {
            b(0) == 0x50 && b(1) == 0x4B && b(2) == 3 && b(3) == 4 -> "zip"
            b(0) == 0x37 && b(1) == 0x7A && b(2) == 0xBC && b(3) == 0xAF && b(4) == 0x27 && b(5) == 0x1C -> "7z"
            b(0) == 0x52 && b(1) == 0x61 && b(2) == 0x72 && b(3) == 0x21 -> "rar"
            else -> ext
        }
    }

    /** Pacote com nome errado (output.bin): abre e o jogo ganha o nome de verdade, que traz capa e título. */
    fun disfarcado(f: File) = tipo(f).let { it in setOf("zip", "7z", "rar") && it != f.extension.lowercase() }

    fun dentro(f: File): Dentro? {
        if (tipo(f) !in setOf("7z", "zip")) return null
        // a lista é conferida de tempos em tempos: olha cada arquivo uma vez só
        return jaVistos.getOrPut("${f.path}|${f.length()}|${f.lastModified()}") { java.util.Optional.ofNullable(runCatching { olhar(f) }
            .onFailure { android.util.Log.w("RetroTV", "não abriu ${f.name}: $it") }.getOrNull()) }.orElse(null)
    }

    private fun olhar(f: File): Dentro? {
        val sete = tipo(f) == "7z"
        val fora = if (sete) emptySet() else ZipFile(f).use(::naoJogos)
        val itens = (if (sete) SevenZFile.builder().setFile(f).get().use { z -> z.entries.filter { !it.isDirectory }.map { Item(it.name, it.size) } }
            else ZipFile(f).use { z -> z.entries().asSequence().filter { !it.isDirectory }.map { Item(it.name, it.size) }.toList() })
            .filter { it.curto.isNotEmpty() && !it.curto.startsWith(".") }
        fun leva(p: Plataforma, l: List<Item>) = Dentro(p, l.associate { it.nome to it.curto }, l.sumOf { it.tamanho }, sobra = itens.sumOf { it.tamanho } - l.sumOf { it.tamanho })
        if (itens.any { it.ext in setOf("cue", "chd", "pbp") })
            return leva(Plataforma.PS1, itens.filter { it.ext in setOf("cue", "chd", "pbp", "m3u", "bin", "img") })
        fun serve(i: Item, p: Plataforma) = i.ext in p.extensoes && i.ext != "bin" && i.nome !in fora && (i.ext != "md" || i.tamanho >= 32 * 1024)
        if (!sete && !disfarcado(f)) return null   // os outros .zip abrem direto, sem descompactar
        val p = Plataforma.entries.firstOrNull { p -> p != Plataforma.ARCADE && p != Plataforma.PS1 && itens.any { serve(it, p) } }
        if (p != null) {
            // várias versões do mesmo jogo no pacote: fica só a melhor (português primeiro)
            val jogos = itens.filter { serve(it, p) }.groupBy { Nomes.chave(it.curto.substringBeforeLast('.')) }
                .map { (_, l) -> l.minBy { i -> if (Nomes.emPortugues(i.curto)) 0 else listOf("USA", "(U)", "World", "Europe", "(E)").indexOfFirst { it in i.curto }.let { if (it < 0) 9 else it + 1 } } }
            return leva(p, jogos)
        }
        itens.singleOrNull()?.takeIf { it.ext == "bin" && it.nome !in fora && it.tamanho in 32 * 1024..8L * 1024 * 1024 }?.let { return leva(Plataforma.MEGA, listOf(it)) }
        // arcade: o emulador quer o .zip com o nome curto do jogo
        if (Nomes.arcade.containsKey(f.nameWithoutExtension.lowercase()))
            return Dentro(Plataforma.ARCADE, mapOf("" to f.nameWithoutExtension.lowercase() + ".zip"), itens.sumOf { it.tamanho }, virarZip = true)
        return null
    }

    /** Tira os jogos do pacote para [pasta]. Só aparecem na lista depois de completos. */
    fun abrir(f: File, d: Dentro, pasta: File) {
        pasta.mkdirs()
        check(pasta.usableSpace > d.tamanho + 20L * 1024 * 1024) { "não há espaço livre" }
        val prontos = mutableListOf<Pair<File, File>>()
        try {
            if (d.virarZip) {
                val nome = d.arquivos.values.first(); val tmp = File(pasta, "$nome.copiando"); prontos += tmp to File(pasta, nome)
                ZipOutputStream(tmp.outputStream().buffered(1 shl 16)).use { z ->
                    percorrer(f) { n, i -> z.putNextEntry(ZipEntry(n.replace('\\', '/').substringAfterLast('/'))); i.copyTo(z, 1 shl 16); z.closeEntry() }
                }
            } else {
                percorrer(f) { n, i ->
                    val nome = d.arquivos[n] ?: return@percorrer
                    val tmp = File(pasta, "$nome.copiando"); prontos += tmp to File(pasta, nome)
                    tmp.outputStream().use { o -> i.copyTo(o, 1 shl 16) }
                }
                check(prontos.size == d.arquivos.size) { "pacote incompleto" }
            }
            // o .cue por último: assim o jogo só entra na lista com o CD inteiro
            prontos.sortedBy { it.second.extension.lowercase() in setOf("cue", "m3u") }.forEach { (tmp, fim) -> if (fim.exists()) tmp.delete() else check(tmp.renameTo(fim)) { "não renomeou" } }
        } finally { prontos.forEach { it.first.delete() } }
    }

    private fun percorrer(f: File, cada: (String, InputStream) -> Unit) {
        if (tipo(f) == "7z") SevenZFile.builder().setFile(f).get().use { z ->
            while (true) { val e = z.nextEntry ?: break; if (!e.isDirectory) cada(e.name, z.getInputStream(e)) }
        } else ZipFile(f).use { z -> z.entries().asSequence().filter { !it.isDirectory }.forEach { e -> z.getInputStream(e).use { cada(e.name, it) } } }
    }
}
