package com.retrotv.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Fundo = Color(0xFF100E17)
val Painel = Color(0xFF221E2E)
val Claro = Color(0xFFF6F1E7)
val Apagado = Color(0xFFB3ABBF)
val Vermelho = Color(0xFFE8503A)
val Amarelo = Color(0xFFF2B632)
val Azul = Color(0xFF3E8FE0)
val Verde = Color(0xFF3FB56B)

@Composable
fun Marca() = Row(verticalAlignment = Alignment.CenterVertically) {
    Canvas(Modifier.size(26.dp)) {
        val r = size.width / 6.4f
        listOf(Offset(1f, 0f) to Vermelho, Offset(0f, 1f) to Amarelo, Offset(0f, -1f) to Azul, Offset(-1f, 0f) to Verde)
            .forEach { (d, c) -> drawCircle(c, r * .98f, center + d * (r * 1.75f)) }
    }
    Spacer(Modifier.width(10.dp))
    Text("Retro TV", color = Claro, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1)
}

@Composable
fun Selo(p: Plataforma, grande: Boolean = false) = Text(
    p.nome, color = Color.White, fontSize = if (grande) 13.sp else 11.sp, fontWeight = FontWeight.Bold, maxLines = 1,
    modifier = Modifier.background(Color(p.cor), RoundedCornerShape(5.dp))
        .padding(horizontal = if (grande) 9.dp else 6.dp, vertical = if (grande) 3.dp else 1.dp),
)

@Composable
fun Botao(texto: String, modifier: Modifier = Modifier, detalhe: String? = null, ligado: Boolean = true, aoClicar: () -> Unit) {
    val toque = remember { MutableInteractionSource() }
    val foco by toque.collectIsFocusedAsState()
    val escala by animateFloatAsState(if (foco) 1.03f else 1f, label = "botao")
    Row(
        modifier.graphicsLayer { scaleX = escala; scaleY = escala; alpha = if (ligado) 1f else .45f }
            .clip(RoundedCornerShape(10.dp)).background(if (foco) Claro else Painel)
            .clickable(toque, null, enabled = ligado, onClick = aoClicar)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, color = if (foco) Fundo else Claro, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (detalhe != null) {
            Spacer(Modifier.width(18.dp)); Spacer(Modifier.weight(1f))
            Text(detalhe, color = if (foco) Fundo.copy(alpha = .7f) else Apagado, fontSize = 13.sp, maxLines = 1)
        }
    }
}

fun Modifier.contorno(foco: Boolean) = border(3.dp, if (foco) Claro else Color.Transparent, RoundedCornerShape(11.dp))

/** Um controle ligado: número do jogador (1 a 4), nome curto e a chave do aparelho. */
data class Jogador(val numero: Int, val nome: String, val chave: String, val bateria: Int? = null, val carregando: Boolean = false, val celular: Boolean = false)

/** Cor da bateria: verde cheia, amarela pela metade, vermelha acabando. */
fun corBateria(p: Int) = when { p <= 20 -> Color(0xFFE0453A); p <= 50 -> Amarelo; else -> Verde }

