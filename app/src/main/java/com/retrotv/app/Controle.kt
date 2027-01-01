package com.retrotv.app

import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import android.view.KeyEvent.*

/** Diferenças entre controles. Os botões do jogo seguem a POSIÇÃO; nos menus vale a LETRA impressa. */
object Controle {
    private const val NINTENDO = 0x057e

    fun nintendo(d: InputDevice?) = d?.vendorId == NINTENDO

    /** Vaga de cada controle (0 = Jogador 1). Vale para a tela de jogos e para o jogo; quem reconecta pega a vaga livre mais baixa. */
    private val vagas = LinkedHashMap<String, Int>()

    /** Controles ligados, com a vaga de cada um, do Jogador 1 ao 4. */
    @Synchronized fun jogadores(): List<Pair<Int, InputDevice>> {
        val ligados = conectados().sortedBy { it.id }
        vagas.keys.retainAll(ligados.map { it.descriptor }.toSet())
        ligados.forEach { d -> vagas.getOrPut(d.descriptor) { (0..3).firstOrNull { it !in vagas.values } ?: 3 } }
        return ligados.map { vagas.getValue(it.descriptor) to it }.sortedBy { it.first }
    }

    fun vaga(d: InputDevice): Int = jogadores().firstOrNull { it.second.descriptor == d.descriptor }?.first ?: 0

    fun conectados(): List<InputDevice> = InputDevice.getDeviceIds().toList().mapNotNull(InputDevice::getDevice).filter(::ehControle)

    /** Nome curto para o aviso do canto: "Nintendo Switch Pro Controller" vira "Pro Controller". */
    fun apelido(nome: String?): String {
        val n = nome.orEmpty().trim()
        return when {
            n.contains("Pro Controller", true) -> "Pro Controller"
            n.contains("Xbox", true) -> "Controle Xbox"
            n.contains("DualSense", true) -> "DualSense"
            n.contains("Joy-Con", true) -> "Joy-Con"
            n.isEmpty() -> "Controle"
            else -> n.take(22)
        }
    }

    fun ehControle(d: InputDevice?) = d != null && !d.isVirtual && d.vendorId != 0x18d1 &&
        d.supportsSource(InputDevice.SOURCE_GAMEPAD) && d.hasKeys(KEYCODE_BUTTON_A, KEYCODE_BUTTON_START).all { it }

    enum class Menu { OK, VOLTAR, FAVORITO }

    fun menu(e: KeyEvent): Menu? {
        val n = nintendo(e.device)
        return when (e.keyCode) {
            KEYCODE_BUTTON_A -> if (n) Menu.VOLTAR else Menu.OK
            KEYCODE_BUTTON_B -> if (n) Menu.OK else Menu.VOLTAR
            KEYCODE_BUTTON_START -> Menu.OK
            KEYCODE_BUTTON_Y -> Menu.FAVORITO
            KEYCODE_BACK, KEYCODE_ESCAPE -> Menu.VOLTAR
            else -> null
        }
    }

    /** Botão físico (padrão Android) -> botão do Super Nintendo na mesma posição. */
    fun jogo(codigo: Int): Int? = when (codigo) {
        KEYCODE_BUTTON_A -> KEYCODE_BUTTON_B
        KEYCODE_BUTTON_B -> KEYCODE_BUTTON_A
        KEYCODE_BUTTON_X -> KEYCODE_BUTTON_Y
        KEYCODE_BUTTON_Y -> KEYCODE_BUTTON_X
        KEYCODE_BUTTON_L1, KEYCODE_BUTTON_R1, KEYCODE_BUTTON_L2, KEYCODE_BUTTON_R2,
        KEYCODE_BUTTON_THUMBL, KEYCODE_BUTTON_THUMBR, KEYCODE_BUTTON_START, KEYCODE_BUTTON_SELECT,
        KEYCODE_DPAD_UP, KEYCODE_DPAD_DOWN, KEYCODE_DPAD_LEFT, KEYCODE_DPAD_RIGHT -> codigo
        // controle remoto da TV
        KEYCODE_DPAD_CENTER -> KEYCODE_BUTTON_B
        KEYCODE_MEDIA_PLAY_PAUSE -> KEYCODE_BUTTON_START
        // teclado do PC: Z X A S = B A Y X; Q W = L R; Enter = Start; Espaço = Select
        KEYCODE_Z -> KEYCODE_BUTTON_B
        KEYCODE_X -> KEYCODE_BUTTON_A
        KEYCODE_A -> KEYCODE_BUTTON_Y
        KEYCODE_S -> KEYCODE_BUTTON_X
        KEYCODE_Q -> KEYCODE_BUTTON_L1
        KEYCODE_W -> KEYCODE_BUTTON_R1
        KEYCODE_ENTER -> KEYCODE_BUTTON_START
        KEYCODE_SPACE -> KEYCODE_BUTTON_SELECT
        else -> null
    }
}

/** Dentro de diálogos (janela própria), traduz os botões do controle para OK e Voltar. */
@androidx.compose.runtime.Composable
fun androidx.compose.ui.Modifier.teclasDeMenu(voltar: () -> Unit): androidx.compose.ui.Modifier {
    val janela = androidx.compose.ui.platform.LocalView.current
    return this.then(androidx.compose.ui.Modifier.onPreviewKeyEventNativo { e ->
        if (e.keyCode == KEYCODE_BACK || e.keyCode == KEYCODE_ESCAPE) return@onPreviewKeyEventNativo false
        when (Controle.menu(e)) {
            Controle.Menu.OK -> { janela.rootView.dispatchKeyEvent(KeyEvent(e.downTime, e.eventTime, e.action, KEYCODE_DPAD_CENTER, e.repeatCount)); true }
            Controle.Menu.VOLTAR -> { if (e.action == ACTION_UP) voltar(); true }
            Controle.Menu.FAVORITO -> true
            null -> false
        }
    })
}

private fun androidx.compose.ui.Modifier.onPreviewKeyEventNativo(f: (KeyEvent) -> Boolean) =
    this.onPreviewKeyEvent { f(it.nativeKeyEvent) }
