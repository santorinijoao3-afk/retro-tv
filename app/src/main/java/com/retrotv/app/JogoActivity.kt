package com.retrotv.app

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.lifecycleScope
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.Variable
import com.swordfish.libretrodroid.ShaderConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.abs

/** Roda um jogo dentro do app: motor LibretroDroid + núcleo do console. */
class JogoActivity : ComponentActivity() {
    /** Ciclo de vida só do motor: a pausa do menu congela o jogo sem fechar a tela. */
    private class Motor : LifecycleOwner {
        val ciclo = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = ciclo
    }

    private enum class Imagem(val nome: String, val efeito: ShaderConfig) {
        MELHORADA("Melhorada", ShaderConfig.CUT3()), LEVE("Melhorada leve", ShaderConfig.CUT2()), NITIDA("Nítida", ShaderConfig.Sharp), SUAVE("Suave", ShaderConfig.Default), TV_ANTIGA("TV antiga", ShaderConfig.CRT)
    }

    /** PlayStation com o dobro da definição: a imagem já sai fina, então o filtro completo pesaria sem ganho (45 quadros na TV; no leve, 60). */
    private var dobrada = false
    /** Só para testes: --es opcoes "pesado=1" usa o filtro completo na definição dobrada, para provar que a proteção age. */
    private val pesado get() = "pesado=1" in intent.getStringExtra("opcoes").orEmpty()
    private fun efeito(i: Imagem) = if (dobrada && i == Imagem.MELHORADA && !pesado) Imagem.LEVE.efeito else i.efeito

    private val motor = Motor()
    private var tela: GLRetroView? = null
    private lateinit var biblioteca: Biblioteca
    private lateinit var plataforma: Plataforma
    private lateinit var arquivo: File
    private val base get() = arquivo.nameWithoutExtension

