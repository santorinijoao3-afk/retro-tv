package com.retrotv.app

import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TEXTO_LEGAL = listOf(
    "" to "O Retro TV é um aplicativo independente, gratuito e desenvolvido para proporcionar uma experiência de entretenimento com jogos clássicos em dispositivos compatíveis.",
    "" to "O aplicativo não acompanha, fornece, hospeda, comercializa ou distribui arquivos de jogos (ROMs), imagens de discos ou arquivos BIOS protegidos por direitos autorais. O funcionamento do aplicativo depende de arquivos adicionados pelo próprio usuário.",
    "Propriedade intelectual" to "O Retro TV não reivindica propriedade sobre jogos, personagens, marcas, logotipos, consoles ou demais conteúdos pertencentes a terceiros. Todas as marcas e propriedades intelectuais mencionadas ou eventualmente exibidas pertencem aos seus respectivos proprietários.",
    "Software de terceiros" to "O Retro TV utiliza núcleos de emulação de código aberto da comunidade Libretro (Snes9x, Genesis Plus GX, PCSX-ReARMed, FinalBurn Neo, FCEUmm e gpSP) por meio da biblioteca LibretroDroid, cada um distribuído sob os termos de sua respectiva licença. O Retro TV não é um produto oficial da Libretro nem possui associação comercial ou institucional com seus desenvolvedores.",
    "Responsabilidade do usuário" to "O usuário é responsável pelos arquivos que adiciona, importa, executa ou utiliza por meio do aplicativo, devendo respeitar a legislação aplicável e os direitos de propriedade intelectual de terceiros.",
    "Natureza do aplicativo" to "O Retro TV é disponibilizado gratuitamente, sem comercialização de jogos ou conteúdos protegidos por direitos autorais.",
    "Direitos sobre o projeto" to "A identidade visual, interface, elementos gráficos e funcionalidades originais desenvolvidas especificamente para o Retro TV são de autoria de Thiago Cesar, respeitadas as licenças e os direitos de terceiros.",
    "" to "© 2026 Retro TV — Desenvolvido por Thiago Cesar.",
)

enum class Situacao { PROCURANDO, SEM_PERMISSAO, SEM_PENDRIVE, PRONTO }

class MainActivity : ComponentActivity() {
    private var situacao by mutableStateOf(Situacao.PROCURANDO)
    private var biblioteca by mutableStateOf<Biblioteca?>(null)
    private var jogos by mutableStateOf(emptyList<Jogo>())
    private var emFoco by mutableStateOf<Jogo?>(null)
    private var perguntar by mutableStateOf<Jogo?>(null)
    private var avisoLegal by mutableStateOf(false)
    /** Jogos da última fileira: a seta para baixo neles vai para o "Aviso legal". */
    private var ultimaFila = emptySet<String>()
    private var focoNaGrade = false
    private val legal = FocusRequester()
    private var versao by mutableIntStateOf(0) // muda quando favoritos/tempo mudam
    private var controles by mutableStateOf(emptyList<Jogador>())
    /** Controle que acabou de conectar: aparece um aviso por alguns segundos. */
    private var chegou by mutableStateOf<Jogador?>(null)
    private var tarefa: Job? = null
    /** Atalho de teste: --es jogo "ps1/Crash Bandicoot (USA).chd" abre direto (só jogos que já estão na lista). */
    private var direto: String? = null
    private lateinit var historico: Historico

