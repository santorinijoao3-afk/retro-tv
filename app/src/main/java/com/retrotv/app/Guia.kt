package com.retrotv.app

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** O que cada botão faz no jogo (assets/botoes.txt), pela letra impressa num controle no padrão Nintendo. */
class Guia(val itens: List<Pair<String, String>>, val doJogo: Boolean, private val console: Map<String, String>) {
    /** Nome do botão no console original, para quando o jogo pede "aperte ✕". */
    fun original(b: String) = b.split('+').takeIf { b.length > 1 && it.all { x -> x in console } }?.joinToString("+") { console.getValue(it) } ?: console[b]
    /** Só no PlayStation: as letras dos outros consoles confundem com as do controle. */
    val simbolos = console["B"] == "✕"
    /** Letras acesas no desenho. */
    val acesos = itens.flatMap { (b, _) -> if (b == "+") listOf(b) else b.split('+') }.toSet()

    companion object {
        private val MEGA = mapOf("Y" to "A", "B" to "B", "A" to "C", "L" to "X", "X" to "Y", "R" to "Z")
        private val PS1 = mapOf("B" to "✕", "A" to "○", "Y" to "□", "X" to "△", "L" to "L1", "R" to "R1", "ZL" to "L2", "ZR" to "R2")
        private val NEOGEO = mapOf("B" to "A", "A" to "B", "Y" to "C", "X" to "D")

        fun de(c: Context, base: String, p: Plataforma): Guia {
            val console = when {
                p == Plataforma.MEGA -> MEGA
                p == Plataforma.PS1 -> PS1
                p == Plataforma.ARCADE && base.startsWith("kof") -> NEOGEO
                else -> emptyMap()
            }
            val linha = runCatching {
                c.assets.open("botoes.txt").bufferedReader().useLines { l -> l.firstOrNull { it.startsWith("$base|") } }
            }.getOrNull()
            // "+=texto" é o botão +; nos outros o nome vai até o primeiro "="
            val doJogo = linha?.split('|')?.drop(1)?.mapNotNull { x -> x.indexOf('=', 1).takeIf { it > 0 }?.let { x.take(it) to x.drop(it + 1) } }.orEmpty()
            if (doJogo.isNotEmpty()) return Guia(doJogo, true, console)
            val geral = if (console.isNotEmpty()) console.map { (b, o) -> b to "Botão $o do ${p.nome}" }
                else listOf("A" to "Botão A", "B" to "Botão B") + (if (p == Plataforma.SNES) listOf("X" to "Botão X", "Y" to "Botão Y") else emptyList()) +
                    (if (p == Plataforma.SNES || p == Plataforma.GBA) listOf("L" to "Botão L", "R" to "Botão R") else emptyList())
            return Guia(geral, false, emptyMap())
        }
    }
}

/** Em controle Xbox ou parecido, as letras ficam trocadas na mesma posição. */
private fun letra(b: String, nintendo: Boolean): String = if (nintendo) b else when (b) {
    "+" -> "Menu"; "-" -> "View"
    else -> b.split('+').joinToString("+") {
        when (it) { "A" -> "B"; "B" -> "A"; "X" -> "Y"; "Y" -> "X"; "L" -> "LB"; "R" -> "RB"; "ZL" -> "LT"; "ZR" -> "RT"; "-" -> "View"; else -> it }
    }
}

/** Cores do controle Xbox (A verde, B vermelho, X azul, Y amarelo); no padrão Nintendo tudo verde, como no controle do Thiago. */
private fun corXbox(letraXbox: String): Color? = when (letraXbox) {
    "A" -> Color(0xFF5DC21E); "B" -> Color(0xFFE5383B); "X" -> Color(0xFF2F8BFF); "Y" -> Color(0xFFF5C518); else -> null
}

