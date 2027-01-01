package com.retrotv.app

import android.os.Environment
import android.util.Log
import java.io.File
import java.util.zip.ZipFile

/**
 * Jogo solto vira jogo na lista, sem a pessoa mexer em pasta:
 * - arquivos soltos no pendrive (na raiz, numa pasta "Retro"/"RetroTV" ou em RetroTV/jogos);
 * - arquivos baixados na TV (Download e suas subpastas, e a pasta Downloader do app Downloader).
 * Cada um é reconhecido pelo tipo e levado para RetroTV/jogos/<console>. No mesmo pendrive é só renomear (instantâneo).
 */
object Organizador {
    private const val TAG = "RetroTV"

    @Volatile private var organizando = false
    /** Jogo sendo descompactado agora (aparece na tela: CD grande demora). */
    val abrindo = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    private fun jaTem(b: Biblioteca, p: Plataforma, f: File) =
        (Pacote.dentro(f)?.arquivos?.values ?: listOf(f.name)).all { File(b.jogos(p), it).exists() }

    private fun abrirPacote(f: File, d: Pacote.Dentro, pasta: File) {
        abrindo.value = f.nameWithoutExtension
        try { Pacote.abrir(f, d, pasta) } finally { abrindo.value = null }
    }
    private fun titulos(d: Pacote.Dentro) = d.arquivos.values.filter { d.plataforma.aceita(it.substringAfterLast('.').lowercase()) }.map { Nomes.titulo(it.substringBeforeLast('.'), d.plataforma) }.distinct()
    /** Arquivos que já deram erro nesta sessão: não insistir sem parar. */
    private val falhou = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /**
     * Arquivos baixados na TV. O app Downloader salva em /sdcard/Downloader (versões antigas) ou em
     * /sdcard/Download/Downloader (novas); o navegador, direto em Download.
     */
    private fun baixados(): List<File> {
        val interna = Environment.getExternalStorageDirectory()
        val pastas = listOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), File(interna, "Downloader"))
        return (soltos(interna) + pastas.flatMap { p -> p.walkTopDown().maxDepth(4).onEnter { !it.name.startsWith(".") }.filter(::pronto).toList() }).distinctBy { it.path }
    }

    /** Há algum jogo baixado esperando? (decide se vale criar a pasta RetroTV na memória da TV) */
    fun temJogoBaixado() = baixados().any { plataforma(it) != null }

    /** Chegou jogo que ainda não está na lista? (o app confere de tempos em tempos, com a lista aberta) */
    fun chegouJogo(b: Biblioteca?, volumes: List<File>): Boolean = !organizando &&
        (if (b == null) baixados() else candidatos(b, volumes)).any { f ->
            f.path !in falhou && plataforma(f)?.let { p -> b == null || !jaTem(b, p, f) } == true
        }

    /** Baixou, mas não dá para abrir: diz o nome e o motivo, em vez de não mostrar nada. */
    fun motivos(b: Biblioteca?): List<Pair<File, String>> = baixados().sortedByDescending { it.lastModified() }.mapNotNull { f -> motivo(b, f)?.let { f to it } }

    private fun motivo(b: Biblioteca?, f: File): String? {
        val p = plataforma(f)
        if (p != null) return when {
            b != null && jaTem(b, p, f) -> "${f.name}: já está na lista."
            f.path in falhou -> "${f.name}: não consegui guardar. Veja se há espaço livre."
            else -> null
        }
        return porTipo(f)
    }

    /** O que a tela "Procurar jogos" mostra: onde olhou, o que achou e o que não entrou. */
    class Relatorio(val novos: List<String>, val pastas: List<Pair<String, String>>, val problemas: List<String>, val outros: List<File>)

    fun procurarTudo(b: Biblioteca?, volumes: List<File>): Relatorio {
        falhou.clear()
        val interna = Environment.getExternalStorageDirectory()
        fun conta(arquivos: List<File>) = when (val n = arquivos.count { plataforma(it) != null }) {
            0 -> if (arquivos.isEmpty()) "vazia" else "nenhum jogo novo"
            1 -> "1 jogo"
            else -> "$n jogos"
        }
        val achados = baixados()
        val pastas = listOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) to "Pasta Download da TV", File(interna, "Downloader") to "Pasta do app Downloader")
            .map { (p, nome) -> nome to if (!p.isDirectory) "não existe" else conta(achados.filter { it.path.startsWith(p.path + "/") }) } +
            (if (volumes.isEmpty()) listOf("Pendrive" to "não conectado") else volumes.map { v -> "Pendrive" to conta(if (b == null) soltos(v) else candidatos(b, volumes).filter { it.path.startsWith(v.path + "/") }) })
        val novos = b?.let { organizar(it, volumes) }.orEmpty()
        val outros = emOutrasPastas(b, volumes)
        return Relatorio(novos, pastas + ("Outras pastas" to when (outros.size) { 0 -> "nenhum jogo novo"; 1 -> "1 jogo"; else -> "${outros.size} jogos" }), motivos(b).map { it.second }, outros)
    }

    /**
     * Jogos em qualquer outra pasta da TV e dos pendrives. Só mostra: podem ser de outro aplicativo,
     * então a pessoa decide, e o Retro TV copia sem mexer no original.
     */
    private fun emOutrasPastas(b: Biblioteca?, volumes: List<File>): List<File> {
        val interna = Environment.getExternalStorageDirectory()
        val pular = setOf("android", "retrotv", "dcim", "pictures", "music", "movies", "alarms", "ringtones", "notifications", "podcasts", "system volume information", "lost.dir")
        return (listOf(interna) + volumes).distinctBy { it.path }.flatMap { v ->
            v.walkTopDown().maxDepth(6).onEnter { it == v || !(it.name.startsWith(".") || it.name.lowercase() in pular) }
                .filter { pronto(it) && !it.extension.equals("bin", true) && plataforma(it) != null }.take(500).toList()
        }.filter { f -> b == null || !jaTem(b, plataforma(f)!!, f) }.distinctBy { it.name }
    }

    /** A pessoa apontou o jogo: copia para a pasta do console (o original fica onde está). Devolve o título. */
    @Synchronized
    fun adicionar(b: Biblioteca, f: File, p: Plataforma): String {
        val pasta = b.jogos(p).apply { mkdirs() }
        Pacote.dentro(f)?.let { d -> if (!jaTem(b, p, f)) abrirPacote(f, d, pasta); return titulos(d).firstOrNull() ?: f.nameWithoutExtension }
        val todos = (if (f.extension.equals("cue", true)) binsDoCue(f) else emptyList()) + f
        val faltam = todos.filter { !File(pasta, it.name).exists() }
        check(b.raiz.usableSpace > faltam.sumOf { it.length() } + 20L * 1024 * 1024) { "não há espaço livre" }
        faltam.forEach { copiar(it, File(pasta, it.name)) }
        Log.i(TAG, "adicionou ${f.path} em ${p.pasta}")
        return Nomes.titulo(f.nameWithoutExtension, p)
    }

    /** Pastas e arquivos para a pessoa escolher (sem ocultos nem fotos e vídeos). */
    fun conteudo(pasta: File): List<File> = pasta.listFiles().orEmpty()
        .filter { !it.name.startsWith(".") && (it.isDirectory || it.extension.lowercase() in setOf("zip", "bin", "rar", "7z", "iso", "img") || Plataforma.entries.any { p -> it.extension.lowercase() in p.extensoes }) }
        .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))

    fun porTipo(f: File): String? =
        when (Pacote.tipo(f)) {
            "rar" -> "${f.name}: o formato .rar não abre aqui. Baixe em .zip, .7z ou o jogo solto."
            "7z" -> "${f.name}: não reconheci um jogo dentro deste .7z."
            "zip" -> "${f.name}: não reconheci um jogo dentro deste .zip."
            "iso", "img" -> "${f.name}: para PlayStation, use .chd, .pbp ou .cue com .bin."
            "bin" -> if (f.length() > 8L * 1024 * 1024 && !temCue(f)) "${f.name}: falta o arquivo .cue deste jogo." else null
            else -> null
        }

    /** Organiza tudo que achar; devolve os nomes dos jogos novos. */
    @Synchronized
    fun organizar(b: Biblioteca, volumes: List<File>): List<String> {
        organizando = true
        try { return organizarTudo(b, volumes) } finally { organizando = false }
    }

    private fun candidatos(b: Biblioteca, volumes: List<File>): List<File> {
        val origens = buildList {
            add(b.raiz); add(File(b.raiz, "jogos"))
            volumes.forEach { v ->
                add(v)
                v.listFiles().orEmpty().filter { it.isDirectory && it.name.lowercase() in setOf("retro", "retrotv", "retro tv", "jogos", "roms") && it != b.raiz }
                    .forEach { add(it); add(File(it, "jogos")) }
            }
        }.distinct()
        // "output.bin" que a versão 1.1.3 guardou fechado na pasta do Mega Drive: abre agora
        val disfarcados = Plataforma.entries.flatMap { soltos(b.jogos(it)) }.filter(Pacote::disfarcado)
        val fora = excluidos(b)
        return (origens.flatMap(::soltos) + baixados() + disfarcados).distinctBy { it.path }.filter { marca(it) !in fora }
    }

    private fun marca(f: File) = "${f.path}|${f.length()}|${f.lastModified()}"
    private fun lista(b: Biblioteca) = File(b.raiz, "excluidos.txt")
    private fun excluidos(b: Biblioteca): Set<String> = runCatching { lista(b).readLines().toSet() }.getOrDefault(emptySet())

    /** Se ficou uma cópia do jogo em Download ou solta no pendrive, ela não recoloca na lista o que a pessoa excluiu. */
    fun naoTrazerDeVolta(b: Biblioteca, j: Jogo) = runCatching {
        val copias = candidatos(b, b.removiveis).filter { f ->
            f != j.arquivo && plataforma(f) == j.plataforma && j.arquivo.name in (Pacote.dentro(f)?.arquivos?.values ?: listOf(f.name))
        }.map(::marca)
        if (copias.isNotEmpty()) Arquivos.gravar(lista(b), (excluidos(b) + copias).joinToString("\n").toByteArray())
    }.onFailure { Log.w(TAG, "excluidos", it) }

    private fun organizarTudo(b: Biblioteca, volumes: List<File>): List<String> {
        val novos = mutableListOf<String>()
        for (f in candidatos(b, volumes)) {
            if (!f.isFile) continue   // já foi junto com o .cue
            val p = plataforma(f) ?: continue
            runCatching {
                Pacote.dentro(f)?.let { d ->
                    // pacote com nome errado que já virou jogo: sai da lista (não abriria)
                    if (jaTem(b, p, f)) { if (Pacote.disfarcado(f)) f.delete(); return@runCatching }
                    abrirPacote(f, d, b.jogos(p))
                    // o jogo já está na lista, fora do pacote; se o pacote tem mais coisas, ele fica
                    if (d.sobra <= 1024 * 1024 || f.path.startsWith(b.raiz.path + "/")) f.delete()
                    novos += titulos(d)
                    Log.i(TAG, "abriu ${f.path} em ${p.pasta}")
                    return@runCatching
                }
                val destino = File(b.jogos(p), f.name)
                if (destino.exists()) return@runCatching   // já tem: não duplica
                destino.parentFile?.mkdirs()
                // o CD do PlayStation em .cue leva junto os .bin que ele cita
                val junto = if (f.extension.equals("cue", true)) binsDoCue(f) else emptyList()
                junto.forEach { mover(it, File(b.jogos(p), it.name)) }
                mover(f, destino)
                novos += Nomes.titulo(f.nameWithoutExtension, p)
                Log.i(TAG, "organizou ${f.path} -> ${destino.path}")
            }.onFailure { falhou += f.path; Log.w(TAG, "não organizou ${f.path}: ${it.message}") }
        }
        return novos
    }

    /** Arquivos prontos (não os que ainda estão baixando) direto dentro da pasta. */
    private fun soltos(pasta: File) = pasta.listFiles().orEmpty().filter(::pronto)

    private fun pronto(f: File) = f.isFile && !f.name.startsWith(".") && f.length() > 0 &&
        f.extension.lowercase() !in setOf("part", "crdownload", "tmp", "download", "copiando") &&
        kotlin.math.abs(System.currentTimeMillis() - f.lastModified()) > 8_000

    private fun temCue(f: File) = File(f.parentFile, f.nameWithoutExtension + ".cue").exists() ||
        f.parentFile?.listFiles()?.any { it.extension.equals("cue", true) && f.name in it.readText() } == true

    /** De qual console é o arquivo, pelo tipo (e, no .zip, pelo que tem dentro). */
    fun plataforma(f: File): Plataforma? {
        val ext = Pacote.tipo(f)
        if (ext == "bin") {
            // .bin com .cue do lado é CD de PlayStation (vai junto com o .cue); sozinho e pequeno é Mega Drive
            if (temCue(f)) return null
            return if (f.length() <= 8L * 1024 * 1024 && Pacote.ehMega(f)) Plataforma.MEGA else null
        }
        if (ext == "7z") return Pacote.dentro(f)?.plataforma
        // com nome errado, só entra se der para abrir (fechado, o emulador não abriria)
        if (ext == "zip") return Pacote.dentro(f)?.plataforma ?: if (Pacote.disfarcado(f)) null else doZip(f)
        if (ext == "md" && !Pacote.ehMega(f)) return null   // README.md e outros textos
        return Plataforma.entries.firstOrNull { p -> p != Plataforma.ARCADE && ext in p.extensoes && (ext != "bin") }
    }

    private fun doZip(f: File): Plataforma? = runCatching {
        ZipFile(f).use { z ->
            val fora = Pacote.naoJogos(z)
            val exts = z.entries().asSequence().filter { !it.isDirectory && it.name !in fora }.map { it.name.substringAfterLast('.', "").lowercase() }.toSet()
            Plataforma.entries.firstOrNull { p -> p != Plataforma.ARCADE && p != Plataforma.PS1 && exts.any { it in p.extensoes && it != "bin" } }
                ?: Plataforma.MEGA.takeIf { "bin" in exts && z.size() == 1 }
                // arcade: o .zip tem o nome curto do jogo (kof98.zip, dino.zip)
                ?: Plataforma.ARCADE.takeIf { Nomes.arcade.containsKey(f.nameWithoutExtension.lowercase()) }
        }
    }.getOrNull()

    fun binsDoCue(cue: File) = Regex("""FILE\s+"([^"]+)"""", RegexOption.IGNORE_CASE).findAll(runCatching { cue.readText() }.getOrDefault(""))
        .map { File(cue.parentFile, it.groupValues[1]) }.filter { it.isFile }.toList()

    /** Renomeia; se for de um aparelho para outro (Download -> pendrive), copia, confere o tamanho e só então apaga. */
    private fun mover(de: File, para: File) {
        if (de.renameTo(para)) return
        copiar(de, para)
        de.delete()
    }

    private fun copiar(de: File, para: File) {
        val tmp = File(para.parentFile, para.name + ".copiando")
        try { de.inputStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o, 1 shl 20) } } }
        catch (e: java.io.IOException) { tmp.delete(); throw e }
        check(tmp.length() == de.length()) { "cópia incompleta" }
        check(tmp.renameTo(para)) { "não renomeou" }
    }
}