    private val permissao = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.all { it }) procurar() else situacao = Situacao.SEM_PERMISSAO
    }
    private val jogar = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val id = r.data?.getStringExtra("id") ?: return@registerForActivityResult
        historico.somar(id, r.data!!.getLongExtra("segundos", 0)); versao++
    }
    private val volumes = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = procurar()
    }

    private val aparelhos = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(id: Int) = contar()
        override fun onInputDeviceRemoved(id: Int) = contar()
        override fun onInputDeviceChanged(id: Int) = contar()
    }
    private val mudouCelular: () -> Unit = { contar() }
    /** Janela "Controle virtual" (código QR). */
    private var celularAberto by mutableStateOf(false)
    private fun contar() {
        val antes = controles
        // teste: --es bateria_teste "80,15c,45" (por jogador; c = carregando)
        val teste = intent.getStringExtra("bateria_teste")?.split(",")
        controles = Controle.jogadores().map { (n, l) ->
            val t = teste?.getOrNull(n)?.trim()
            val (carga, carregando) = if (t != null) t.trimEnd('c').toIntOrNull() to t.endsWith("c") else l.aparelho?.let(Controle::bateria) ?: (null to false)
            Jogador(n + 1, l.nome, l.chave, carga, carregando, celular = l.aparelho == null)
        }
        val novo = controles.lastOrNull { c -> antes.none { it.chave == c.chave } }
        if (novo != null && antes.size < controles.size && ::historico.isInitialized) {
            chegou = novo
            lifecycleScope.launch { delay(4500); if (chegou == novo) chegou = null }
        }
    }

    /** Descanso de tela: liga depois de alguns minutos sem ninguém mexer na lista de jogos. */
    private var descanso by mutableStateOf(false)
    /** MB livres no pendrive; abaixo de 300 aparece um aviso na lista. */
    private var livreMb by mutableStateOf(Long.MAX_VALUE)
    private val livreTeste get() = intent.getLongExtra("teste_livre_mb", -1L)
    private var ultimoToque = android.os.SystemClock.uptimeMillis()
    private var esperaDescanso = 60_000L
    /** Animação da TV ligando: só quando o app abre, nunca na volta de um jogo. */
    private var abertura by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // acabou de atualizar? avisa, e limpa o arquivo baixado
        getSharedPreferences("app", MODE_PRIVATE).let { p ->
            if (p.getInt("versao", BuildConfig.VERSION_CODE) != BuildConfig.VERSION_CODE || intent.getBooleanExtra("atualizado", false))
                android.widget.Toast.makeText(this, "Retro TV atualizado para a versão ${BuildConfig.VERSION_NAME}", android.widget.Toast.LENGTH_LONG).show()
            p.edit().putInt("versao", BuildConfig.VERSION_CODE).apply()
        }
        java.io.File(cacheDir, "atualizacao").deleteRecursively()
        // jogo que acabou de baixar entra na lista sozinho, mesmo com o app já aberto
        lifecycleScope.launch {
            while (true) {
                delay(8_000)
                if (descanso || !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) || !temPermissao()) continue
                val b = biblioteca
                if (withContext(Dispatchers.IO) { runCatching { Organizador.chegouJogo(b, b?.removiveis.orEmpty()) }.getOrDefault(false) }) procurar()
                // baixou agora há pouco e não deu para abrir: avisa uma vez, com o motivo
                else withContext(Dispatchers.IO) { runCatching { Organizador.motivos(b) }.getOrDefault(emptyList()) }
                    .firstOrNull { (f, _) -> System.currentTimeMillis() - f.lastModified() in 0..1_800_000 && avisados.add(f.path) }
                    ?.let { (_, m) -> android.widget.Toast.makeText(this@MainActivity, m, android.widget.Toast.LENGTH_LONG).show() }
            }
        }
        // versão nova? procura uma vez, sem atrasar a abertura
        lifecycleScope.launch {
            delay(4_000)
            nova = withContext(Dispatchers.IO) { Atualizacao.procurar(Atualizacao.endereco(intent.getStringExtra("atualizacao_url"))) }
        }
        if (intent.getBooleanExtra("descanso", false)) esperaDescanso = 3_000L
        lifecycleScope.launch {
            while (true) {
                delay(2_000)
                if (!descanso && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
                    && android.os.SystemClock.uptimeMillis() - ultimoToque > esperaDescanso) descanso = true
            }
        }
        direto = intent.getStringExtra("jogo")
        abertura = savedInstanceState == null && direto == null && !intent.getBooleanExtra("descanso", false)
        getSystemService(InputManager::class.java).registerInputDeviceListener(aparelhos, null)
        Celular.iniciar(this)
        Celular.ouvintes += mudouCelular
        // a bateria muda devagar: confere de minuto em minuto
        lifecycleScope.launch { while (true) { delay(60_000); if (controles.isNotEmpty()) contar() } }
        historico = Historico(this)
        registerReceiver(volumes, IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED); addAction(Intent.ACTION_MEDIA_EJECT); addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addDataScheme("file")
        })
        setContent { Box(Modifier.fillMaxSize()) { Tela(); 
            if (descanso) DescansoTela(intent.getIntExtra("hora_teste", -1)) { Festa.hoje(intent.getStringExtra("data_teste")) }
            if (abertura) Abertura { abertura = false } } }
    }

    private fun temPermissao() = checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED ||
        (Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager())

    private var jaPediu = false

    private fun pedirPermissao() {
        // primeiro a janelinha simples; se a pessoa marcou "não perguntar de novo", abre as configurações do app
        if (Build.VERSION.SDK_INT < 30 || shouldShowRequestPermissionRationale(Manifest.permission.WRITE_EXTERNAL_STORAGE) || !jaPediu)
            { jaPediu = true; return permissao.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)) }
        val telas = listOf(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")),
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")),
        )
        telas.any { runCatching { startActivity(it) }.isSuccess }
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        direto = i.getStringExtra("jogo")
    }
    override fun onResume() {
        super.onResume()
        // voltou da tela de liberar: se liberou, já abre o instalador
        if (esperandoLiberar && Atualizacao.podeInstalar(this)) { esperandoLiberar = false; erroAtualizacao = null; apkBaixado?.let { Atualizacao.instalar(this, it) } }
        ultimoToque = android.os.SystemClock.uptimeMillis(); descanso = false; contar(); procurar() }
    override fun onDestroy() { getSystemService(InputManager::class.java).unregisterInputDeviceListener(aparelhos); Celular.ouvintes -= mudouCelular; unregisterReceiver(volumes); super.onDestroy() }

    private var novos = emptyList<String>()
    private val avisados = mutableSetOf<String>()
    private var procurando by mutableStateOf(false)
    private var relatorio by mutableStateOf<Organizador.Relatorio?>(null)

    private var copiando by mutableStateOf<String?>(null)
    private var escolhendo by mutableStateOf(false)
    private var aberta by mutableStateOf<java.io.File?>(null)      // pasta aberta (null = lista de aparelhos)
    private var qualConsole by mutableStateOf<java.io.File?>(null) // arquivo sem console reconhecido

    /** Copia os jogos escolhidos para a lista; o original fica onde está. */
    private fun adicionar(l: List<Pair<java.io.File, Plataforma?>>) {
        if (copiando != null) return
        copiando = "Adicionando…"
        lifecycleScope.launch {
            val nomes = mutableListOf<String>(); var erro: String? = null
            for ((i, par) in l.withIndex()) {
                copiando = if (l.size == 1) "Adicionando ${par.first.name}…" else "Adicionando ${i + 1} de ${l.size}…"
                withContext(Dispatchers.IO) { runCatching { Organizador.adicionar(Biblioteca.acharOuCriar(this@MainActivity)!!, par.first, par.second!!) } }
                    .onSuccess { nomes += it }.onFailure { erro = "${par.first.name}: ${it.message ?: "não deu para copiar"}" }
            }
            copiando = null; procurando = false; relatorio = null; escolhendo = false; qualConsole = null
            android.widget.Toast.makeText(this@MainActivity, erro ?: if (nomes.size == 1) "Jogo novo na lista: ${nomes[0]}" else "${nomes.size} jogos novos na lista", android.widget.Toast.LENGTH_LONG).show()
            procurar()
        }
    }

    /** A pessoa anda pelas pastas da TV e do pendrive e aponta o jogo. */
    @Composable
    private fun EscolherArquivo() {
        val aparelhos = remember { Biblioteca.aparelhos(this) }
        val pasta = aberta
        val voltar = {
            when {
                copiando != null -> Unit
                qualConsole != null -> qualConsole = null
                pasta == null -> escolhendo = false
                aparelhos.any { it.first == pasta } -> aberta = null
                else -> aberta = pasta.parentFile
            }
        }
        androidx.compose.ui.window.Dialog(voltar, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            val f = remember { FocusRequester() }
            val arq = qualConsole
            LaunchedEffect(pasta, arq) { delay(90); runCatching { f.requestFocus() } }
            Column(Modifier.width(640.dp).height(440.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF1A1724)).padding(26.dp).teclasDeMenu { voltar() }) {
                Text(if (arq != null) "De qual videogame é este jogo?" else "Escolha o jogo", color = Claro, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text(copiando ?: arq?.name ?: pasta?.let { p -> aparelhos.first { p.path.startsWith(it.first.path) }.let { a -> a.second + p.path.removePrefix(a.first.path).replace("/", " › ") } } ?: "Onde está o arquivo?",
                    color = if (copiando != null) Verde else Apagado, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                androidx.compose.runtime.key(pasta, arq) {
                    val itens: List<Triple<String, String?, () -> Unit>> = when {
                        arq != null -> Plataforma.entries.filter { it.aceita(arq.extension.lowercase()) }.map { p -> Triple(p.nome, null) { adicionar(listOf(arq to p)) } }
                        pasta == null -> aparelhos.map { (d, nome) -> Triple(nome, null) { aberta = d } }
                        else -> remember { Organizador.conteudo(pasta) }.map { x ->
                            if (x.isDirectory) Triple("📁  " + x.name, null) { aberta = x }
                            else Triple(x.name, "${maxOf(1, x.length() / 1_048_576)} MB") { escolheu(x) }
                        }
                    }
                    if (itens.isEmpty()) Text("Nenhum jogo nesta pasta.", color = Apagado, fontSize = 15.sp, modifier = Modifier.padding(bottom = 12.dp))
                    androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(itens.size) { i -> Botao(itens[i].first, Modifier.fillMaxWidth().then(if (i == 0) Modifier.focusRequester(f) else Modifier), itens[i].second, copiando == null) { itens[i].third() } }
                    }
                    Spacer(Modifier.height(10.dp))
                    Botao(if (pasta == null && arq == null) "Fechar" else "Voltar", if (itens.isEmpty()) Modifier.focusRequester(f) else Modifier, ligado = copiando == null) { voltar() }
                }
            }
        }
    }

    private fun escolheu(x: java.io.File) {
        val p = Organizador.plataforma(x)
        val ext = x.extension.lowercase()
        when {
            p != null -> adicionar(listOf(x to p))
            ext == "zip" || (ext == "bin" && x.length() <= 8L * 1024 * 1024) -> qualConsole = x
            else -> android.widget.Toast.makeText(this, Organizador.porTipo(x) ?: "${x.name}: este arquivo não abre aqui.", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    /** Botão "Procurar jogos": olha tudo de novo e mostra onde procurou e o que achou. */
    private fun procurarJogos() {
        if (!temPermissao()) return pedirPermissao()
        if (procurando) return
        procurando = true; relatorio = null
        lifecycleScope.launch {
            relatorio = withContext(Dispatchers.IO) {
                Nomes.carregar(this@MainActivity)
                val b = Biblioteca.achar(this@MainActivity)
                Organizador.procurarTudo(b, b?.removiveis.orEmpty())
            }
            procurar()
        }
    }

    @Composable
    private fun ProcurarJogos() {
        val f = remember { FocusRequester() }
        val fechar = { if (copiando == null) { procurando = false; relatorio = null } }
        androidx.compose.ui.window.Dialog(fechar, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            LaunchedEffect(relatorio) { delay(60); runCatching { f.requestFocus() } }
            Column(Modifier.width(620.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF1A1724)).padding(28.dp).teclasDeMenu { fechar() }) {
                val r = relatorio
                Text(when { r == null -> "Procurando jogos…"; r.novos.isEmpty() -> "Nenhum jogo novo"; r.novos.size == 1 -> "1 jogo novo na lista"; else -> "${r.novos.size} jogos novos na lista" },
                    color = Claro, fontSize = 24.sp, fontWeight = FontWeight.Black)
                if (r != null) {
                    if (r.novos.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text(r.novos.joinToString(", "), color = Verde, fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                    Spacer(Modifier.height(16.dp))
                    Text("Onde procurei", color = Amarelo, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    r.pastas.forEach { (nome, achou) ->
                        Row(Modifier.fillMaxWidth().padding(top = 5.dp)) { Text(nome, color = Claro, fontSize = 15.sp, modifier = Modifier.weight(1f)); Text(achou, color = Apagado, fontSize = 15.sp) }
                    }
                    if (r.problemas.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Text("O que não entrou", color = Amarelo, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        r.problemas.take(4).forEach { Text(it, color = Claro.copy(alpha = .85f), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp)) }
                        if (r.problemas.size > 4) Text("e mais ${r.problemas.size - 4}", color = Apagado, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
                    }
                }
                Spacer(Modifier.height(20.dp))
                copiando?.let { Text(it, color = Verde, fontSize = 15.sp, fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(12.dp)) }
                Row {
                    val outros = r?.outros.orEmpty()
                    if (outros.isNotEmpty()) {
                        Botao(if (outros.size == 1) "Adicionar 1 jogo" else "Adicionar ${outros.size} jogos", Modifier.focusRequester(f), ligado = copiando == null) { adicionar(outros.map { it to Organizador.plataforma(it) }) }
                        Spacer(Modifier.width(12.dp))
                    }
                    if (r != null) { Botao("Escolher arquivo", ligado = copiando == null) { fechar(); aberta = null; escolhendo = true }; Spacer(Modifier.width(12.dp)) }
                    Botao("Fechar", if (outros.isEmpty()) Modifier.focusRequester(f) else Modifier, ligado = copiando == null) { fechar() }
                }
            }
        }
    }

    private fun procurar() {
        // a janelinha de permissão aparece sozinha na primeira vez (o Android não deixa liberar sem a pessoa apertar)
        if (!temPermissao()) { situacao = Situacao.SEM_PERMISSAO; if (!jaPediu) pedirPermissao(); return }
        tarefa?.cancel()
        tarefa = lifecycleScope.launch {
            val (b, l) = withContext(Dispatchers.IO) {
                Nomes.carregar(this@MainActivity); val b = Biblioteca.achar(this@MainActivity)
                // jogo solto no pendrive ou baixado na TV entra sozinho na pasta certa
                novos = b?.let { Organizador.organizar(it, it.removiveis) }.orEmpty()
                b to (b?.listar() ?: emptyList())
            }
            if (novos.isNotEmpty()) android.widget.Toast.makeText(this@MainActivity,
                if (novos.size == 1) "Jogo novo na lista: ${novos[0]}" else "${novos.size} jogos novos na lista", android.widget.Toast.LENGTH_LONG).show()
            mostrar(b, l)
            if (b == null) return@launch
            direto?.let { id -> direto = null; l.firstOrNull { it.id == id }?.let { abrir(it, intent.getBooleanExtra("continuar", false)) } }
            // capas que faltam entram aos poucos, sem segurar a tela
            for (j in l) if (j.capa == null && withContext(Dispatchers.IO) { Capas.baixar(this@MainActivity, b, j) })
                mostrar(b, withContext(Dispatchers.IO) { b.listar() })
        }
    }

    private fun mostrar(b: Biblioteca?, l: List<Jogo>) {
        biblioteca = b; jogos = l
        livreMb = b?.let { livreTeste.takeIf { it >= 0 } ?: (it.raiz.usableSpace / 1_048_576L) } ?: Long.MAX_VALUE
        situacao = if (b == null) Situacao.SEM_PENDRIVE else Situacao.PRONTO
        emFoco = l.firstOrNull { it.id == emFoco?.id }
    }

    private fun escolher(j: Jogo) {
        val b = biblioteca ?: return
        if (b.estado(j.base, j.plataforma, "auto").exists()) perguntar = j else abrir(j, false)
    }

    private fun abrir(j: Jogo, continuar: Boolean) {
        perguntar = null
        historico.abriu(j); versao++
        jogar.launch(Intent(this, JogoActivity::class.java)
            .putExtra("raiz", biblioteca!!.raiz.path).putExtra("arquivo", j.arquivo.path)
            .putExtra("plataforma", j.plataforma.pasta).putExtra("titulo", j.titulo).putExtra("continuar", continuar)
            .apply { if (livreTeste >= 0) putExtra("teste_livre_mb", livreTeste); intent.getStringExtra("opcoes")?.let { putExtra("opcoes", it) } })
    }

    override fun dispatchGenericMotionEvent(e: android.view.MotionEvent): Boolean {
        ultimoToque = android.os.SystemClock.uptimeMillis()
        if (descanso) return true
        return super.dispatchGenericMotionEvent(e)
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        ultimoToque = android.os.SystemClock.uptimeMillis()
        // qualquer botão pula a abertura
        if (abertura) { if (e.action == KeyEvent.ACTION_UP) abertura = false; return true }
        // qualquer botão só fecha o descanso (não abre jogo sem querer)
        if (descanso) { if (e.action == KeyEvent.ACTION_UP) descanso = false; return true }
        if (e.keyCode in intArrayOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE)) return super.dispatchKeyEvent(e)
        if (e.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && perguntar == null && !avisoLegal && !celularAberto && focoNaGrade && emFoco?.id in ultimaFila) {
            if (e.action == KeyEvent.ACTION_DOWN) runCatching { legal.requestFocus() }.onFailure { x -> android.util.Log.e("RetroTV", "legal", x) }
            return true
        }
        // botão ☰ do controle remoto (Fire TV e outros): procurar jogos
        if (e.keyCode == KeyEvent.KEYCODE_MENU) { if (e.action == KeyEvent.ACTION_UP) procurarJogos(); return true }
        when (Controle.menu(e)) {
            Controle.Menu.OK -> return super.dispatchKeyEvent(KeyEvent(e.downTime, e.eventTime, e.action, KeyEvent.KEYCODE_DPAD_CENTER, e.repeatCount))
            Controle.Menu.VOLTAR -> { if (e.action == KeyEvent.ACTION_UP) onBackPressedDispatcher.onBackPressed(); return true }
            Controle.Menu.FAVORITO -> {
                if (e.action == KeyEvent.ACTION_UP && perguntar == null) emFoco?.let(::favoritar)
                return true
            }
            null -> return super.dispatchKeyEvent(e)
        }
    }

    /** Segurar OK num jogo: favoritar ou excluir. */
    private var opcoes by mutableStateOf<Jogo?>(null)
    private var excluindo by mutableStateOf(false)
    /** Depois de excluir, a seleção vai para o jogo vizinho. */
    private var focarEm by mutableStateOf<String?>(null)
    private var naTela = emptyList<String>()

    private fun excluir(j: Jogo, comProgresso: Boolean) {
        val b = biblioteca ?: return
        if (excluindo) return
        excluindo = true
        val i = naTela.indexOf(j.id)
        lifecycleScope.launch {
            val (ok, l) = withContext(Dispatchers.IO) { runCatching { b.excluir(j, comProgresso) }.getOrDefault(false) to b.listar() }
            excluindo = false; opcoes = null
            if (ok) { historico.excluiu(j, comProgresso); versao++; focarEm = naTela.getOrNull(i + 1) ?: naTela.getOrNull(i - 1) ?: "" }
            mostrar(b, l)
            android.widget.Toast.makeText(this@MainActivity, if (ok) "${j.titulo} foi excluído" else "Não consegui excluir. Confira se o pendrive está conectado.", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    @Composable
    private fun Opcoes(j: Jogo) {
        var confirmar by remember(j) { mutableStateOf(false) }
        val f = remember { FocusRequester() }
        val voltar = { if (!excluindo) { if (confirmar) confirmar = false else opcoes = null } }
        // o OK que abriu esta janela ainda está apertado: só vale a partir do próximo aperto
        var solto by remember(j) { mutableStateOf(false) }
        androidx.compose.ui.window.Dialog(voltar, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            LaunchedEffect(j, confirmar) { delay(60); runCatching { f.requestFocus() } }
            Row(Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF1A1724)).padding(26.dp)
                .onPreviewKeyEvent { k ->
                    val e = k.nativeKeyEvent
                    if (solto) false else if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) { solto = true; false } else { if (e.action == KeyEvent.ACTION_UP) solto = true; true }
                }.teclasDeMenu { voltar() }, verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(j.capa, null, Modifier.width(230.dp).aspectRatio(512f / 357f).clip(RoundedCornerShape(8.dp)).background(Painel), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(26.dp))
                Column(Modifier.width(340.dp)) {
                    if (!confirmar) {
                        Text(j.titulo, color = Claro, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(16.dp))
                        Botao(if (historico.favorito(j)) "Tirar dos favoritos" else "Colocar nos favoritos", Modifier.fillMaxWidth().focusRequester(f)) { favoritar(j); opcoes = null }
                        Spacer(Modifier.height(10.dp))
                        Botao("Excluir este jogo", Modifier.fillMaxWidth()) { confirmar = true }
                        Spacer(Modifier.height(10.dp))
                        Botao("Voltar", Modifier.fillMaxWidth()) { voltar() }
                    } else {
                        val b = biblioteca
                        val temProgresso = remember(j) { b?.temProgresso(j) == true }
                        val mb = remember(j) { maxOf(1L, b?.arquivos(j).orEmpty().sumOf { it.length() } / 1_048_576L) }
                        val onde = if (b?.removiveis.orEmpty().any { b!!.raiz.path.startsWith(it.path) }) "do pendrive" else "da memória da TV"
                        Text("Tem certeza?", color = Amarelo, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text("Excluir ${j.titulo}?", color = Claro, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(8.dp))
                        Text("O jogo e a capa serão apagados $onde ($mb MB). Não dá para desfazer.", color = Claro.copy(alpha = .8f), fontSize = 14.sp)
                        Spacer(Modifier.height(16.dp))
                        Botao("Não, manter o jogo", Modifier.fillMaxWidth().focusRequester(f), ligado = !excluindo) { opcoes = null }
                        Spacer(Modifier.height(10.dp))
                        if (temProgresso) {
                            Botao("Excluir e guardar o progresso", Modifier.fillMaxWidth(), ligado = !excluindo) { excluir(j, false) }
                            Spacer(Modifier.height(10.dp))
                            Botao("Excluir o jogo e o progresso", Modifier.fillMaxWidth(), ligado = !excluindo) { excluir(j, true) }
                        } else Botao("Sim, excluir", Modifier.fillMaxWidth(), ligado = !excluindo) { excluir(j, true) }
                    }
                }
            }
        }
    }

    private fun favoritar(j: Jogo) { historico.favoritar(j); versao++ }

    private var nova by mutableStateOf<Atualizacao.Nova?>(null)
    private var baixando by mutableStateOf(-1)
    private var erroAtualizacao by mutableStateOf<String?>(null)
    private var apkBaixado: java.io.File? = null

    private fun atualizar(n: Atualizacao.Nova) {
        if (baixando >= 0) return
        apkBaixado?.let { instalarOuLiberar(it); return }
        erroAtualizacao = null; Atualizacao.erro = null; baixando = 0
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { Atualizacao.baixar(this@MainActivity, n) { p -> baixando = p } } }
            baixando = -1
            r.onSuccess { apkBaixado = it; instalarOuLiberar(it) }
                .onFailure { erroAtualizacao = "Não deu para baixar agora. Confira a internet e tente de novo." }
        }
    }

    /** Nunca fica parado: se não der para instalar, explica como liberar (ou usar o Downloader). */
    private fun instalarOuLiberar(apk: java.io.File) {
        if (Atualizacao.podeInstalar(this)) {
            if (runCatching { Atualizacao.instalar(this, apk) }.isFailure) erroAtualizacao = Atualizacao.AJUDA_LIBERAR
        } else { esperandoLiberar = true; Atualizacao.pedirLiberacao(this); erroAtualizacao = Atualizacao.AJUDA_LIBERAR }
    }
    private var esperandoLiberar = false

    @Composable
    private fun NovaVersao(n: Atualizacao.Nova) {
        val f = remember { FocusRequester() }
        val fechar = { if (baixando < 0) nova = null }
        androidx.compose.ui.window.Dialog(fechar, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            LaunchedEffect(n) { delay(60); runCatching { f.requestFocus() } }
            Column(Modifier.widthIn(max = 620.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF1A1724)).padding(30.dp).teclasDeMenu { fechar() }) {
                Text("Versão nova do Retro TV", color = Amarelo, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Versão ${n.nome}", color = Claro, fontSize = 28.sp, fontWeight = FontWeight.Black)
                if (n.novidades.isNotBlank()) { Spacer(Modifier.height(10.dp)); Text(n.novidades, color = Claro.copy(alpha = .8f), fontSize = 15.sp) }
                Spacer(Modifier.height(8.dp))
                Text("Você está na versão ${BuildConfig.VERSION_NAME}. Seus jogos e progressos continuam onde estão.", color = Apagado, fontSize = 13.sp)
                (erroAtualizacao ?: Atualizacao.erroNaTela.collectAsState().value)?.let { Spacer(Modifier.height(10.dp)); Text(it, color = Amarelo, fontSize = 14.sp) }
                if (apkBaixado != null || baixando >= 0) { Spacer(Modifier.height(10.dp)); Text("Depois de instalar, é só abrir o Retro TV de novo.", color = Claro, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(20.dp))
                Row {
                    Botao(when { baixando >= 0 -> "Baixando… $baixando%"; apkBaixado != null -> "Instalar agora"; else -> "Atualizar agora" },
                        Modifier.focusRequester(f)) { atualizar(n) }
                    Spacer(Modifier.width(12.dp))
                    Botao("Depois", ligado = baixando < 0) { fechar() }
                }
            }
        }
    }

    @Composable
    private fun Tela() = Box(Modifier.fillMaxSize().background(Fundo)) {
        when (situacao) {
            Situacao.PROCURANDO -> Unit
            Situacao.SEM_PERMISSAO -> Aviso("O Retro TV precisa ler o pendrive", "Permita o acesso aos arquivos para mostrar seus jogos.", "Permitir") { pedirPermissao() }
            Situacao.SEM_PENDRIVE -> Aviso("Nenhum jogo encontrado", "Conecte um pendrive com jogos ou baixe um jogo na TV (pelo Downloader, por exemplo). O Retro TV reconhece e organiza sozinho.", "Procurar jogos") { procurarJogos() }
            Situacao.PRONTO -> if (jogos.isEmpty())
                Aviso("Nenhum jogo ainda", "Coloque os jogos no pendrive (pode ser solto ou na pasta RetroTV) ou baixe na TV pelo Downloader. Eles aparecem aqui sozinhos.", "Procurar jogos") { procurarJogos() }
            else Lista()
        }
        if (situacao == Situacao.PRONTO && livreMb < 300) Row(
            Modifier.align(Alignment.BottomStart).padding(start = 40.dp, bottom = 12.dp)
                .background(Fundo.copy(alpha = .92f), RoundedCornerShape(14.dp))
                .background((if (livreMb < 20) Color(0xFFE0453A) else Amarelo).copy(alpha = .18f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val cor = if (livreMb < 20) Color(0xFFFF8A80) else Amarelo
            IconePendrive(cor)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(if (livreMb < 20) "Pendrive cheio" else "Pendrive quase cheio", color = cor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(if (livreMb < 20) "Só $livreMb MB livres: os jogos não vão conseguir salvar" else "Só $livreMb MB livres. Libere espaço no PC.",
                    color = Claro.copy(alpha = .75f), fontSize = 11.sp)
            }
        }
        Organizador.abrindo.collectAsState().value?.let {
            Text("Preparando $it…", color = Claro, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp).widthIn(max = 640.dp).background(Color(0xFF2A2537), RoundedCornerShape(12.dp)).padding(horizontal = 18.dp, vertical = 10.dp))
        }
        if (procurando) ProcurarJogos()
        if (escolhendo) EscolherArquivo()
        perguntar?.let { Pergunta(it) }
        opcoes?.let { Opcoes(it) }
        if (nova != null && !descanso && !abertura) NovaVersao(nova!!)
        if (avisoLegal) AvisoLegal()
        if (celularAberto) JanelaCelular(controles) { celularAberto = false }
    }

    @Composable
    private fun AvisoLegal() {
        val f = remember { FocusRequester() }
        androidx.compose.ui.window.Dialog({ avisoLegal = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            LaunchedEffect(Unit) { delay(60); runCatching { f.requestFocus() } }
            Column(Modifier.widthIn(max = 820.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF1A1724)).padding(horizontal = 34.dp, vertical = 26.dp)
                .teclasDeMenu { avisoLegal = false }) {
                Text("Aviso legal — Retro TV", color = Claro, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(14.dp))
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    TEXTO_LEGAL.forEach { (titulo, texto) ->
                        Text(androidx.compose.ui.text.buildAnnotatedString {
                            if (titulo.isNotEmpty()) { pushStyle(androidx.compose.ui.text.SpanStyle(color = Claro, fontWeight = FontWeight.Bold)); append("$titulo: "); pop() }
                            append(texto)
                        }, color = Claro.copy(alpha = .78f), fontSize = 13.sp, lineHeight = 18.sp)
                        Spacer(Modifier.height(9.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Botao("Fechar", Modifier.focusRequester(f)) { avisoLegal = false }
            }
        }
    }

    @Composable
    private fun Aviso(titulo: String, texto: String, botao: String, acao: () -> Unit) {
        val f = remember { FocusRequester() }
        LaunchedEffect(titulo) { runCatching { f.requestFocus() } }
        Column(Modifier.fillMaxSize().padding(48.dp)) {
            Marca()
            Spacer(Modifier.weight(1f))
            Text(titulo, color = Claro, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(texto, color = Apagado, fontSize = 17.sp, modifier = Modifier.widthIn(max = 560.dp))
            Spacer(Modifier.height(22.dp))
            Botao(botao, Modifier.focusRequester(f), aoClicar = acao)
            Spacer(Modifier.weight(1.4f))
        }
    }

    private enum class Filtro { TODOS, FAVORITOS }

    @Composable
    private fun Lista() {
        var filtro by remember { mutableStateOf<Any>(Filtro.TODOS) }
        val visiveis = remember(jogos, filtro, versao) {
            val l = when (val f = filtro) {
                Filtro.FAVORITOS -> jogos.filter(historico::favorito)
                is Plataforma -> jogos.filter { it.plataforma == f }
                else -> jogos
            }
            // jogados por último na frente; o resto em ordem alfabética
            l.sortedByDescending(historico::ultimo)
        }
        val primeiro = remember { FocusRequester() }
        SideEffect { ultimaFila = visiveis.takeLast((visiveis.size - 1) % 4 + 1).map { it.id }.toSet() }
        val grade = rememberLazyGridState()
        LaunchedEffect(Unit) { delay(80); runCatching { primeiro.requestFocus() } }
        SideEffect { naTela = visiveis.map { it.id } }
        // excluiu o último jogo de um videogame: a aba dele some, volta para Todos
        LaunchedEffect(jogos) { (filtro as? Plataforma)?.let { p -> if (jogos.none { it.plataforma == p }) filtro = Filtro.TODOS } }
        val vizinho = remember { FocusRequester() }
        LaunchedEffect(focarEm, jogos) {
            val id = focarEm ?: return@LaunchedEffect
            delay(200)
            if (runCatching { vizinho.requestFocus() }.getOrNull() != true) runCatching { grade.scrollToItem(0); delay(100); primeiro.requestFocus() }
            focarEm = null
        }
        val atual = emFoco ?: visiveis.firstOrNull() ?: jogos.first()

        Cenario(atual)
        // cada videogame pinta a sua aba: um brilho suave da cor dele no alto da tela (não pesa: é só um degradê)
        val corAba = (filtro as? Plataforma)?.let { Color(it.cor) }
        val brilho by animateColorAsState(corAba ?: Color.Transparent, tween(450), label = "brilho")
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to brilho.copy(alpha = brilho.alpha * .42f), .45f to brilho.copy(alpha = brilho.alpha * .12f), 1f to Color.Transparent)))
        Column(Modifier.fillMaxSize().padding(top = 26.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Marca()
                Spacer(Modifier.width(10.dp))
                // as abas cedem espaço (e rolam se preciso); o aviso do controle nunca fica cortado
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    Aba("Todos", filtro == Filtro.TODOS, quantos = jogos.size) { filtro = Filtro.TODOS }
                    Plataforma.entries.filter { p -> jogos.any { it.plataforma == p } }.forEach { p -> Aba(p.nome, filtro == p, cor = Color(p.cor), quantos = jogos.count { it.plataforma == p }) { filtro = p } }
                    Aba("Favoritos", filtro == Filtro.FAVORITOS, quantos = remember(jogos, versao) { jogos.count(historico::favorito) }) { filtro = Filtro.FAVORITOS }
                }
                Spacer(Modifier.width(12.dp))
                AvisoControle(controles)
            }
            Box(Modifier.fillMaxWidth().height(0.dp).zIndex(1f).padding(end = 48.dp), contentAlignment = Alignment.TopEnd) {
                Box(Modifier.wrapContentHeight(unbounded = true, align = Alignment.Top)) { chegou?.let { ChegouControle(it) } }
            }
            Destaque(atual)
            Legenda(visiveis.size, filtro)
            if (visiveis.isEmpty()) Text("Nenhum favorito ainda. Com um jogo selecionado, aperte X no controle Nintendo (Y nos outros), ou segure OK e escolha favoritos.",
                color = Apagado, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 48.dp, vertical = 30.dp))
            LazyVerticalGrid(
                GridCells.Fixed(4), Modifier.fillMaxWidth().weight(1f), grade,
                contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 12.dp, bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                itemsIndexed(visiveis, key = { _, j -> j.id }) { i, j ->
                    Cartao(j, (if (i == 0) Modifier.focusRequester(primeiro) else Modifier).then(if (j.id == focarEm) Modifier.focusRequester(vizinho) else Modifier))
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 48.dp, end = 40.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Aba("Procurar jogos", false, Modifier.onFocusChanged { if (it.isFocused) focoNaGrade = false }, tamanho = 12) { procurarJogos() }
                Text("© 2026 Retro TV ${BuildConfig.VERSION_NAME} — Desenvolvido por Thiago Cesar. Todos os direitos reservados.", color = Apagado, fontSize = 12.sp, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                Aba("📱 Controle virtual", false, tamanho = 12) { celularAberto = true }
                Spacer(Modifier.width(6.dp))
                Aba("Aviso legal", false, Modifier.focusRequester(legal).onFocusChanged { if (it.isFocused) focoNaGrade = false }, tamanho = 12) { avisoLegal = true }
            }
        }
    }

    @Composable
    private fun Cenario(j: Jogo) {
        // a capa em 24 px esticada já sai desfocada, sem custo para a TV
        val c = LocalContext.current
        AsyncImage(ImageRequest.Builder(c).data(j.capa).size(Size(24, 17)).crossfade(350).build(), null,
            Modifier.fillMaxSize().graphicsLayer { alpha = .55f }, contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Fundo.copy(alpha = .55f), Fundo.copy(alpha = .75f), Fundo))))
    }

    @Composable
    private fun Destaque(j: Jogo) {
        val ficha = remember(j) { Nomes.ficha(j) }
        val dados = remember(j, versao) { listOfNotNull(
            ficha?.ano,
            ficha?.jogadores,
            if (j.emPortugues) "Em português" else null,
            historico.ultimo(j).takeIf { it > 0 }?.let { "Jogado ${ha(it)}" } ?: "Ainda não jogado",
            historico.segundos(j).takeIf { it >= 60 }?.let { "${duracao(it)} no total" },
            if (historico.favorito(j)) "★ Favorito" else null,
        ).joinToString("   ·   ") }
        Column(Modifier.fillMaxWidth().height(122.dp).padding(horizontal = 48.dp), verticalArrangement = Arrangement.Center) {
            Text(j.titulo, color = Claro, fontSize = 34.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Selo(j.plataforma, grande = true)
                Spacer(Modifier.width(14.dp))
                Text(dados, color = Claro.copy(alpha = .82f), fontSize = 15.sp, maxLines = 1)
            }
            ficha?.let {
                Spacer(Modifier.height(8.dp))
                Text(it.resumo, color = Claro.copy(alpha = .68f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(.78f))
            }
        }
    }

    /** Quantos jogos há no pendrive e qual botão abre o jogo, pela letra do controle ligado. */
    @Composable
    private fun Legenda(quantos: Int, filtro: Any) = Row(Modifier.fillMaxWidth().padding(horizontal = 48.dp).height(26.dp), verticalAlignment = Alignment.CenterVertically) {
        val n = if (quantos == 1) "1 jogo" else "$quantos jogos"
        Text(when (filtro) {
            is Plataforma -> "$n de ${filtro.nome}"
            Filtro.FAVORITOS -> if (quantos == 1) "1 jogo favorito" else "$quantos jogos favoritos"
            else -> if (quantos == 1) "1 jogo instalado" else "$quantos jogos instalados"
        }, color = if (filtro is Plataforma) lerp(Color(filtro.cor), Color.White, .45f) else Amarelo, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.weight(1f))
        val nintendo = remember(controles) { Controle.conectados().any { Controle.nintendo(it) } || controles.any { it.celular } }
        Tecla(if (controles.isEmpty()) "OK" else "A", "Abrir o jogo", Verde)
        Spacer(Modifier.width(18.dp))
        if (controles.isNotEmpty()) { Tecla(if (nintendo) "X" else "Y", "Favorito", Apagado); Spacer(Modifier.width(18.dp)) }
        Tecla(if (controles.isEmpty()) "Segure OK" else "Segure A", if (controles.isEmpty()) "Favorito ou excluir" else "Excluir", Apagado)
    }

    @Composable
    private fun Tecla(botao: String, faz: String, cor: Color) {
        Text(botao, color = Fundo, fontSize = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, modifier = Modifier.background(cor, RoundedCornerShape(12.dp)).padding(horizontal = 9.dp, vertical = 2.dp))
        Spacer(Modifier.width(7.dp))
        Text(faz, color = Claro, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }

    @Composable
    private fun Aba(texto: String, ativa: Boolean, modifier: Modifier = Modifier, tamanho: Int = 14, cor: Color? = null, quantos: Int? = null, aoClicar: () -> Unit) {
        var foco by remember { mutableStateOf(false) }
        val toque = remember { MutableInteractionSource() }
        val tinta = if (foco) Fundo else if (ativa) (if (cor != null) Color.White else Claro) else Apagado
        Column(modifier.padding(end = 2.dp).clip(RoundedCornerShape(20.dp))
                .background(if (foco) Claro else if (ativa) cor ?: Claro.copy(alpha = .16f) else Color.Transparent)
                .onFocusChanged { foco = it.isFocused; if (it.isFocused) focoNaGrade = false }
                .combinedClickable(toque, null, onClick = aoClicar).padding(horizontal = 7.dp, vertical = if (quantos == null) 7.dp else 3.dp),
            horizontalAlignment = Alignment.Start) {
            // quantos jogos tem nessa aba, no canto de cima do nome
            if (quantos != null) Text("$quantos", color = if (foco || ativa) tinta else Color(0xFFF2B632), fontSize = 12.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(texto, color = tinta, fontSize = tamanho.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun Cartao(j: Jogo, modifier: Modifier) {
        var foco by remember { mutableStateOf(false) }
        val toque = remember { MutableInteractionSource() }
        val escala by animateFloatAsState(if (foco) 1.05f else 1f, label = "cartao")
        Column(modifier.graphicsLayer { scaleX = escala; scaleY = escala }
            .onFocusChanged { foco = it.isFocused; if (it.isFocused) { emFoco = j; focoNaGrade = true } }
            .combinedClickable(toque, null, onLongClick = { opcoes = j }, onClick = { escolher(j) })) {
            Box(Modifier.fillMaxWidth().aspectRatio(512f / 357f).contorno(foco).padding(4.dp).clip(RoundedCornerShape(8.dp)).background(Painel)) {
                if (j.capa == null) Column(Modifier.fillMaxSize().padding(14.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    Text(j.titulo, color = Claro, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 3)
                } else AsyncImage(j.capa, j.titulo, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp)) {
                Text(j.titulo, color = if (foco) Claro else Apagado, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Selo(j.plataforma)
                    if (j.emPortugues) Text("Em português", color = Verde, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }

    @Composable
    private fun Pergunta(j: Jogo) {
        val f = remember { FocusRequester() }
        BackHandler { perguntar = null }
        LaunchedEffect(j) { runCatching { f.requestFocus() } }
        androidx.compose.ui.window.Dialog({ perguntar = null }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            // o diálogo tem janela própria: os botões do controle chegam por aqui
            LaunchedEffect(j) { delay(60); runCatching { f.requestFocus() } }
            Row(Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF1A1724)).padding(26.dp).teclasDeMenu { perguntar = null }, verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(j.capa, null, Modifier.width(230.dp).aspectRatio(512f / 357f).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(26.dp))
                Column(Modifier.width(290.dp)) {
                    Text(j.titulo, color = Claro, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                    Spacer(Modifier.height(16.dp))
                    Botao("Continuar de onde parei", Modifier.fillMaxWidth().focusRequester(f)) { abrir(j, true) }
                    Spacer(Modifier.height(10.dp))
                    Botao("Abrir pela tela inicial", Modifier.fillMaxWidth()) { abrir(j, false) }
                }
            }
        }
    }

    private fun duracao(s: Long) = if (s < 3600) "${s / 60} min" else "${s / 3600} h ${s % 3600 / 60} min"
    private fun ha(t: Long): String {
        val m = (System.currentTimeMillis() - t) / 60000
        return when { m < 2 -> "agora há pouco"; m < 60 -> "há $m min"; m < 1440 -> "há ${m / 60} h"; m < 2880 -> "ontem"; else -> "há ${m / 1440} dias" }
    }
}
