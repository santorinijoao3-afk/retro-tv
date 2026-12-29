package com.retrotv.app

import android.os.Environment
import android.util.Log
import java.io.File
import java.util.zip.ZipFile

/**
 * Jogo solto vira jogo na lista, sem a pessoa mexer em pasta:
 * - arquivos soltos no pendrive (na raiz, numa pasta "Retro"/"RetroTV" ou em RetroTV/jogos);
 * - arquivos baixados na TV (pasta Download, onde o Downloader e o navegador salvam).
 * Cada um é reconhecido pelo tipo e levado para RetroTV/jogos/<console>. No mesmo pendrive é só renomear (instantâneo).
 */
object Organizador {
    private const val TAG = "RetroTV"

    /** Pasta Download da memória interna da TV. */
    fun download(): File = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)

    /** Há algum jogo esperando na pasta Download? (decide se vale criar a pasta RetroTV na memória da TV) */
    fun temJogoBaixado() = soltos(download()).any { plataforma(it) != null }

    /** Organiza tudo que achar; devolve os nomes dos jogos novos. */
    fun organizar(b: Biblioteca, volumes: List<File>): List<String> {
        val origens = buildList {
            add(b.raiz); add(File(b.raiz, "jogos"))
            volumes.forEach { v ->
                add(v)
                v.listFiles().orEmpty().filter { it.isDirectory && it.name.lowercase() in setOf("retro", "retrotv", "retro tv", "jogos", "roms") && it != b.raiz }
                    .forEach { add(it); add(File(it, "jogos")) }
            }
            add(download())
        }.distinct()
        val novos = mutableListOf<String>()
        for (pasta in origens) for (f in soltos(pasta)) {
            val p = plataforma(f) ?: continue
            runCatching {
                val destino = File(b.jogos(p), f.name)
                if (destino.exists()) return@runCatching   // já tem: não duplica
                destino.parentFile?.mkdirs()
                // o CD do PlayStation em .cue leva junto os .bin que ele cita
                val junto = if (f.extension.equals("cue", true)) binsDoCue(f) else emptyList()
                junto.forEach { mover(it, File(b.jogos(p), it.name)) }
                mover(f, destino)
                novos += Nomes.titulo(f.nameWithoutExtension, p)
                Log.i(TAG, "organizou ${f.path} -> ${destino.path}")
            }.onFailure { Log.w(TAG, "não organizou ${f.path}: ${it.message}") }
        }
        return novos
    }

    /** Arquivos prontos (não os que ainda estão baixando) direto dentro da pasta. */
    private fun soltos(pasta: File) = pasta.listFiles().orEmpty().filter {
        it.isFile && !it.name.startsWith(".") && it.length() > 0 &&
            it.extension.lowercase() !in setOf("part", "crdownload", "tmp", "download") &&
            System.currentTimeMillis() - it.lastModified() > 8_000
    }

    /** De qual console é o arquivo, pelo tipo (e, no .zip, pelo que tem dentro). */
    fun plataforma(f: File): Plataforma? {
        val ext = f.extension.lowercase()
        if (ext == "bin") {
            // .bin com .cue do lado é CD de PlayStation (vai junto com o .cue); sozinho e pequeno é Mega Drive
            if (File(f.parentFile, f.nameWithoutExtension + ".cue").exists() || f.parentFile?.listFiles()?.any { it.extension.equals("cue", true) && f.name in it.readText() } == true) return null
            return if (f.length() <= 8L * 1024 * 1024) Plataforma.MEGA else null
        }
        if (ext == "zip") return doZip(f)
        return Plataforma.entries.firstOrNull { p -> p != Plataforma.ARCADE && ext in p.extensoes && (ext != "bin") }
    }

    private fun doZip(f: File): Plataforma? = runCatching {
        ZipFile(f).use { z ->
            val exts = z.entries().asSequence().filter { !it.isDirectory }.map { it.name.substringAfterLast('.', "").lowercase() }.toSet()
            Plataforma.entries.firstOrNull { p -> p != Plataforma.ARCADE && p != Plataforma.PS1 && exts.any { it in p.extensoes && it != "bin" } }
                ?: Plataforma.MEGA.takeIf { "bin" in exts && z.size() == 1 }
                // arcade: o .zip tem o nome curto do jogo (kof98.zip, dino.zip)
                ?: Plataforma.ARCADE.takeIf { Nomes.arcade.containsKey(f.nameWithoutExtension.lowercase()) }
        }
    }.getOrNull()

    private fun binsDoCue(cue: File) = Regex("""FILE\s+"([^"]+)"""", RegexOption.IGNORE_CASE).findAll(runCatching { cue.readText() }.getOrDefault(""))
        .map { File(cue.parentFile, it.groupValues[1]) }.filter { it.isFile }.toList()

    /** Renomeia; se for de um aparelho para outro (Download -> pendrive), copia, confere o tamanho e só então apaga. */
    private fun mover(de: File, para: File) {
        if (de.renameTo(para)) return
        val tmp = File(para.parentFile, para.name + ".copiando")
        de.inputStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o, 1 shl 20) } }
        check(tmp.length() == de.length()) { "cópia incompleta" }
        check(tmp.renameTo(para)) { "não renomeou" }
        de.delete()
    }
}
