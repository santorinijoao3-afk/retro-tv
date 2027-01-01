package com.retrotv.app

import android.content.Context
import android.os.Environment
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipInputStream

/** Um console. Para incluir outro: núcleo em jniLibs, lista de capas em assets e uma linha aqui. */
enum class Plataforma(
    val pasta: String,
    val nome: String,
    val nucleo: String,
    val pastaSaves: String,
    val extensoes: Set<String>,
    val cor: Long,
    val acervo: String,
    /** O emulador abre o arquivo pelo caminho (CD grande, ou arcade, que precisa do .zip com o nome original). */
    val porCaminho: Boolean = false,
) {
    NES(
        "nes", "Nintendo", "libfceumm_libretro_android.so", "FCEUmm",
        setOf("nes", "fds", "unf", "unif"), 0xFFD0393E,
        "Nintendo_-_Nintendo_Entertainment_System", porCaminho = true,
    ),
    SNES(
        "snes", "Super Nintendo", "libsnes9x_libretro_android.so", "Snes9x",
        setOf("smc", "sfc", "fig", "swc"), 0xFF7A5FD0,
        "Nintendo_-_Super_Nintendo_Entertainment_System",
    ),
    GBA(
        "gba", "Game Boy Advance", "libgpsp_libretro_android.so", "gpSP",
        setOf("gba"), 0xFF2E9E8F,
        "Nintendo_-_Game_Boy_Advance", porCaminho = true,
    ),
    MEGA(
        "megadrive", "Mega Drive", "libgenesis_plus_gx_libretro_android.so", "Genesis Plus GX",
        setOf("md", "gen", "smd", "bin"), 0xFF2F6FDB,
        "Sega_-_Mega_Drive_-_Genesis", porCaminho = true,
    ),
    PS1(
        "ps1", "PlayStation", "libpcsx_rearmed_libretro_android.so", "PCSX-ReARMed",
        setOf("chd", "cue", "pbp", "m3u"), 0xFF4E5D78,
        "Sony_-_PlayStation", porCaminho = true,
    ),
    ARCADE(
        "arcade", "Arcade", "libfbneo_libretro_android.so", "FinalBurn Neo",
        emptySet(), 0xFFE0662F,
        "FBNeo_-_Arcade_Games", porCaminho = true,
    );

    /** Arquivos que aparecem na lista: arcade é sempre .zip; CD não (o .zip seria grande demais para abrir na hora). */
    fun aceita(ext: String) = when (this) {
        ARCADE -> ext == "zip"
        PS1 -> ext in extensoes
        else -> ext == "zip" || ext in extensoes
    }

    companion object {
        fun de(pasta: String?) = entries.firstOrNull { it.pasta == pasta }
    }
}

data class Ficha(val ano: String, val jogadores: String, val resumo: String)

data class Jogo(
    val arquivo: File,
    val plataforma: Plataforma,
    val titulo: String,
    val emPortugues: Boolean,
    val capa: File?,
) {
    val id get() = plataforma.pasta + "/" + arquivo.name
    val base get() = arquivo.nameWithoutExtension
}

/** Pasta RetroTV do pendrive (ou da memória interna da TV, quando não há pendrive e a pessoa baixou jogos na TV). */
class Biblioteca(val raiz: File, val removiveis: List<File> = emptyList()) {
    fun jogos(p: Plataforma) = File(raiz, "jogos/${p.pasta}")
    fun capas(p: Plataforma) = File(raiz, "capas/${p.pasta}")
    fun save(j: String, p: Plataforma) = File(raiz, "saves/${p.pastaSaves}/$j.srm")
    fun estado(j: String, p: Plataforma, nome: String) = File(raiz, "estados/${p.pasta}/$j.$nome.est")
    val sistema get() = File(raiz, "system")

    fun listar(): List<Jogo> = Plataforma.entries.flatMap { p ->
        val capas = capas(p).listFiles().orEmpty().filter { it.length() > 0 }.associateBy { it.nameWithoutExtension }
        jogos(p).listFiles().orEmpty()
            .filter { it.isFile && !it.name.startsWith(".") && p.aceita(it.extension.lowercase()) && !(it.extension.equals("md", true) && it.length() < 32 * 1024) }
            .map { Jogo(it, p, Nomes.titulo(it.nameWithoutExtension, p), Nomes.emPortugues(it.nameWithoutExtension), capas[it.nameWithoutExtension]) }
    }.sortedBy { Nomes.chave(it.titulo) }