@Composable
fun PainelGuia(guia: Guia, nintendo: Boolean, rodape: String, modifier: Modifier = Modifier) = Column(
    modifier.width(500.dp).background(Fundo.copy(alpha = .93f), RoundedCornerShape(18.dp)).border(1.dp, Claro.copy(alpha = .10f), RoundedCornerShape(18.dp))
        .padding(horizontal = 20.dp, vertical = 14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(if (guia.doJogo) "O que cada botão faz" else "Botões deste console", color = Claro, fontSize = 18.sp, fontWeight = FontWeight.Black)
    Spacer(Modifier.height(6.dp))
    DesenhoControle(guia.acesos, nintendo)
    Spacer(Modifier.height(8.dp))
    val todos = guia.itens + listOfNotNull(if (guia.itens.none { it.first == "+" }) "+" to "Start (pausa do jogo)" else null)
    val metade = (todos.size + 1) / 2
    Row(Modifier.fillMaxWidth()) {
        listOf(todos.take(metade), todos.drop(metade)).forEachIndexed { i, coluna ->
            if (i > 0) Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                coluna.forEach { (b, faz) ->
                    Row(Modifier.fillMaxWidth().height(37.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (b == "D") "✚" else letra(b, nintendo), color = Fundo, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
                            modifier = Modifier.background((if (nintendo) null else corXbox(letra(b, false))) ?: Verde, RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(faz, color = Claro, fontSize = 13.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (guia.simbolos) guia.original(b)?.let { Spacer(Modifier.width(4.dp)); Text(it, color = Apagado, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    Text(rodape, color = Apagado, fontSize = 12.sp, maxLines = 1)
}

/** O controle do Thiago (preto, símbolo verde no meio) ou, com controle Xbox, um Xbox com os botões coloridos; os usados no jogo ficam acesos. */
@Composable
private fun DesenhoControle(acesos: Set<String>, nintendo: Boolean) {
    val medidor = rememberTextMeasurer()
    Canvas(Modifier.size(300.dp, 196.dp)) {
        val u = size.width / 300f
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        val corpo = Color(0xFF2B2A31); val borda = Color(0xFF55525F); val fundo = Color(0xFF17161B); val apagada = Color(0xFF8C8796)
        fun texto(t: String, c: Offset, cor: Color, tam: Float) {
            val m = medidor.measure(t, TextStyle(color = cor, fontSize = (tam * u).toSp(), fontWeight = FontWeight.Black))
            drawText(m, topLeft = c - Offset(m.size.width / 2f, m.size.height / 2f))
        }
        // gatilhos ZL/ZR e botões L/R, atrás do corpo
        fun ombro(n: String, x: Float, y: Float, w: Float, h: Float) {
            val on = n in acesos
            drawRoundRect(if (on) Verde else fundo, o(x, y), Size(w * u, h * u), CornerRadius(8f * u))
            drawRoundRect(borda, o(x, y), Size(w * u, h * u), CornerRadius(8f * u), style = Stroke(1.2f * u))
            texto(letra(n, nintendo), o(x + w / 2, y + 9f), if (on) Fundo else apagada, 11f)
        }
        ombro("ZL", 52f, 0f, 40f, 26f); ombro("ZR", 208f, 0f, 40f, 26f)
        ombro("L", 40f, 19f, 66f, 26f); ombro("R", 194f, 19f, 66f, 26f)
        val p = Path().apply {
            moveTo(70f * u, 38f * u); cubicTo(110f * u, 32f * u, 190f * u, 32f * u, 230f * u, 38f * u)
            cubicTo(262f * u, 42f * u, 268f * u, 70f * u, 276f * u, 110f * u)
            cubicTo(284f * u, 150f * u, 284f * u, 192f * u, 260f * u, 194f * u)
            cubicTo(240f * u, 195f * u, 232f * u, 160f * u, 212f * u, 154f * u)
            lineTo(88f * u, 154f * u)
            cubicTo(68f * u, 160f * u, 60f * u, 195f * u, 40f * u, 194f * u)
            cubicTo(16f * u, 192f * u, 16f * u, 150f * u, 24f * u, 110f * u)
            cubicTo(32f * u, 70f * u, 38f * u, 42f * u, 70f * u, 38f * u); close()
        }
        drawPath(p, corpo); drawPath(p, borda, style = Stroke(1.5f * u))
        // analógicos
        listOf(o(72f, 75f), o(186f, 122f)).forEach {
            drawCircle(fundo, 21f * u, it); drawCircle(borda, 21f * u, it, style = Stroke(1.2f * u)); drawCircle(Color(0xFF3A3842), 14f * u, it)
        }
        // direcional (o analógico esquerdo faz a mesma coisa)
        val setas = if ("D" in acesos) Verde else Color(0xFF4A4753)
        drawRoundRect(setas, o(95f, 114f), Size(40f * u, 14f * u), CornerRadius(3f * u)); drawRoundRect(setas, o(108f, 101f), Size(14f * u, 40f * u), CornerRadius(3f * u))
        // X em cima, A à direita, B embaixo, Y à esquerda
        fun botao(n: String, x: Float, y: Float, r: Float, t: Float) {
            val on = n in acesos
            val cor = if (nintendo) null else corXbox(letra(n, false))
            drawCircle(if (on) cor ?: Verde else fundo, r * u, o(x, y)); drawCircle(if (on) Claro else cor ?: borda, r * u, o(x, y), style = Stroke(1.2f * u))
            texto(if (!nintendo && n in setOf("-", "+")) "" else letra(n, nintendo), o(x, y), if (on) Fundo else cor ?: apagada, t)
        }
        botao("X", 229f, 55f, 11.5f, 13f); botao("A", 251f, 76f, 11.5f, 13f); botao("B", 229f, 97f, 11.5f, 13f); botao("Y", 207f, 76f, 11.5f, 13f)
        botao("-", 117f, 57f, 7.5f, 13f); botao("+", 183f, 57f, 7.5f, 12f)
        if (!nintendo) {
            // Xbox: botão do meio com o X, View (dois quadrados) e Menu (três risquinhos)
            drawCircle(Color(0xFF1C1B20), 13f * u, o(150f, 62f)); drawCircle(Color(0xFFDADADA), 13f * u, o(150f, 62f), style = Stroke(1.6f * u))
            texto("X", o(150f, 61.5f), Color(0xFFDADADA), 13f)
            drawRoundRect(apagada, o(112f, 54f), Size(7f * u, 5f * u), CornerRadius(1f * u), style = Stroke(u))
            drawRoundRect(apagada, o(115f, 57f), Size(7f * u, 5f * u), CornerRadius(1f * u), style = Stroke(u))
            repeat(3) { drawLine(apagada, o(179.5f, 54.5f + it * 2.6f), o(186.5f, 54.5f + it * 2.6f), 1f * u) }
            return@Canvas
        }
        // símbolo verde, foto, modo e Home
        val g = Color(0xFF55D12E)
        drawPath(Path().apply {
            moveTo(133f * u, 48f * u); lineTo(145f * u, 50f * u); lineTo(150f * u, 54f * u); lineTo(155f * u, 50f * u); lineTo(167f * u, 48f * u)
            lineTo(155f * u, 60f * u); lineTo(150f * u, 78f * u); lineTo(145f * u, 60f * u); close()
        }, g, style = Stroke(1.4f * u))
        drawCircle(g, 2.4f * u, o(150f, 56f), style = Stroke(1f * u))
        listOf(121f, 167f).forEach { drawRoundRect(fundo, o(it, 76f), Size(12f * u, 11f * u), CornerRadius(3f * u)); drawRoundRect(borda, o(it, 76f), Size(12f * u, 11f * u), CornerRadius(3f * u), style = Stroke(u)) }
        drawCircle(fundo, 7f * u, o(150f, 95f)); drawCircle(Amarelo, 7f * u, o(150f, 95f), style = Stroke(1.3f * u)); texto("⌂", o(150f, 94.5f), Amarelo, 10f)
        repeat(4) { drawCircle(if (it == 0) g else Color(0xFF45424E), 1.7f * u, o(142f + it * 5.4f, 144f)) }
    }
}