    private var pronto = false
    private var pausado by mutableStateOf(false)
    private var recado by mutableStateOf<String?>(null)
    /** null = tudo certo; true = controle caiu (jogo pausado); false = acabou de voltar. */
    private var semControle by mutableStateOf<Boolean?>(null)
    private var totalControles = 0
    /** null = pendrive ok; true = saiu (jogo pausado); false = acabou de voltar. */
    private var semPendrive by mutableStateOf<Boolean?>(null)
    /** MB livres no pendrive (só para avisar quando estiver acabando). */
    private var livreMb by mutableStateOf(Long.MAX_VALUE)
    /** Calor da TV (nível do próprio Android): 2 = esquentando (75 °C nesta TV), 3 ou mais = quente demais. */
    private var calor by mutableStateOf(0)
    /** Tela grande de calor (80 °C ou mais): pausa, salva e recomenda desligar a TV. */
    private var telaCalor by mutableStateOf(false)
    private var grausEstimados by mutableStateOf(0)
    private var calorDispensadoEm = 0L
    private var avisoCalorVisivel by mutableStateOf(false)
    private var ultimoAvisoCalor = 0L
    private val termometro by lazy {
        if (android.os.Build.VERSION.SDK_INT >= 29) android.os.PowerManager.OnThermalStatusChangedListener { n -> mudouCalor(n) } else null
    }
    private val mudouCelular: () -> Unit = { conferirControles() }
    private val aparelhos = object : android.hardware.input.InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(id: Int) = conferirControles()
        override fun onInputDeviceRemoved(id: Int) = conferirControles()
        override fun onInputDeviceChanged(id: Int) = conferirControles()
    }
    private var erro by mutableStateOf<String?>(null)
    /** Guia de botões: aparece ao abrir um jogo do início (some no primeiro botão) e fica ao lado do menu de pausa. */
    private val guia by lazy { Guia.de(this, base, plataforma) }
    private var guiaAbertura by mutableStateOf(false)
    private var guiaAoAbrir by mutableStateOf(true)
    private var teclaDoGuia = 0
    private var saindo by mutableStateOf(false)
    private var temEstado by mutableStateOf(false)
    private var imagem by mutableStateOf(Imagem.NITIDA)
    /** O filtro ligado agora: pode ser mais leve que o escolhido, se a tela pesar. */
    private var emUso = Imagem.NITIDA
    private var ultimaSram = 0
    private lateinit var caminho: File
    /** Jogo europeu roda a 50 quadros; a pessoa pode preferir 60 (mais liso e mais rápido). */
    private var europeu by mutableStateOf(false)
    private val chave60 get() = "60:" + plataforma.pasta + "/" + arquivo.name
    private val em60 get() = ajustes.getBoolean(chave60, plataforma == Plataforma.MEGA)

    private var jogando = 0L
    private var desde = 0L

    private val portas = LinkedHashMap<String, Int>()
    private var vistos = Controle.jogadores().map { it.second.chave }.toSet()
    private val apertados = HashSet<Pair<Int, Int>>()
    private val direcao = HashMap<Int, Pair<Int, Int>>()
    private val ajustes by lazy { getSharedPreferences("jogo", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        biblioteca = Biblioteca(File(intent.getStringExtra("raiz")!!))
        arquivo = File(intent.getStringExtra("arquivo")!!)
        plataforma = Plataforma.de(intent.getStringExtra("plataforma")) ?: Plataforma.SNES
        imagem = Imagem.entries.firstOrNull { it.name == (intent.getStringExtra("opcoes")?.substringAfter("filtro=", "")?.substringBefore(';')?.ifEmpty { null } ?: ajustes.getString("filtro", null)) } ?: Imagem.entries[0]
        emUso = imagem
        dobrada = plataforma == Plataforma.PS1
        // o Android pode recriar a tela sozinho: aí sempre volta de onde estava
        val continuar = intent.getBooleanExtra("continuar", false) || savedInstanceState != null

        guiaAoAbrir = ajustes.getBoolean("guia", true)
        guiaAbertura = guiaAoAbrir && !continuar

        val raiz = FrameLayout(this).apply { setBackgroundColor(android.graphics.Color.BLACK) }
        totalControles = Controle.jogadores().size
        Celular.ouvintes += mudouCelular
        if (android.os.Build.VERSION.SDK_INT >= 29) termometro?.let { getSystemService(android.os.PowerManager::class.java).addThermalStatusListener(it) }
        getSystemService(android.hardware.input.InputManager::class.java).registerInputDeviceListener(aparelhos, null)
        val menu = ComposeView(this).apply { setContent { Camada() } }
        raiz.addView(menu, FrameLayout.LayoutParams(-1, -1))
        setContentView(raiz)

        lifecycleScope.launch {
            val lido = runCatching {
                withContext(Dispatchers.IO) {
                    temEstado = estado("manual").exists()
                    if (plataforma.porCaminho) caminho = Arquivos.caminho(arquivo, plataforma, cacheDir)
                    Triple(if (plataforma.porCaminho) null else Arquivos.lerJogo(arquivo, plataforma),
                        biblioteca.save(base, plataforma).takeIf { it.exists() }?.readBytes(),
                        if (continuar) estado("auto").takeIf { it.exists() }?.let { Arquivos.descompactar(it.readBytes()) } else null)
                }
            }.getOrElse { Log.e(TAG, "leitura", it); erro = "Não consegui ler este jogo. Confira se o pendrive está conectado e se o arquivo abre no PC."; return@launch }
            iniciar(raiz, lido.first, lido.second, lido.third)
        }
    }

    private fun estado(n: String) = biblioteca.estado(base, plataforma, n)

    private suspend fun iniciar(raiz: FrameLayout, jogo: ByteArray?, sram: ByteArray?, continuar: ByteArray?) {
        ultimaSram = sram?.contentHashCode() ?: 0
        europeu = when (plataforma) {
            Plataforma.SNES -> jogo != null && Arquivos.snesEuropeu(jogo)
            Plataforma.MEGA -> withContext(Dispatchers.IO) { Arquivos.megaEuropeu(caminho) }
            else -> false
        }
        val dados = GLRetroViewData(this).apply {
            coreFilePath = plataforma.nucleo
            if (jogo == null) gameFilePath = caminho.path
            else gameFileBytes = if (europeu && em60) Arquivos.semTravaDeRegiao(jogo) else jogo
            saveRAMState = sram
            systemDirectory = biblioteca.sistema.path
            savesDirectory = filesDir.path
            shader = efeito(imagem)
            // sempre explícito: o motor guarda a escolha do jogo anterior enquanto o processo vive
            variables = when (plataforma) {
                Plataforma.SNES -> arrayOf(Variable("snes9x_region", if (europeu && em60) "ntsc" else "auto"),
                    // menos personagens piscando; o chão do Mario Kart em alta definição derruba para 36-58 quadros na TV
                    Variable("snes9x_mode7_hires", "disabled"), Variable("snes9x_reduce_sprite_flicker", "enabled"))
                // jogo europeu que recusa console americano: fica europeu, mas com a imagem em 60 quadros
                Plataforma.MEGA -> if (europeu && em60 && base in TRAVA_EUROPA) arrayOf(Variable("genesis_plus_gx_region_detect", "pal"), Variable("genesis_plus_gx_vdp_mode", "60hz"), Variable("genesis_plus_gx_no_sprite_limit", "enabled"))
                    else arrayOf(Variable("genesis_plus_gx_region_detect", if (europeu && em60) "ntsc-u" else "auto"), Variable("genesis_plus_gx_vdp_mode", "auto"), Variable("genesis_plus_gx_no_sprite_limit", "enabled"))
                // sem pular quadros nem mexer na velocidade: fluidez constante
                Plataforma.PS1 -> arrayOf(Variable("pcsx_rearmed_frameskip_type", "disabled"),
                    // o dobro da definição nos jogos em 3D
                    Variable(DEFINICAO_PS1, "enabled"), Variable("pcsx_rearmed_rgb32_output", "enabled"), Variable("pcsx_rearmed_drc", if (android.os.Build.SUPPORTED_ABIS[0].startsWith("x86")) "disabled" else "enabled"))
                Plataforma.ARCADE -> arrayOf(Variable("fbneo-frameskip-type", "disabled"))
                // BIOS embutido (não precisa de arquivo da Nintendo) e sem pular quadros
                Plataforma.GBA -> arrayOf(Variable("gpsp_bios", "builtin"), Variable("gpsp_frameskip", "disabled"), Variable("gpsp_drc", if (android.os.Build.SUPPORTED_ABIS[0].startsWith("x86")) "disabled" else "enabled"))
                Plataforma.NES -> arrayOf(Variable("fceumm_nospritelimit", "enabled"))
            } + intent.getStringExtra("opcoes").orEmpty().split(';').filter { '=' in it }.map { Variable(it.substringBefore('='), it.substringAfter('=')) } // só para testes
            rumbleEventsEnabled = false
        }
        val v = GLRetroView(this, dados)
        v.isFocusable = false
        tela = v
        motor.ciclo.addObserver(v)
        motor.ciclo.currentState = Lifecycle.State.CREATED
        raiz.addView(v, 0, FrameLayout.LayoutParams(-1, -1))
        lifecycleScope.launch { v.getGLRetroErrors().collect { Log.e(TAG, "motor $it"); erro = "Este jogo não abriu (código $it). O arquivo pode estar incompleto ou ser de outro console." } }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) motor.ciclo.currentState = Lifecycle.State.RESUMED
        v.getGLRetroEvents().first { it is GLRetroView.GLRetroEvents.FrameRendered }
        if (continuar != null) {
            val ok = withContext(Dispatchers.IO) { v.unserializeState(continuar) }
            avisar(if (ok) "Continuando de onde você parou" else "Não deu para continuar; abri do início")
        }
        // controle de 6 botões nos jogos de luta que usam (no automático os socos do Street Fighter não saíam)
        if (base in SEIS_BOTOES) runCatching { for (porta in 0..1) {
            val tipos = v.getControllers().getOrNull(porta).orEmpty()
            Log.i("RetroTV", "controles $porta: ${tipos.joinToString { "${it.id}=${it.description}" }}")
            tipos.firstOrNull { it.description == "MD Joypad 6 Button" }?.let { v.setControllerType(porta, it.id) }
        } }
        pronto = true
        desde = SystemClock.elapsedRealtime()
        if (guiaAbertura) lifecycleScope.launch { delay(12_000); guiaAbertura = false }
        lifecycleScope.launch { vigiarFluidez(v) }
        lifecycleScope.launch { vigiarCalor() }
        lifecycleScope.launch { vigiarPendrive() }
        // progresso salvo pelo próprio jogo: vai para o pendrive poucos segundos depois
        while (lifecycleScope.isActive) {
            delay(8000)
            if (!pausado && pronto) runCatching { gravarSram(withContext(Dispatchers.IO) { v.serializeSRAM() }) }
        }
    }

    /**
     * Fluidez vem antes da imagem: algumas telas pesam mais no filtro. Se os quadros caem por uns 3 s seguidos,
     * usa um filtro mais leve; um minuto depois tenta voltar, e se cair de novo fica no leve até fechar o jogo.
     */
    private suspend fun vigiarFluidez(v: GLRetroView) {
        val quadros = java.util.concurrent.atomic.AtomicInteger()
        lifecycleScope.launch { v.getGLRetroEvents().collect { if (it is GLRetroView.GLRetroEvents.FrameRendered) quadros.incrementAndGet() } }
        var melhor = 0f; var ruins = 0; var quedas = 0; var aliviadoEm = 0L; var escolhida = imagem
        while (lifecycleScope.isActive) {
            val t0 = SystemClock.elapsedRealtime(); val desdeAntes = desde
            quadros.set(0)
            delay(1500)
            val fps = quadros.get() * 1000f / (SystemClock.elapsedRealtime() - t0)
            // pausa ou retorno no meio da medida: não vale
            if (pausado || saindo || desde != desdeAntes || motor.ciclo.currentState != Lifecycle.State.RESUMED) { ruins = 0; continue }
            if (imagem != escolhida) { escolhida = imagem; emUso = imagem; quedas = 0; ruins = 0; continue }
            if (fps > melhor && fps < 61f) melhor = fps
            // na definição dobrada o certo é 60 desde o começo: assim percebe também o jogo que nunca chegou lá
            val esperado = if (dobrada && "Europe" !in base) 60f else melhor
            ruins = if (esperado > 40f && fps < esperado * .95f) ruins + 1 else 0
            val leve = when (emUso) { Imagem.MELHORADA -> Imagem.LEVE; Imagem.LEVE, Imagem.TV_ANTIGA -> Imagem.NITIDA; else -> null }
            if (ruins >= 2 && dobrada) {
                // PlayStation: primeiro volta à definição normal, que já foi medida a 60 em todos; não tenta de novo nesta partida
                Log.i(TAG, "fluidez $fps de $esperado: definição normal")
                dobrada = false; v.updateVariables(Variable(DEFINICAO_PS1, "disabled")); v.shader = efeito(emUso); ruins = 0
            } else if (ruins >= 2 && leve != null) {
                Log.i(TAG, "fluidez $fps de $melhor: ${emUso.nome} -> ${leve.nome}")
                emUso = leve; v.shader = leve.efeito; quedas++; ruins = 0; aliviadoEm = SystemClock.elapsedRealtime()
            } else if (emUso != imagem && quedas < 3 && SystemClock.elapsedRealtime() - aliviadoEm > 60_000) {
                Log.i(TAG, "fluidez: volta para ${imagem.nome}")
                emUso = imagem; v.shader = efeito(imagem); ruins = 0
            }
        }
    }

    private fun gravarSram(b: ByteArray) {
        val h = b.contentHashCode()
        if (b.isEmpty() || h == ultimaSram) return
        val destino = biblioteca.save(base, plataforma)
        // memória ainda em branco (jogo recém-aberto) não cria arquivo
        if (!destino.exists() && b.all { it == b[0] }) { ultimaSram = h; return }
        ultimaSram = h
        gravador.execute { runCatching { Arquivos.gravar(destino, b) }.onFailure { Log.e(TAG, "sram", it); ultimaSram = 0; runOnUiThread { avisar("Não consegui salvar no pendrive") } } }
    }

    private fun pausar() {
        if (!pronto || pausado) return
        medirEspaco()
        soltarTudo()
        guiaAbertura = false
        motor.ciclo.currentState = Lifecycle.State.STARTED
        jogando += SystemClock.elapsedRealtime() - desde
        pausado = true
        guardarAuto()
    }

    private fun retomar() {
        if (!pausado) return
        if (semPendrive == true) return avisar("Recoloque o pendrive para continuar")
        semPendrive = null
        pausado = false
        semControle = null
        telaCalor = false
        desde = SystemClock.elapsedRealtime()
        motor.ciclo.currentState = Lifecycle.State.RESUMED
    }

    /** Com o motor parado: guarda o ponto exato e o progresso do jogo. */
    private fun guardarAuto(aoFim: (Boolean) -> Unit = {}) {
        val v = tela ?: return aoFim(false)
        val b = runCatching { v.serializeState(false) }.getOrNull()
        runCatching { gravarSram(v.serializeSRAM(false)) }
        gravador.execute {
            val ok = b != null && b.isNotEmpty() && runCatching { Arquivos.gravar(estado("auto"), Arquivos.compactar(b)) }.onFailure { Log.e(TAG, "auto", it) }.isSuccess
            runOnUiThread { aoFim(ok) }
        }
    }

    private fun salvar() {
        if (semPendrive == true) return avisar("Recoloque o pendrive para salvar")
        medirEspaco()
        if (livreMb < 20) return avisar("Pendrive cheio: não deu para salvar")
        val b = runCatching { tela!!.serializeState(false) }.getOrNull() ?: return avisar("Não consegui salvar")
        gravador.execute {
            val ok = runCatching { Arquivos.gravar(estado("manual"), Arquivos.compactar(b)) }.isSuccess
            runOnUiThread { if (ok) temEstado = true; avisar(if (ok) "Jogo salvo" else "Não consegui salvar no pendrive") }
        }
    }

    private fun carregar() = lifecycleScope.launch {
        val b = withContext(Dispatchers.IO) { runCatching { Arquivos.descompactar(estado("manual").readBytes()) }.getOrNull() }
        if (b != null && tela!!.unserializeState(b, false)) { retomar(); avisar("Jogo carregado") } else avisar("Não consegui carregar")
    }

    /** A região só vale ao ligar o jogo: guarda o ponto e abre de novo de onde estava. */
    private fun trocarVelocidade() {
        if (saindo) return
        saindo = true
        guardarAuto { ok ->
            saindo = false
            if (!ok) return@guardarAuto avisar("Não consegui trocar a velocidade")
            ajustes.edit().putBoolean(chave60, !em60).commit()
            recreate()
        }
    }

    private fun sair() {
        if (saindo) return
        saindo = true
        gravador.execute { runOnUiThread {
            setResult(RESULT_OK, Intent().putExtra("id", plataforma.pasta + "/" + arquivo.name).putExtra("segundos", jogando / 1000))
            finish()
        } }
    }

    private fun avisar(t: String) { recado = t; lifecycleScope.launch { delay(2600); if (recado == t) recado = null } }

    override fun onResume() {
        super.onResume()
        if (tela != null && !pausado) motor.ciclo.currentState = Lifecycle.State.RESUMED
    }

    override fun onPause() {
        if (pronto) pausar() else if (tela != null) motor.ciclo.currentState = Lifecycle.State.STARTED
        super.onPause()
    }

    /** Controle caiu (bateria, Bluetooth): pausa e salva na hora. Voltou: avisa para continuar. */
    private fun conferirControles() {
        portas.clear()
        val lista = Controle.jogadores()
        val agora = lista.size
        if (agora > totalControles && semControle != true && pronto)
            lista.lastOrNull { (_, l) -> l.chave !in vistos }?.let { (n, l) -> avisar("${l.nome} conectado: Jogador ${n + 1}") }
        vistos = lista.map { it.second.chave }.toSet()
        if (agora < totalControles && pronto && erro == null) {
            semControle = true
            pausar()
            Log.i(TAG, "controle desconectou: $totalControles -> $agora")
        } else if (agora > totalControles && semControle == true) {
            semControle = false
            Log.i(TAG, "controle voltou: $totalControles -> $agora")
        }
        totalControles = agora
    }

    private fun mudouCalor(n: Int) {
        val antes = calor
        calor = n
        Log.i(TAG, "calor $antes -> $n")
        when {
            n >= 3 -> abrirTelaCalor()
            n == 2 && antes < 2 && SystemClock.elapsedRealtime() - ultimoAvisoCalor > 10 * 60_000L -> {
                ultimoAvisoCalor = SystemClock.elapsedRealtime()
                avisoCalorVisivel = true
                lifecycleScope.launch { delay(9000); avisoCalorVisivel = false }
            }
        }
        if (n < 2) avisoCalorVisivel = false
    }

    private fun pendriveLigado() = File(biblioteca.raiz, "jogos").isDirectory

    private fun medirEspaco() {
        livreMb = intent.getLongExtra("teste_livre_mb", -1L).takeIf { it >= 0 } ?: (biblioteca.raiz.usableSpace / 1_048_576L)
    }

    /** Confere o pendrive a cada 2 s: se sair, pausa na hora; se voltar, avisa. Mede o espaço a cada minuto. */
    private suspend fun vigiarPendrive() {
        medirEspaco()
        var n = 0
        while (lifecycleScope.isActive) {
            delay(2_000)
            val ok = withContext(Dispatchers.IO) { pendriveLigado() }
            if (!ok && semPendrive != true && pronto && erro == null) {
                Log.i(TAG, "pendrive saiu")
                semPendrive = true
                if (pausado) Unit else { soltarTudo(); motor.ciclo.currentState = Lifecycle.State.STARTED; jogando += SystemClock.elapsedRealtime() - desde; pausado = true }
            } else if (ok && semPendrive == true) {
                Log.i(TAG, "pendrive voltou")
                semPendrive = false
                medirEspaco()
            }
            if (++n % 30 == 0 && ok) withContext(Dispatchers.IO) { medirEspaco() }
        }
    }

    private fun abrirTelaCalor() {
        if (!pronto || telaCalor || SystemClock.elapsedRealtime() - calorDispensadoEm < 10 * 60_000L) return
        Log.i(TAG, "tela de calor: ~$grausEstimados °C, nível $calor")
        telaCalor = true
        pausar()
    }

    /**
     * Graus aproximados pela margem térmica do Android: 1,0 = limite "severo" (95 °C nesta TV) e cada
     * 0,1 equivale a 3 °C (regra do próprio Android: 30 °C entre 0 e 1). 80 °C ≈ margem 0,5.
     */
    private suspend fun vigiarCalor() {
        if (android.os.Build.VERSION.SDK_INT < 30) return
        val pm = getSystemService(android.os.PowerManager::class.java)
        while (lifecycleScope.isActive) {
            delay(10_000)
            val h = runCatching { pm.getThermalHeadroom(0) }.getOrDefault(Float.NaN)
            if (h.isNaN()) continue
            grausEstimados = (LIMITE_SEVERO - 30f * (1f - h)).toInt()
            if (grausEstimados >= 80) abrirTelaCalor()
        }
    }

    override fun onDestroy() {
        if (android.os.Build.VERSION.SDK_INT >= 29) termometro?.let { getSystemService(android.os.PowerManager::class.java).removeThermalStatusListener(it) }
        getSystemService(android.hardware.input.InputManager::class.java).unregisterInputDeviceListener(aparelhos)
        Celular.ouvintes -= mudouCelular
        if (tela != null) motor.ciclo.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
        // saiu do jogo de verdade: o processo do jogo fecha e devolve a memória (Fire TV Stick tem pouca).
        // Fica para depois do que falta gravar; com Home ou troca de velocidade não fecha.
        if (isFinishing && !isChangingConfigurations) gravador.execute {
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, 500)
        }
    }

    // ---------- controle ----------

    private fun porta(d: InputDevice?): Int {
        if (!Controle.ehControle(d)) return 0
        // mesmo número que aparece na tela de jogos (Jogador 1 a 4)
        return portas.getOrPut(d!!.descriptor) { Controle.vaga(d) }
    }

    private fun soltarTudo() {
        val v = tela ?: return
        apertados.forEach { (p, c) -> v.sendKeyEvent(KeyEvent.ACTION_UP, c, p) }
        apertados.clear()
        direcao.keys.forEach { v.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, 0f, 0f, it) }
        direcao.clear()
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_VOLUME_UP || e.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || e.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) return super.dispatchKeyEvent(e)
        val solta = e.action == KeyEvent.ACTION_UP
        if (pausado || erro != null) {
            if (e.keyCode == KeyEvent.KEYCODE_BUTTON_MODE) { if (solta) retomar(); return true }
            return when (Controle.menu(e)) {
                Controle.Menu.OK -> super.dispatchKeyEvent(KeyEvent(e.downTime, e.eventTime, e.action, KeyEvent.KEYCODE_DPAD_CENTER, e.repeatCount))
                Controle.Menu.VOLTAR -> { if (solta) { if (erro != null) sair() else retomar() }; true }
                Controle.Menu.FAVORITO -> { if (solta && pausado) { guiaAoAbrir = !guiaAoAbrir; ajustes.edit().putBoolean("guia", guiaAoAbrir).apply() }; true }
                null -> super.dispatchKeyEvent(e)
            }
        }
        when (e.keyCode) {
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_MODE, KeyEvent.KEYCODE_MENU -> {
                if (solta) { if (pronto) pausar() else if (e.keyCode == KeyEvent.KEYCODE_BACK) finish() }
                return true
            }
        }
        val c = Controle.jogo(e.keyCode) ?: return super.dispatchKeyEvent(e)
        // o primeiro botão só fecha o guia; não vale para o jogo
        if (guiaAbertura && !solta) { if (pronto) { guiaAbertura = false; teclaDoGuia = e.keyCode }; return true }
        if (teclaDoGuia == e.keyCode) { if (solta) teclaDoGuia = 0; return true }
        if (e.repeatCount > 0) return true
        val p = Celular.vagaDoToque(e) ?: porta(e.device)
        tela?.sendKeyEvent(e.action, c, p)
        if (solta) apertados -= p to c else apertados += p to c
        if ((p to KeyEvent.KEYCODE_BUTTON_START) in apertados && (p to KeyEvent.KEYCODE_BUTTON_SELECT) in apertados) pausar()
        return true
    }

    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        if (pausado || erro != null || !e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(e)
        fun eixo(hat: Int, analogico: Int): Int {
            val h = e.getAxisValue(hat); if (abs(h) > .5f) return if (h > 0) 1 else -1
            val a = e.getAxisValue(analogico); return if (a > .45f) 1 else if (a < -.45f) -1 else 0
        }
        val p = porta(e.device)
        val d = eixo(MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_X) to eixo(MotionEvent.AXIS_HAT_Y, MotionEvent.AXIS_Y)
        if (direcao.put(p, d) != d) tela?.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, d.first.toFloat(), d.second.toFloat(), p)
        return true
    }

    // ---------- menu de pausa ----------

    @Composable
    private fun Camada() = Box(Modifier.fillMaxSize()) {
        when {
            erro != null -> Erro(erro!!)
            telaCalor -> TelaCalor()
            pausado -> Pausa()
            guiaAbertura -> Box(Modifier.fillMaxSize().background(Fundo.copy(alpha = .55f)), contentAlignment = Alignment.Center) {
                noPadraoNintendo().let { n -> PainelGuia(guia, n, "Aperte qualquer botão para jogar  ·  ${if (n) "+ e −" else "Menu e View"} juntos abrem o menu") }
            }
        }
        if (avisoCalorVisivel && !pausado) Row(
            Modifier.align(Alignment.TopEnd).padding(top = 24.dp, end = 28.dp)
                .background(Fundo.copy(alpha = .88f), androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("🌡", fontSize = 22.sp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("A TV está esquentando", color = Amarelo, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Que tal uma pausa? Aperte o Home do controle.", color = Claro.copy(alpha = .8f), fontSize = 12.sp)
            }
        }
        recado?.let {
            Text(it, color = Fundo, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp)
                .background(Claro, androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 8.dp))
        }
    }

    // sem controle ligado: na TV do Thiago mostra o controle dele; na versão pública, o Xbox (o mais comum)
    private fun noPadraoNintendo() = "xbox=1" !in intent.getStringExtra("opcoes").orEmpty() &&
        Controle.conectados().let { c -> (c.isEmpty() && !BuildConfig.PUBLICA) || c.any { Controle.nintendo(it) } || Celular.ligados.isNotEmpty() }

    @Composable
    private fun Pausa() {
        val f = remember { FocusRequester() }
        LaunchedEffect(Unit) { delay(60); runCatching { f.requestFocus() } }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Fundo.copy(alpha = .97f), .42f to Fundo.copy(alpha = .9f), 1f to Fundo.copy(alpha = .25f)))) {
            Column(Modifier.fillMaxHeight().width(410.dp).padding(start = 40.dp, top = 30.dp, bottom = 24.dp), verticalArrangement = Arrangement.Center) {
                Text(intent.getStringExtra("titulo").orEmpty(), color = Claro, fontSize = 27.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Selo(plataforma, grande = true)
                semControle?.let { caiu -> Spacer(Modifier.height(16.dp)); AvisoQueda(caiu) }
                semPendrive?.let { saiu -> Spacer(Modifier.height(16.dp)); AvisoPendrive(saiu) }
                if (semPendrive == null && livreMb < 100) { Spacer(Modifier.height(16.dp)); AvisoEspaco(livreMb) }
                Spacer(Modifier.height(20.dp))
                val m = Modifier.fillMaxWidth()
                Botao("Continuar", m.focusRequester(f), ligado = !saindo) { retomar() }
                Spacer(Modifier.height(8.dp))
                Botao("Salvar jogo", m, ligado = !saindo) { salvar() }
                Spacer(Modifier.height(8.dp))
                Botao("Carregar jogo salvo", m, ligado = temEstado && !saindo) { carregar() }
                Spacer(Modifier.height(8.dp))
                Botao("Imagem", m, imagem.nome, ligado = !saindo) {
                    imagem = Imagem.entries[(imagem.ordinal + 1) % Imagem.entries.size]
                    ajustes.edit().putString("filtro", imagem.name).apply(); tela?.shader = efeito(imagem)
                }
                if (europeu) {
                    Spacer(Modifier.height(8.dp))
                    Botao("Velocidade", m, if (em60) "60 (acelerado)" else "50 (original)", ligado = !saindo) { trocarVelocidade() }
                }
                Spacer(Modifier.height(8.dp))
                Botao("Reiniciar", m, ligado = !saindo) { tela?.reset(false); retomar() }
                Spacer(Modifier.height(8.dp))
                Botao(if (saindo) "Salvando…" else "Sair para os jogos", m, ligado = !saindo) { sair() }
            }
            val n = noPadraoNintendo()
            PainelGuia(guia, n, "${if (n) "X" else "Y"}: mostrar ao abrir o jogo — ${if (guiaAoAbrir) "SIM" else "NÃO"}", Modifier.align(Alignment.CenterEnd).padding(end = 24.dp))
        }
    }

    @Composable
    private fun AvisoQueda(caiu: Boolean) = Row(
        Modifier.fillMaxWidth().background((if (caiu) androidx.compose.ui.graphics.Color(0xFFE0453A) else Verde).copy(alpha = .16f), androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconeControle(!caiu)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(if (caiu) "Controle desconectado" else "Controle conectado de novo", color = if (caiu) androidx.compose.ui.graphics.Color(0xFFFF8A80) else Verde,
                fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(if (caiu) "Jogo pausado e salvo. Aperte o Home do controle para ligar." else "Tudo certo! Aperte Continuar para voltar ao jogo.",
                color = Claro.copy(alpha = .8f), fontSize = 12.sp)
        }
    }

    @Composable
    private fun Faixa(cor: androidx.compose.ui.graphics.Color, titulo: String, texto: String) = Row(
        Modifier.fillMaxWidth().background(cor.copy(alpha = .16f), androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconePendrive(cor)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(titulo, color = cor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(texto, color = Claro.copy(alpha = .8f), fontSize = 12.sp)
        }
    }

    @Composable
    private fun AvisoPendrive(saiu: Boolean) =
        if (saiu) Faixa(androidx.compose.ui.graphics.Color(0xFFFF8A80), "Pendrive desconectado", "Jogo pausado. Coloque o pendrive de volta para continuar e salvar.")
        else Faixa(Verde, "Pendrive conectado de novo", "Tudo certo! Aperte Continuar para voltar ao jogo.")

    @Composable
    private fun AvisoEspaco(mb: Long) =
        if (mb < 20) Faixa(androidx.compose.ui.graphics.Color(0xFFFF8A80), "Pendrive cheio", "Só $mb MB livres: não dá para salvar. Apague algo do pendrive no PC.")
        else Faixa(Amarelo, "Pendrive quase cheio", "Só $mb MB livres. Ainda salva, mas é bom liberar espaço no PC.")

    @Composable
    private fun TelaCalor() {
        val f = remember { FocusRequester() }
        LaunchedEffect(Unit) { delay(60); runCatching { f.requestFocus() } }
        val vermelho = androidx.compose.ui.graphics.Color(0xFFE0453A)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to androidx.compose.ui.graphics.Color(0xFF2A0D0D), 1f to Fundo)), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 760.dp).padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🌡", fontSize = 72.sp)
                Spacer(Modifier.height(10.dp))
                Text(if (grausEstimados >= 80) "A TV está muito quente (cerca de $grausEstimados °C)" else "A TV está muito quente",
                    color = androidx.compose.ui.graphics.Color(0xFFFF8A80), fontSize = 32.sp, fontWeight = FontWeight.Black, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Text("O jogo foi pausado e salvo. Recomendamos desligar a TV por alguns minutos para ela esfriar.",
                    color = Claro, fontSize = 19.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("Esta TV não foi feita para jogar por muito tempo seguido. Deixe o ambiente ventilado e não cubra a parte de trás.",
                    color = Claro.copy(alpha = .7f), fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(28.dp))
                Botao(if (saindo) "Salvando…" else "Salvar e sair dos jogos", Modifier.width(360.dp).focusRequester(f), ligado = !saindo) { sair() }
                Spacer(Modifier.height(10.dp))
                Botao("Continuar mesmo assim", Modifier.width(360.dp), ligado = !saindo) {
                    calorDispensadoEm = SystemClock.elapsedRealtime(); telaCalor = false; retomar()
                }
            }
        }
    }

    @Composable
    private fun Erro(t: String) {
        val f = remember { FocusRequester() }
        LaunchedEffect(Unit) { delay(60); runCatching { f.requestFocus() } }
        Column(Modifier.fillMaxSize().background(Fundo).padding(48.dp), verticalArrangement = Arrangement.Center) {
            Text(t, color = Claro, fontSize = 20.sp, modifier = Modifier.widthIn(max = 620.dp))
            Spacer(Modifier.height(20.dp))
            Botao("Voltar para os jogos", Modifier.focusRequester(f)) { sair() }
        }
    }

    private companion object {

        const val TAG = "RetroTV"
        /** Limite "severo" do sensor desta TV TCL (dumpsys thermalservice). */
        const val LIMITE_SEVERO = 95f
        val gravador = Executors.newSingleThreadExecutor()
    }
}

/** Jogos europeus de Mega Drive que mostram aviso de região se o console for americano. */
private const val DEFINICAO_PS1 = "pcsx_rearmed_neon_enhancement_enable"
private val SEIS_BOTOES = setOf("Street Fighter II' - Special Champion Edition (Europe)")
private val TRAVA_EUROPA = setOf("Street Fighter II' - Special Champion Edition (Europe)")