    private fun progresso(j: Jogo) = listOf(save(j.base, j.plataforma)) +
        File(raiz, "estados/${j.plataforma.pasta}").listFiles().orEmpty().filter { it.name.startsWith(j.base + ".") && it.name.removePrefix(j.base + ".").count { c -> c == '.' } == 1 && it.extension == "est" }
    fun temProgresso(j: Jogo) = progresso(j).any { it.exists() }

    /** Tudo o que é deste jogo: o arquivo, os .bin do CD e os discos da lista .m3u (menos o que outro jogo também usa). */
    fun arquivos(j: Jogo): List<File> {
        val pasta = j.arquivo.parentFile!!
        fun citados(f: File): List<File> = when (f.extension.lowercase()) {
            "cue" -> Organizador.binsDoCue(f)
            "m3u" -> runCatching { f.readLines() }.getOrDefault(emptyList()).map { File(pasta, it.trim()) }.filter { it.isFile && it.parentFile == pasta }.flatMap { listOf(it) + citados(it) }
            else -> emptyList()
        }
        val meus = (citados(j.arquivo) + j.arquivo).distinct()
        val dosOutros = pasta.listFiles().orEmpty().filter { it.extension.lowercase() in setOf("cue", "m3u") && it !in meus }.flatMap(::citados).toSet()
        return meus.filter { it == j.arquivo || it !in dosOutros }
    }

    /** Apaga o jogo e a capa; o progresso só se a pessoa quiser. Devolve false se o aparelho não deixou apagar. */
    fun excluir(j: Jogo, comProgresso: Boolean): Boolean {
        Organizador.naoTrazerDeVolta(this, j)
        val l = arquivos(j)
        if (!j.arquivo.delete() && j.arquivo.exists()) return false
        l.forEach { it.delete() }
        // o mesmo nome em outro formato usa a mesma capa e o mesmo progresso
        if (jogos(j.plataforma).listFiles().orEmpty().any { it.nameWithoutExtension == j.base && j.plataforma.aceita(it.extension.lowercase()) }) return true
        capas(j.plataforma).listFiles().orEmpty().filter { it.nameWithoutExtension == j.base }.forEach { it.delete() }
        if (comProgresso) progresso(j).forEach { it.delete() }
        Capas.esquecer(j)
        return true
    }

    companion object {
        /** Memória da TV e pendrives, para a pessoa escolher um arquivo. */
        fun aparelhos(c: Context): List<Pair<File, String>> = c.getExternalFilesDirs(null).filterNotNull()
            .filter { Environment.getExternalStorageState(it) == Environment.MEDIA_MOUNTED }
            .map { File(it.path.substringBefore("/Android/")) to (if (Environment.isExternalStorageRemovable(it)) "Pendrive" else "Memória da TV") }

        /** Como [achar], mas cria a pasta RetroTV na memória da TV se ainda não existir (a pessoa apontou um jogo). */
        fun acharOuCriar(c: Context): Biblioteca? = achar(c) ?: run {
            File(Environment.getExternalStorageDirectory(), "RetroTV/jogos/snes").mkdirs(); achar(c)
        }

        fun achar(c: Context): Biblioteca? {
            val volumes = c.getExternalFilesDirs(null).filterNotNull()
                .filter { Environment.getExternalStorageState(it) == Environment.MEDIA_MOUNTED }
                .map { File(it.path.substringBefore("/Android/")) to Environment.isExternalStorageRemovable(it) }
            val removiveis = volumes.filter { it.second }.map { File(it.first, "RetroTV") }
            val internos = volumes.filterNot { it.second }.map { File(it.first, "RetroTV") }
            val raiz = (removiveis + internos).firstOrNull { File(it, "jogos").isDirectory }
                ?: removiveis.firstOrNull { File(it, "jogos/snes").mkdirs() }
                // sem pendrive: se a pessoa baixou jogos na TV (Downloader, navegador), a pasta fica na memória da TV
                ?: internos.takeIf { Organizador.temJogoBaixado() }?.firstOrNull { File(it, "jogos/snes").mkdirs() }
            // uma pasta para cada console, para a pessoa saber onde copiar
            raiz?.let { r -> Plataforma.entries.forEach { File(r, "jogos/${it.pasta}").mkdirs() } }
            return raiz?.let { Biblioteca(it, removiveis.map { r -> r.parentFile!! }) }
        }
    }
}

object Nomes {
    private val etiquetas = Regex("""\s*[(\[].*$""")
    private val pt = Regex("""[(\[](BR|PT|PT-BR|Brazil|Brasil|Portuguese|T[+-]Por.*?|T[+-]BR.*?)[)\]]""", RegexOption.IGNORE_CASE)