/** Pilha desenhada com a carga por dentro e um raio quando está carregando; some quando o controle não informa a bateria. */
@Composable
fun Bateria(j: Jogador, fonte: Int = 11) {
    val p = j.bateria ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size((fonte * 2).dp, fonte.dp)) {
            val w = size.width; val h = size.height; val cor = corBateria(p)
            val corpo = w * .88f; val traco = h * .14f
            drawRoundRect(Claro.copy(alpha = .75f), Offset(traco / 2, traco / 2), Size(corpo - traco, h - traco),
                androidx.compose.ui.geometry.CornerRadius(h * .2f), style = androidx.compose.ui.graphics.drawscope.Stroke(traco))
            drawRect(Claro.copy(alpha = .75f), Offset(corpo, h * .3f), Size(w - corpo, h * .4f))
            val dentro = corpo - traco * 3
            drawRect(cor, Offset(traco * 1.5f, traco * 1.5f), Size(dentro * (p.coerceIn(4, 100) / 100f), h - traco * 3))
            if (j.carregando) drawPath(Path().apply {
                moveTo(corpo * .56f, h * .05f); lineTo(corpo * .34f, h * .56f); lineTo(corpo * .5f, h * .56f)
                lineTo(corpo * .42f, h * .95f); lineTo(corpo * .68f, h * .42f); lineTo(corpo * .52f, h * .42f); close()
            }, Color.White)
        }
        Spacer(Modifier.width(3.dp))
        Text("$p%", color = corBateria(p), fontSize = fonte.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

/** Cor de cada jogador, igual às luzinhas dos videogames: 1 verde, 2 azul, 3 laranja, 4 rosa. */
fun corJogador(n: Int) = when (n) { 2 -> Color(0xFF4FA3F7); 3 -> Color(0xFFF28C38); 4 -> Color(0xFFE866B0); else -> Verde }

/** Desenho do controle com o número do jogador numa bolinha no canto. */
@Composable
fun IconeJogador(n: Int, largura: Int = 46, celular: Boolean = false) = Box(Modifier.size((largura + 8).dp, (largura * 32 / 46 + 6).dp)) {
    Box(Modifier.align(Alignment.TopStart)) { if (celular) IconeCelular(corJogador(n), largura) else IconeControle(true, corJogador(n), largura) }
    Box(
        Modifier.align(Alignment.BottomEnd).size(19.dp).background(Color(0xFF15121C), RoundedCornerShape(50)).padding(2.dp)
            .background(corJogador(n), RoundedCornerShape(50)),
        contentAlignment = Alignment.Center,
    ) { Text("$n", color = Color(0xFF15121C), fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1) }
}

/** Aviso que aparece por alguns segundos quando um controle conecta. */
@Composable
fun ChegouControle(j: Jogador) = Row(
    Modifier.padding(top = 10.dp).background(Color(0xF21E1A28), RoundedCornerShape(14.dp)).border(2.dp, corJogador(j.numero), RoundedCornerShape(14.dp))
        .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    IconeJogador(j.numero, celular = j.celular)
    Spacer(Modifier.width(12.dp))
    Column {
        Text("Jogador ${j.numero} conectado", color = corJogador(j.numero), fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(j.nome, color = Claro.copy(alpha = .8f), fontSize = 12.sp, maxLines = 1, softWrap = false)
            if (j.bateria != null) { Spacer(Modifier.width(8.dp)); Bateria(j) }
        }
    }
}

/** Celular deitado com setas e botões na tela: jogador que entrou pelo Wi-Fi. */
@Composable
fun IconeCelular(cor: Color, largura: Int = 46) = Canvas(Modifier.size(largura.dp, (largura * 32 / 46).dp)) {
    val w = size.width; val h = size.height
    fun o(x: Float, y: Float) = Offset(w * x, h * y)
    val furo = Color(0xFF15121C)
    drawRoundRect(cor, o(.02f, .14f), Size(w * .96f, h * .72f), androidx.compose.ui.geometry.CornerRadius(h * .16f))
    drawRoundRect(furo, o(.11f, .24f), Size(w * .78f, h * .52f), androidx.compose.ui.geometry.CornerRadius(h * .06f))
    // setas à esquerda
    drawRect(cor, o(.19f, .445f), Size(w * .17f, h * .11f))
    drawRect(cor, o(.2225f, .32f), Size(w * .105f, h * .36f))
    // botões à direita
    listOf(.70f to .34f, .77f to .50f, .70f to .66f, .63f to .50f).forEach { (x, y) -> drawCircle(cor, h * .065f, o(x, y)) }
}

/** Desenho de um controle: colorido quando há controle; cinza com um risco vermelho por cima quando não há. */
@Composable
fun IconeControle(ligado: Boolean, corLigado: Color = Verde, largura: Int = 46) = Canvas(Modifier.size(largura.dp, (largura * 32 / 46).dp)) {
    // desenho no formato do controle do Thiago (estilo Pro: analógicos desencontrados e alças largas)
    val cor = if (ligado) corLigado else Apagado
    val w = size.width; val h = size.height
    fun o(x: Float, y: Float) = Offset(w * x, h * y)
    drawPath(Path().apply {
        moveTo(w * .22f, h * .06f); lineTo(w * .78f, h * .06f)
        cubicTo(w * .92f, h * .06f, w * .98f, h * .20f, w * .99f, h * .45f)
        cubicTo(w * 1f, h * .75f, w * .97f, h * .97f, w * .86f, h * .98f)
        cubicTo(w * .78f, h * .99f, w * .74f, h * .86f, w * .68f, h * .74f)
        cubicTo(w * .62f, h * .64f, w * .38f, h * .64f, w * .32f, h * .74f)
        cubicTo(w * .26f, h * .86f, w * .22f, h * .99f, w * .14f, h * .98f)
        cubicTo(w * .03f, h * .97f, 0f, h * .75f, w * .01f, h * .45f)
        cubicTo(w * .02f, h * .20f, w * .08f, h * .06f, w * .22f, h * .06f)
        close()
    }, cor)
    val furo = Color(0xFF15121C)
    // analógicos: esquerdo em cima, direito embaixo
    listOf(o(.25f, .33f), o(.63f, .58f)).forEach { drawCircle(furo, h * .15f, it); drawCircle(cor, h * .085f, it) }
    // setas, embaixo à esquerda
    drawRect(furo, o(.315f, .54f), Size(w * .12f, h * .075f))
    drawRect(furo, o(.355f, .44f), Size(w * .04f, h * .28f))
    // X, A, B, Y, em cima à direita
    listOf(.76f to .20f, .83f to .33f, .76f to .46f, .69f to .33f).forEach { (x, y) -> drawCircle(furo, h * .055f, o(x, y)) }
    // botão Home no meio
    drawCircle(furo, h * .045f, o(.50f, .36f))
    if (!ligado) {
        drawLine(furo, o(.08f, .02f), o(.92f, .98f), h * .24f, StrokeCap.Round)
        drawLine(Color(0xFFE0453A), o(.08f, .02f), o(.92f, .98f), h * .13f, StrokeCap.Round)
    }
}

/** Canto de cima, à direita, da tela de jogos. */
@Composable
fun AvisoControle(lista: List<Jogador>) = Row(verticalAlignment = Alignment.CenterVertically) {
    when (lista.size) {
        0 -> {
            IconeControle(false)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Nenhum controle", color = Amarelo, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                Text("Conecte um controle na TV", color = Apagado, fontSize = 11.sp, maxLines = 1, softWrap = false)
            }
        }
        // um controle: mesmo tamanho de antes, com o número do jogador
        1 -> {
            val j = lista[0]
            IconeJogador(j.numero, celular = j.celular)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(j.nome, color = corJogador(j.numero), fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Jogador ${j.numero} · conectado", color = Apagado, fontSize = 11.sp, maxLines = 1, softWrap = false)
                    if (j.bateria != null) { Spacer(Modifier.width(8.dp)); Bateria(j) }
                }
            }
        }
        // dois ou mais: um desenho para cada controle, o espaço cresce a cada um que liga
        else -> lista.forEachIndexed { i, j ->
            if (i > 0) Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconeJogador(j.numero, 38, celular = j.celular)
                Text("Jogador ${j.numero}", color = corJogador(j.numero), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                Bateria(j, 10)
            }
        }
    }
}



/** Pendrive desenhado (corpo + ponta USB), na cor do aviso. */
@androidx.compose.runtime.Composable
fun IconePendrive(cor: Color) = androidx.compose.foundation.Canvas(Modifier.size(width = 22.dp, height = 36.dp)) {
    val w = size.width; val h = size.height
    drawRoundRect(cor.copy(alpha = .55f), androidx.compose.ui.geometry.Offset(w * .25f, 0f), androidx.compose.ui.geometry.Size(w * .5f, h * .3f), androidx.compose.ui.geometry.CornerRadius(2f))
    drawRect(Color(0xFF100E17), androidx.compose.ui.geometry.Offset(w * .36f, h * .08f), androidx.compose.ui.geometry.Size(w * .1f, h * .08f))
    drawRect(Color(0xFF100E17), androidx.compose.ui.geometry.Offset(w * .54f, h * .08f), androidx.compose.ui.geometry.Size(w * .1f, h * .08f))
    drawRoundRect(cor, androidx.compose.ui.geometry.Offset(0f, h * .28f), androidx.compose.ui.geometry.Size(w, h * .72f), androidx.compose.ui.geometry.CornerRadius(6f))
}