    /** Nome curto do arcade (dino) -> nome do jogo (Cadillacs and Dinosaurs). */
    var arcade: Map<String, String> = emptyMap()

    fun titulo(base: String, p: Plataforma? = null): String {
        if (p == Plataforma.ARCADE) arcade[base.lowercase()]?.let { return titulo(it) }
        val t = base.replace('_', ' ').replace(etiquetas, "").trim().ifEmpty { base }
        return Regex("""^(.*), (The|A|An)\b(.*)$""").replace(t) { "${it.groupValues[2]} ${it.groupValues[1]}${it.groupValues[3]}" }
    }

    fun emPortugues(base: String) = pt.containsMatchIn(base)

    /** Ano, jogadores e resumo em português (assets/info.txt), pelo nome do arquivo. */
    var fichas: Map<String, Ficha> = emptyMap()
    fun ficha(j: Jogo) = fichas[j.base] ?: fichas[j.base.lowercase()]

    fun carregar(c: Context) {
        if (fichas.isEmpty()) fichas = runCatching {
            c.assets.open("info.txt").bufferedReader().readLines().filter { !it.startsWith("#") }
                .mapNotNull { l -> l.split('|').takeIf { it.size == 4 }?.let { it[0].trim() to Ficha(it[1].trim(), it[2].trim(), it[3].trim()) } }.toMap()
        }.getOrDefault(emptyMap())
        if (arcade.isEmpty()) arcade = c.assets.open("nomes_arcade.txt").bufferedReader().readLines()
            .mapNotNull { l -> l.split('\t').takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
    }

    fun chave(t: String) = Normalizer.normalize(titulo(t), Normalizer.Form.NFD).lowercase()
        .replace("&", "and").replace(Regex("[^a-z0-9]"), "")
}

/** Capas que faltam: acha o jogo na lista do acervo e baixa uma vez só, para o pendrive. */
object Capas {
    private var listas = mutableMapOf<Plataforma, Map<String, List<String>>>()
    private val semCapa = mutableSetOf<String>()
    fun esquecer(j: Jogo) { semCapa -= j.id }

    private fun lista(c: Context, p: Plataforma) = listas.getOrPut(p) {
        c.assets.open("capas_${p.pasta}.txt").bufferedReader().readLines().groupBy { Nomes.chave(it) }
    }

    private fun pegar(p: Plataforma, arquivo: String): ByteArray? {
        val http = URL("https://raw.githubusercontent.com/libretro-thumbnails/${p.acervo}/master/Named_Boxarts/" +
            URLEncoder.encode(arquivo, "UTF-8").replace("+", "%20")).openConnection() as HttpURLConnection
        http.connectTimeout = 8000; http.readTimeout = 15000
        return if (http.responseCode == 200) http.inputStream.use { it.readBytes() } else null
    }

    /** true se baixou. Chamar fora da tela principal. */
    fun baixar(c: Context, b: Biblioteca, j: Jogo): Boolean {
        if (j.capa != null || j.id in semCapa) return false
        semCapa += j.id
        val procurado = if (j.plataforma == Plataforma.ARCADE) Nomes.arcade[j.base.lowercase()] ?: j.base else j.base
        // lista que falte não pode derrubar o app: fica sem capa e pronto
        val nome = runCatching { lista(c, j.plataforma) }.getOrNull()?.get(Nomes.chave(procurado))
            ?.minByOrNull { n -> listOf("(USA)", "USA", "World", "Europe").indexOfFirst { it in n }.let { if (it < 0) 9 else it } * 100 + n.length }
            ?: return false
        return runCatching {
            var bytes = pegar(j.plataforma, "$nome.png") ?: return false
            // algumas capas do acervo são só um atalho: um texto com o nome do arquivo verdadeiro
            if (bytes.size < 300) bytes = pegar(j.plataforma, String(bytes).trim().substringAfterLast('/')) ?: return false
            if (bytes.size < 300) return false
            Arquivos.gravar(File(b.capas(j.plataforma), j.base + ".png"), bytes)
            true
        }.getOrElse { semCapa -= j.id; false }
    }
}

object Arquivos {
    /**
     * Donkey Kong Country europeu mostra um aviso e para se o aparelho for de 60 Hz. A rotina é
     * LDA $213F / BIT #$10 / BEQ aviso / RTS: sem o BEQ ela sempre volta ao jogo. Só na memória; o arquivo não muda.
     */
    fun semTravaDeRegiao(b: ByteArray): ByteArray {
        val rotina = intArrayOf(0xbd, 0x27, 0x20, 0x89, 0x10, 0x00, 0xf0, 0x01, 0x60)
        val i = (0..b.size - rotina.size).firstOrNull { p -> rotina.indices.all { (b[p + it].toInt() and 0xff) == rotina[it] } } ?: return b
        return b.copyOf().also { it[i + 6] = 0xea.toByte(); it[i + 7] = 0xea.toByte() }
    }

    /** Mega Drive só europeu: a região fica em 0x1F0 (letra E, ou 8 no padrão novo). Os de várias regiões já rodam a 60. */
    fun megaEuropeu(f: File): Boolean = runCatching {
        val b = ByteArray(0x200).also { b -> java.io.DataInputStream(f.inputStream()).use { it.readFully(b) } }
        String(b, 0x1f0, 3, Charsets.ISO_8859_1).trim { it <= ' ' } in setOf("E", "8")
    }.getOrDefault(false)

    /** Região gravada no cartucho: 2 a 12 e 17 são os países de 50 Hz (a mesma regra do Snes9x). */
    fun snesEuropeu(b: ByteArray): Boolean {
        val ini = b.size % 1024
        fun u(i: Int) = b[i].toInt() and 0xff
        val c = listOf(0x7fc0, 0xffc0, 0x40ffc0).map { it + ini }.firstOrNull { it + 32 <= b.size && ((u(it + 28) or (u(it + 29) shl 8)) xor (u(it + 30) or (u(it + 31) shl 8))) == 0xffff } ?: return false
        return u(c + 25).let { it in 2..12 || it == 17 }
    }

    /** Grava num temporário e só então troca: tirar o pendrive no meio não estraga o salvamento anterior. */
    @Synchronized
    fun gravar(destino: File, bytes: ByteArray) {
        destino.parentFile?.mkdirs()
        val tmp = File(destino.path + ".tmp")
        FileOutputStream(tmp).use { it.write(bytes); it.fd.sync() }
        if (!tmp.renameTo(destino)) {
            val antigo = File(destino.path + ".bak").also { it.delete() }
            destino.renameTo(antigo)
            if (!tmp.renameTo(destino)) { antigo.renameTo(destino); error("não gravou ${destino.name}") }
            antigo.delete()
        }
    }

    fun compactar(b: ByteArray) = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(b) } }.toByteArray()
    fun descompactar(b: ByteArray) = GZIPInputStream(ByteArrayInputStream(b)).use { it.readBytes() }

    /** Para emulador que só abre pelo caminho: .zip vira arquivo solto na memória do app (só o jogo da vez). */
    fun caminho(f: File, p: Plataforma, cache: File): File {
        if (p == Plataforma.ARCADE || !f.extension.equals("zip", true)) return f
        val pasta = File(cache, "jogo").apply { deleteRecursively(); mkdirs() }
        ZipInputStream(f.inputStream().buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val ext = e.name.substringAfterLast('.').lowercase()
                if (!e.isDirectory && ext in p.extensoes) return File(pasta, "${f.nameWithoutExtension}.$ext").also { o -> o.outputStream().use { z.copyTo(it) } }
            }
        }
        error("zip sem jogo de ${p.nome}")
    }

    /** Lê o jogo; se for .zip, tira de dentro o primeiro arquivo do console. */
    fun lerJogo(f: File, p: Plataforma): ByteArray {
        if (!f.extension.equals("zip", true)) return f.readBytes()
        ZipInputStream(f.inputStream().buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (!e.isDirectory && e.name.substringAfterLast('.').lowercase() in p.extensoes) return z.readBytes()
            }
        }
        error("zip sem jogo de ${p.nome}")
    }
}

/** Favoritos, último jogo e tempo jogado (poucos bytes, ficam no aparelho). */
class Historico(c: Context) {
    private val p = c.getSharedPreferences("historico", Context.MODE_PRIVATE)
    fun ultimo(j: Jogo) = p.getLong("ult:" + j.id, 0)
    fun segundos(j: Jogo) = p.getLong("seg:" + j.id, 0)
    fun favorito(j: Jogo) = p.getBoolean("fav:" + j.id, false)
    fun abriu(j: Jogo) = p.edit().putLong("ult:" + j.id, System.currentTimeMillis()).apply()
    fun somar(id: String, s: Long) = p.edit().putLong("seg:$id", p.getLong("seg:$id", 0) + s).apply()
    fun excluiu(j: Jogo, comProgresso: Boolean) = p.edit().remove("fav:" + j.id).apply { if (comProgresso) { remove("ult:" + j.id); remove("seg:" + j.id) } }.apply()
    fun favoritar(j: Jogo) = p.edit().putBoolean("fav:" + j.id, !favorito(j)).apply()
}
