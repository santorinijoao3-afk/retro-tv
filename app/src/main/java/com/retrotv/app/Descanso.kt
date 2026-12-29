package com.retrotv.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Descanso de tela: uma sala à noite, alguém no sofá de costas jogando num televisor de tubo.
 * Tudo desenhado (sem imagens), em ~30 quadros por segundo para não pesar na TV.
 */
@Composable
fun DescansoTela(horaTeste: Int = -1, festaDeHoje: () -> Festa = { Festa.NENHUMA }) {
    // dia das 06:01 às 17:59; noite das 18:00 às 06:00 (confere a cada minuto)
    var dia by remember { mutableStateOf(ehDia(horaTeste)) }
    var festa by remember { mutableStateOf(Festa.NENHUMA) }
    LaunchedEffect(horaTeste) { while (true) { dia = ehDia(horaTeste); festa = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { festaDeHoje() }; delay(60_000) } }
    var t by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        val inicio = System.nanoTime()
        while (true) { delay(33); t = (System.nanoTime() - inicio) / 1e9f }
    }
    val medidor = rememberTextMeasurer()
    val nome = TextStyle(color = Color.White, fontSize = 6.sp, fontWeight = FontWeight.Bold)
    val faixa = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
    val placar = TextStyle(color = Color.White, fontSize = 7.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    Box(Modifier.fillMaxSize().background(Color(0xFF0C0A14))) {
        Canvas(Modifier.fillMaxSize()) {
            val s = min(size.width / W, size.height / H)
            withTransform({
                translate((size.width - W * s) / 2f, (size.height - H * s) / 2f)
                scale(s, s, Offset.Zero)
            }) {
                val pulo = sala(t, dia) { c, txt -> val m = medidor.measure(txt, nome); drawText(m, topLeft = Offset(c.x - m.size.width / 2f, c.y - m.size.height / 2f)) }
                enfeites(festa, t, dia) { c, txt -> val m = medidor.measure(txt, faixa); drawText(m, topLeft = Offset(c.x - m.size.width / 2f, c.y - m.size.height / 2f)) }
                tela(t) { x, y, txt -> drawText(medidor, txt, Offset(x, y), placar) }
                sofaEPessoa(t, pulo, dia, festa)
                crianca(t)
                cachorros(t)
            }
        }
        // texto que anda devagar pela tela (não marca a imagem da TV)
        val dx = (sin(t / 23f) * 30f).dp
        val dy = (cos(t / 31f) * 12f).dp
        Column(Modifier.align(Alignment.TopEnd).padding(end = 26.dp - dx + 30.dp, top = 14.dp + dy + 12.dp), horizontalAlignment = Alignment.End) {
            Marca()
            Spacer(Modifier.height(6.dp))
            val hora = remember(t.toInt() / 10) { SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date()) }
            Text(hora, color = Claro.copy(alpha = .85f), fontSize = 40.sp, fontWeight = FontWeight.Black)
        }
        Text("Aperte qualquer botão para voltar aos jogos", color = Claro.copy(alpha = .35f + .25f * ((sin(t * 1.4f) + 1f) / 2f)),
            fontSize = 13.sp, modifier = if (festa.faixa == null) Modifier.align(Alignment.TopCenter).padding(top = 18.dp) else Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp))
    }
}

private const val W = 1600f
private const val H = 900f

// televisor e tela do jogo (em coordenadas da cena)
private const val TX = 1040f; private const val TY = 330f; private const val TW = 380f; private const val TH = 280f
private const val SX = 1068f; private const val SY = 356f; private const val SW = 270f; private const val SH = 226f

/** Altura do pulo do bonequinho (0 a 1), usada também para a pessoa "pular junto". */
private fun puloAgora(t: Float): Float {
    var h = 0f
    for (k in 0 until 3) {
        val bx = blocoX(t, k)
        val d = bx - (SX + 62f)
        if (d > -26f && d < 44f) h = max(h, sin(PI.toFloat() * (44f - d) / 70f))
    }
    return h
}

private fun blocoX(t: Float, k: Int) = SX + SW - ((t * 70f + k * 131f) % (SW + 60f)) + 20f

/** Parede, janela, estante, móvel da TV e o brilho da tela. Devolve o pulo atual. */
/** horaTeste = minutos do dia (só para teste); -1 = hora de verdade. */
private fun ehDia(horaTeste: Int): Boolean {
    val m = if (horaTeste >= 0) horaTeste else java.util.Calendar.getInstance().let { it.get(java.util.Calendar.HOUR_OF_DAY) * 60 + it.get(java.util.Calendar.MINUTE) }
    return m > 6 * 60 && m < 18 * 60
}

private fun DrawScope.sala(t: Float, dia: Boolean, escrever: DrawScope.(Offset, String) -> Unit): Float {
    // parede e chão (de dia a sala fica mais clara)
    drawRect(Brush.verticalGradient(if (dia) listOf(Color(0xFF2C2A4A), Color(0xFF3A3560)) else listOf(Color(0xFF17142A), Color(0xFF261F40)), 0f, 650f), Offset.Zero, Size(W, 650f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF1A1322), Color(0xFF0F0B15)), 650f, H), Offset(0f, 650f), Size(W, H - 650f))
    drawRect(Color(0xFF2E2540), Offset(0f, 642f), Size(W, 10f)) // rodapé
    // tapete
    drawOval(Color(0xFF3A2440), Offset(260f, 700f), Size(1180f, 190f))
    drawOval(Color(0xFF4A2E50), Offset(320f, 722f), Size(1060f, 146f), style = Stroke(6f))

    if (dia) {
        // janela de dia: céu azul, sol brilhando e nuvens passando
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF4FA8F0), Color(0xFFBFE6FF)), 130f, 430f), Offset(130f, 130f), Size(270f, 300f), CornerRadius(8f))
        clipRect(130f, 130f, 400f, 430f) {
            val sol = Offset(318f, 200f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3B0).copy(alpha = .9f), Color.Transparent), sol, 95f), 95f, sol)
            rotate(t * 8f, sol) {
                for (i in 0 until 12) rotate(i * 30f, sol) { drawLine(Color(0xFFFFE27A).copy(alpha = .7f), sol + Offset(0f, -46f), sol + Offset(0f, -62f), 5f, StrokeCap.Round) }
            }
            drawCircle(Color(0xFFFFD84A), 34f, sol)
            drawCircle(Color(0xFFFFEB8A), 24f, sol)
            for (k in 0 until 3) {
                val cx = 130f + ((t * (9f + k * 4f) + k * 120f) % 420f) - 70f
                val cy = 250f + k * 55f
                val c = Color.White.copy(alpha = .92f)
                drawCircle(c, 20f, Offset(cx, cy)); drawCircle(c, 26f, Offset(cx + 24f, cy - 8f)); drawCircle(c, 19f, Offset(cx + 50f, cy))
                drawRoundRect(c, Offset(cx - 4f, cy), Size(60f, 18f), CornerRadius(9f))
            }
            // passarinho
            val px = 130f + ((t * 30f) % 330f) - 30f; val py = 175f + sin(t * 2f) * 8f; val asa = sin(t * 12f) * 5f
            drawLine(Color(0xFF2A3550), Offset(px - 8f, py - asa), Offset(px, py), 2.5f); drawLine(Color(0xFF2A3550), Offset(px, py), Offset(px + 8f, py - asa), 2.5f)
        }
    } else {
        // janela de noite: lua e estrelas
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF0B1638), Color(0xFF24306A)), 130f, 430f), Offset(130f, 130f), Size(270f, 300f), CornerRadius(8f))
        drawCircle(Color(0xFFF4EBC8), 34f, Offset(320f, 205f))
        drawCircle(Color(0xFF1A2550), 30f, Offset(304f, 196f)) // lua crescente
        for (i in 0 until 9) {
            val x = 150f + (i * 97f) % 240f; val y = 150f + (i * 61f) % 250f
            val brilho = .35f + .65f * ((sin(t * 2f + i * 1.7f) + 1f) / 2f)
            drawCircle(Color.White.copy(alpha = brilho), 2.4f, Offset(x, y))
        }
    }
    drawLine(Color(0xFF3B3157), Offset(265f, 130f), Offset(265f, 430f), 8f)
    drawLine(Color(0xFF3B3157), Offset(130f, 280f), Offset(400f, 280f), 8f)
    drawRoundRect(Color(0xFF3B3157), Offset(130f, 130f), Size(270f, 300f), CornerRadius(8f), style = Stroke(12f))
    // cortinas
    drawRoundRect(Color(0xFF5A2B45), Offset(96f, 110f), Size(52f, 360f), CornerRadius(20f))
    drawRoundRect(Color(0xFF5A2B45), Offset(384f, 110f), Size(52f, 360f), CornerRadius(20f))
    drawRect(Color(0xFF3B3157), Offset(80f, 100f), Size(372f, 12f))
    if (dia) drawPath(Path().apply { moveTo(130f, 430f); lineTo(400f, 430f); lineTo(760f, 880f); lineTo(330f, 880f); close() },
        Brush.verticalGradient(listOf(Color(0xFFFFF1C2).copy(alpha = .10f), Color(0xFFFFF1C2).copy(alpha = .02f)), 430f, 880f))

    // um quadrinho para cada plataforma do app
    quadrosPlataformas(escrever)

    // estante com caixinhas de jogos
    drawRect(Color(0xFF4A3528), Offset(1060f, 240f), Size(340f, 12f))
    val cores = listOf(0xFFE0453A, 0xFF3F7FD8, 0xFFF2B632, 0xFF3FB56B, 0xFF9C5BD6, 0xFFE07A3A, 0xFF3FB5B0)
    var x = 1075f
    for ((i, c) in cores.withIndex()) {
        val alto = 60f + (i * 13f) % 22f
        drawRoundRect(Color(c).copy(alpha = .9f), Offset(x, 240f - alto), Size(30f, alto), CornerRadius(3f))
        x += 36f
    }

    // planta
    drawRoundRect(Color(0xFF6B4A3A), Offset(900f, 600f), Size(60f, 60f), CornerRadius(8f))
    val balanço = sin(t * .8f) * 3f
    for (i in 0 until 6) {
        val ang = -70f + i * 28f + balanço
        rotate(ang, Offset(930f, 605f)) { drawOval(Color(0xFF2F7A4D), Offset(918f, 505f), Size(24f, 100f)) }
    }

    // móvel da TV e o videogame
    drawRoundRect(Color(0xFF4A3528), Offset(990f, 610f), Size(460f, 70f), CornerRadius(8f))
    drawRect(Color(0xFF3A281E), Offset(1010f, 690f - 12f), Size(16f, 26f))
    drawRect(Color(0xFF3A281E), Offset(1414f, 690f - 12f), Size(16f, 26f))
    drawRoundRect(Color(0xFF2A2433), Offset(1150f, 584f), Size(140f, 30f), CornerRadius(6f))
    drawRoundRect(Color(0xFF8C8597), Offset(1160f, 590f), Size(60f, 10f), CornerRadius(3f))
    drawCircle(Color(0xFFE0453A).copy(alpha = .6f + .4f * ((sin(t * 3f) + 1f) / 2f)), 4f, Offset(1272f, 599f))

    // brilho da tela na sala (pisca de leve como TV de tubo)
    val pulo = puloAgora(t)
    val pisca = (if (dia) .07f else .16f) + .03f * sin(t * 9f) + .05f * pulo
    drawCircle(Brush.radialGradient(listOf(Color(0xFF6E8BFF).copy(alpha = pisca), Color.Transparent), Offset(SX + SW / 2, SY + SH / 2), 760f),
        760f, Offset(SX + SW / 2, SY + SH / 2))

    // o televisor de tubo
    drawRoundRect(Color(0xFF3A3440), Offset(TX, TY), Size(TW, TH), CornerRadius(26f))
    drawRoundRect(Color(0xFF2A2530), Offset(TX + 8f, TY + 8f), Size(TW - 16f, TH - 16f), CornerRadius(22f), style = Stroke(4f))
    drawCircle(Color(0xFF5C5566), 11f, Offset(TX + TW - 40f, TY + 70f))
    drawCircle(Color(0xFF5C5566), 11f, Offset(TX + TW - 40f, TY + 110f))
    for (i in 0 until 5) drawLine(Color(0xFF2A2530), Offset(TX + TW - 56f, TY + 160f + i * 14f), Offset(TX + TW - 24f, TY + 160f + i * 14f), 4f)
    drawLine(Color(0xFF5C5566), Offset(TX + 140f, TY), Offset(TX + 90f, TY - 70f), 4f) // antena
    drawLine(Color(0xFF5C5566), Offset(TX + 180f, TY), Offset(TX + 240f, TY - 80f), 4f)
    return pulo
}

/** O jogo dentro do televisor: um bonequinho de capa pulando blocos e pegando moedas. */
private fun DrawScope.tela(t: Float, escrever: DrawScope.(Float, Float, String) -> Unit) {
    clipRect(SX, SY, SX + SW, SY + SH) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF241A5C), Color(0xFF5B3FA8)), SY, SY + SH), Offset(SX, SY), Size(SW, SH))
        for (i in 0 until 7) drawRect(Color.White.copy(alpha = .7f), Offset(SX + (i * 43f + 10f) % SW, SY + 18f + (i * 29f) % 70f), Size(3f, 3f))
        // morros ao fundo (andam mais devagar)
        val m = (t * 18f) % 160f
        for (k in -1 until 3) drawCircle(Color(0xFF2E2370), 70f, Offset(SX + k * 160f - m + 60f, SY + 190f))
        // chão em quadradinhos
        val chao = SY + 182f
        val o = (t * 70f) % 20f
        var x = SX - o
        var par = false
        while (x < SX + SW) {
            drawRect(if (par) Color(0xFF8A4F2A) else Color(0xFF9E5C32), Offset(x, chao), Size(20f, SH))
            drawRect(Color(0xFF3FB56B), Offset(x, chao), Size(20f, 6f))
            x += 20f; par = !par
        }
        // moedas girando
        for (k in 0 until 4) {
            val cx = SX + SW - ((t * 70f + k * 83f + 40f) % (SW + 30f)) + 15f
            val larg = 9f * abs(cos(t * 5f + k))
            drawOval(Color(0xFFF2B632), Offset(cx - larg / 2, SY + 118f), Size(max(larg, 2f), 14f))
        }
        // blocos
        for (k in 0 until 3) {
            val bx = blocoX(t, k)
            drawRect(Color(0xFFD8742E), Offset(bx, chao - 22f), Size(22f, 22f))
            drawRect(Color(0xFF7A3A14), Offset(bx, chao - 22f), Size(22f, 22f), style = Stroke(2f))
        }
        // bonequinho
        val p = 4f
        val hx = SX + 52f
        val hy = chao - 32f - puloAgora(t) * 46f
        val passo = ((t * 10f).toInt() % 2 == 0)
        val capa = Color(0xFFE0453A); val pele = Color(0xFFF2C6A0); val roupa = Color(0xFF3F7FD8); val cabelo = Color(0xFF5A3A1E)
        fun px(cx: Int, cy: Int, w: Int, h: Int, c: Color) = drawRect(c, Offset(hx + cx * p, hy + cy * p), Size(w * p, h * p))
        px(-1, 2, 2, 4, capa)
        px(1, 0, 4, 1, cabelo); px(1, 1, 4, 2, pele); px(4, 1, 1, 1, Color(0xFF1A1A1A))
        px(1, 3, 4, 3, roupa)
        if (passo) { px(1, 6, 2, 2, Color(0xFF2A2433)); px(3, 6, 2, 1, Color(0xFF2A2433)) }
        else { px(1, 6, 2, 1, Color(0xFF2A2433)); px(3, 6, 2, 2, Color(0xFF2A2433)) }
        // placar
        escrever(SX + 10f, SY + 6f, "PONTOS %06d".format((t * 37f).toInt() * 10))
        escrever(SX + SW - 62f, SY + 6f, "x" + "%02d".format(((t * 70f) / 83f).toInt() % 100))
        // linhas da TV de tubo e borda escura
        var ly = SY
        while (ly < SY + SH) { drawRect(Color.Black.copy(alpha = .13f), Offset(SX, ly), Size(SW, 1.5f)); ly += 4f }
    }
    drawRoundRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .45f)), Offset(SX + SW / 2, SY + SH / 2), SW * .75f),
        Offset(SX, SY), Size(SW, SH), CornerRadius(18f))
    drawRoundRect(Color(0xFF1C1822), Offset(SX - 4f, SY - 4f), Size(SW + 8f, SH + 8f), CornerRadius(20f), style = Stroke(8f))
}

/** Sofá de costas: Thiago jogando (inclina quando o bonequinho pula) e a esposa do lado assistindo. */
/** Controle seguro à frente do peito: desenhado antes do corpo, que esconde a outra mão e parte dele. */
private fun DrawScope.controleNaFrente(t: Float, c: Offset, ombro: Offset, manga: Color, pele: Color, braco: Float) {
    drawRoundRect(Color(0xFF3B3549), c + Offset(-44f, -16f), Size(88f, 28f), CornerRadius(13f))
    drawRoundRect(Color(0xFF7A728C), c + Offset(-44f, -16f), Size(88f, 28f), CornerRadius(13f), style = Stroke(2f))
    drawCircle(Color(0xFF3FB56B).copy(alpha = .6f + .4f * ((sin(t * 4f) + 1f) / 2f)), 4f, c + Offset(8f, -7f))
    val mao = c + Offset(38f, 2f); val cotovelo = Offset(ombro.x + 44f, ombro.y + 48f)
    drawLine(pele, cotovelo, mao, braco * .62f, StrokeCap.Round) // antebraço indo para a frente
    drawLine(manga, ombro, cotovelo, braco, StrokeCap.Round)
    drawCircle(pele, 13f, mao)
    drawLine(pele, mao + Offset(-2f, -8f), mao + Offset(-15f, -11f), 8f, StrokeCap.Round) // polegar no botão
}

private fun DrawScope.sofaEPessoa(t: Float, pulo: Float, dia: Boolean, festa: Festa) {
    val claro = Color(0xFF6E8BFF).copy(alpha = .10f + .04f * pulo) // luz da TV batendo nas costas
    val pele = Color(0xFFD9A47E); val peleBraco = Color(0xFFC8926C)
    // esposa (à direita): cabelo comprido escuro, blusa marrom de alcinha, cabeça inclinada para ele
    // de dia ela joga (e inclina quando o bonequinho pula); de noite só assiste
    rotate(if (dia) -2f - pulo * 5f else -6f + sin(t * .4f) * 1.5f, Offset(770f, 700f)) {
        val blusa = Color(0xFF7A4A2E); val cabelo = Color(0xFF1C1411); val brilhoCab = Color(0xFF3A2A22)
        val cx = 770f
        if (dia) controleNaFrente(t, Offset(cx + 94f, 548f - pulo * 10f), Offset(cx + 58f, 544f), pele, pele, 22f)
        drawRoundRect(pele, Offset(cx - 70f, 520f), Size(140f, 56f), CornerRadius(26f)) // ombros
        drawPath(Path().apply { // costas: afina na cintura
            moveTo(cx - 60f, 540f); lineTo(cx + 60f, 540f); cubicTo(cx + 60f, 580f, cx + 50f, 610f, cx + 52f, 720f)
            lineTo(cx - 52f, 720f); cubicTo(cx - 50f, 610f, cx - 60f, 580f, cx - 60f, 540f); close()
        }, blusa)
        if (!dia) drawLine(pele, Offset(cx + 62f, 544f), Offset(cx + 70f, 640f), 20f, StrokeCap.Round)
        drawLine(pele, Offset(cx - 62f, 544f), Offset(cx - 70f, 640f), 20f, StrokeCap.Round)
        drawLine(blusa, Offset(cx - 50f, 552f), Offset(cx - 44f, 524f), 8f, StrokeCap.Round) // alcinhas
        drawLine(blusa, Offset(cx + 50f, 552f), Offset(cx + 44f, 524f), 8f, StrokeCap.Round)
        drawRoundRect(pele, Offset(cx - 17f, 480f), Size(34f, 50f), CornerRadius(14f)) // pescoço
        drawCircle(pele, 9f, Offset(cx - 52f, 446f)); drawCircle(pele, 9f, Offset(cx + 52f, 446f))
        // cabelo: cabeça + mecha que desce e abre nas costas
        val mecha = Path().apply {
            moveTo(cx - 50f, 440f); cubicTo(cx - 52f, 500f, cx - 44f, 550f, cx - 30f, 612f)
            quadraticTo(cx, 634f, cx + 30f, 612f); cubicTo(cx + 44f, 550f, cx + 52f, 500f, cx + 50f, 440f); close()
        }
        drawPath(mecha, cabelo)
        drawCircle(cabelo, 54f, Offset(cx, 430f))
        drawArc(brilhoCab, 210f, 70f, false, Offset(cx - 44f, 386f), Size(88f, 88f), style = Stroke(6f, cap = StrokeCap.Round))
        drawLine(brilhoCab, Offset(cx - 20f, 500f), Offset(cx - 14f, 605f), 4f, StrokeCap.Round)
        drawLine(brilhoCab, Offset(cx + 18f, 500f), Offset(cx + 13f, 600f), 4f, StrokeCap.Round)
        drawLine(Color(0xFFC9A36A), Offset(cx - 60f, 438f), Offset(cx - 48f, 440f), 3f) // óculos
        drawLine(Color(0xFFC9A36A), Offset(cx + 48f, 440f), Offset(cx + 60f, 438f), 3f)
        drawCircle(claro, 54f, Offset(cx, 430f))
        chapeu(festa, Offset(cx, 430f), 54f, t, ela = true)
    }
    // Thiago (à esquerda) jogando
    rotate(if (dia) 4f else pulo * 5f, Offset(470f, 760f)) {
        val camisa = Color(0xFF7A2048); val camisaEsc = Color(0xFF651A3B); val cabelo = Color(0xFF231914)
        if (!dia) controleNaFrente(t, Offset(588f, 544f - pulo * 10f), Offset(544f, 536f), camisa, pele, 32f)
        drawPath(Path().apply { // costas: ombros retos e cintura mais fina
            moveTo(446f, 490f); lineTo(494f, 490f); cubicTo(520f, 500f, 552f, 502f, 560f, 540f); cubicTo(560f, 580f, 538f, 610f, 540f, 740f)
            lineTo(400f, 740f); cubicTo(402f, 610f, 380f, 580f, 380f, 540f); cubicTo(388f, 502f, 420f, 500f, 446f, 490f); close()
        }, camisa)
        drawLine(camisa, Offset(396f, 534f), Offset(388f, 650f), 32f, StrokeCap.Round) // braço esquerdo
        if (dia) {
            // de dia ele assiste, com o braço apoiado no encosto do sofá
            drawLine(camisa, Offset(544f, 534f), Offset(622f, 592f), 32f, StrokeCap.Round)
            drawCircle(pele, 13f, Offset(640f, 600f))
        }
        drawRoundRect(pele, Offset(449f, 455f), Size(42f, 46f), CornerRadius(14f))
        drawCircle(pele, 12f, Offset(410f, 425f)); drawCircle(pele, 12f, Offset(530f, 425f))
        drawCircle(cabelo, 62f, Offset(470f, 408f))
        drawCircle(Color(0xFF3A2A1E), 62f, Offset(470f, 408f), style = Stroke(6f))
        drawRoundRect(pele, Offset(436f, 462f), Size(68f, 10f), CornerRadius(5f)) // nuca
        drawLine(Color(0xFF1A1A1A), Offset(404f, 420f), Offset(414f, 422f), 4f) // haste dos óculos
        drawLine(Color(0xFF1A1A1A), Offset(526f, 422f), Offset(536f, 420f), 4f)
        drawCircle(claro, 62f, Offset(470f, 408f))
        chapeu(festa, Offset(470f, 408f), 62f, t)
    }
    // sofá: encosto, almofadas e braços
    val sofa = Color(0xFF6B2F3A); val sofaClaro = Color(0xFF7E3946)
    drawRoundRect(sofa, Offset(180f, 600f), Size(760f, 330f), CornerRadius(60f))
    drawRoundRect(sofaClaro, Offset(200f, 600f), Size(720f, 46f), CornerRadius(30f))
    drawLine(Color(0xFF55242E), Offset(560f, 650f), Offset(560f, 900f), 5f)
    drawRoundRect(Color(0xFF5A2630), Offset(120f, 660f), Size(110f, 260f), CornerRadius(50f))
    drawRoundRect(Color(0xFF5A2630), Offset(890f, 660f), Size(110f, 260f), CornerRadius(50f))
    drawRoundRect(claro, Offset(180f, 600f), Size(820f, 300f), CornerRadius(60f))
}

/** O filho (2 anos) sentado no tapete, empilhando blocos coloridos. */
private fun DrawScope.crianca(t: Float) {
    translate(1050f, 830f) {
        val pele = Color(0xFFE8B896); val camisa = Color(0xFF1F2A4A); val cabelo = Color(0xFFB98E55); val short = Color(0xFF3A4A6A)
        drawOval(Color.Black.copy(alpha = .25f), Offset(-60f, 14f), Size(170f, 24f))
        // blocos já empilhados
        val cores = listOf(Color(0xFFE0453A), Color(0xFF3F7FD8), Color(0xFFF2B632))
        for ((i, c) in cores.withIndex()) drawRoundRect(c, Offset(62f, 2f - (i + 1) * 20f), Size(22f, 20f), CornerRadius(3f))
        drawRoundRect(Color(0xFF3FB56B), Offset(92f, -16f), Size(22f, 20f), CornerRadius(3f))
        drawCircle(Color(0xFFE0453A), 9f, Offset(-50f, 4f)) // bolinha
        // perninhas esticadas
        drawRoundRect(short, Offset(-30f, -14f), Size(60f, 26f), CornerRadius(12f))
        drawRoundRect(pele, Offset(20f, -6f), Size(34f, 16f), CornerRadius(8f))
        drawCircle(Color.White, 8f, Offset(56f, 2f))
        // corpo e braço que leva o bloco até a pilha
        drawRoundRect(camisa, Offset(-34f, -66f), Size(50f, 58f), CornerRadius(20f))
        val sobe = (sin(t * 2.2f) + 1f) / 2f
        val mao = Offset(30f + sobe * 34f, -34f - sobe * 40f)
        drawLine(camisa, Offset(0f, -54f), mao, 14f, StrokeCap.Round)
        drawCircle(pele, 8f, mao)
        drawRoundRect(Color(0xFF9C5BD6), mao + Offset(-8f, -26f), Size(18f, 18f), CornerRadius(3f))
        // cabeça grande de criança, olhando os blocos
        val cab = Offset(-6f, -92f + sin(t * 2.2f) * 1.5f)
        drawCircle(pele, 26f, cab)
        drawCircle(Color(0xFF1A1A1A), 2.6f, cab + Offset(12f, -2f))
        drawArc(Color(0xFFB0464A), 10f, 160f, false, cab + Offset(6f, 6f), Size(14f, 10f), style = Stroke(2.5f)) // sorriso
        drawArc(cabelo, 160f, 230f, true, cab - Offset(28f, 30f), Size(56f, 52f))
        drawCircle(pele, 6f, cab + Offset(-6f, 4f)) // orelha
    }
}

/** Os dois cachorros no tapete: a branquinha dormindo (com lacinho) e o pretinho acordado olhando a TV. */
private fun DrawScope.cachorros(t: Float) {
    // branquinha enrolada dormindo, respirando devagar
    translate(1265f, 818f) {
        val resp = 1f + .035f * sin(t * 1.5f)
        val corpo = Color(0xFFF3EFE8); val sombra = Color(0xFFDCD3C8)
        drawOval(Color.Black.copy(alpha = .25f), Offset(-95f, 22f), Size(200f, 30f))
        val rabo = sin(t * .9f) * 6f
        drawLine(corpo, Offset(-78f, 10f), Offset(-102f, -8f + rabo), 16f, StrokeCap.Round)
        drawOval(corpo, Offset(-88f, -38f * resp), Size(160f, 66f * resp))
        drawOval(sombra, Offset(-60f, -6f), Size(110f, 30f))
        drawOval(corpo, Offset(40f, 4f), Size(46f, 22f)) // patinha
        drawCircle(corpo, 34f, Offset(62f, -22f)) // cabeça deitada
        drawOval(sombra, Offset(82f, -20f), Size(30f, 22f)) // focinho
        drawCircle(Color(0xFF2A2433), 5f, Offset(108f, -12f)) // nariz
        drawLine(Color(0xFF6B6270), Offset(56f, -28f), Offset(68f, -26f), 2.5f) // olho fechado
        val orelha = sin(t * .5f).let { if (it > .96f) 8f else 0f } // de vez em quando mexe a orelha
        rotate(-20f + orelha, Offset(44f, -40f)) { drawOval(sombra, Offset(28f, -48f), Size(26f, 44f)) }
        // lacinho rosa
        drawPath(Path().apply { moveTo(66f, -54f); lineTo(52f, -66f); lineTo(52f, -44f); close(); moveTo(66f, -54f); lineTo(80f, -66f); lineTo(80f, -44f); close() }, Color(0xFFFF6FA8))
        drawCircle(Color(0xFFE0457F), 5f, Offset(66f, -55f))
        val z = (t * .5f) % 1f
        drawCircle(Color.White.copy(alpha = (1f - z) * .45f), 4f + z * 4f, Offset(92f + z * 16f, -70f - z * 40f))
    }
    // pretinho deitado de barriga, cabeça erguida olhando a TV e balançando o rabo
    translate(1480f, 826f) {
        val corpo = Color(0xFF1E1B22); val brilho = Color(0xFF6E8BFF).copy(alpha = .22f)
        drawOval(Color.Black.copy(alpha = .3f), Offset(-90f, 20f), Size(190f, 28f))
        val rabo = sin(t * 7f) * 16f
        drawLine(corpo, Offset(-70f, 0f), Offset(-104f, -14f + rabo), 14f, StrokeCap.Round)
        drawOval(corpo, Offset(-82f, -30f), Size(150f, 56f))
        drawOval(corpo, Offset(40f, 8f), Size(54f, 18f)); drawOval(corpo, Offset(30f, 14f), Size(54f, 18f)) // patas da frente
        val cab = Offset(58f, -48f + sin(t * 1.3f) * 2f)
        drawRoundRect(corpo, cab + Offset(-18f, 10f), Size(34f, 40f), CornerRadius(14f)) // pescoço
        drawCircle(corpo, 30f, cab)
        drawRoundRect(corpo, cab + Offset(12f, -2f), Size(34f, 24f), CornerRadius(12f)) // focinho
        drawCircle(Color(0xFF0A090C), 5f, cab + Offset(44f, 4f)) // nariz
        drawCircle(Color.White, 4.5f, cab + Offset(14f, -8f)); drawCircle(Color(0xFF0A090C), 2.5f, cab + Offset(15f, -8f)) // olho
        rotate(15f, cab + Offset(-10f, -20f)) { drawOval(Color(0xFF2B2730), cab + Offset(-24f, -30f), Size(24f, 46f)) } // orelha
        drawRoundRect(Color(0xFFE0453A), cab + Offset(-16f, 24f), Size(30f, 7f), CornerRadius(3f)) // coleira
        drawCircle(Color(0xFFF2B632), 4f, cab + Offset(0f, 34f))
        drawArc(brilho, 200f, 120f, false, Offset(-80f, -28f), Size(146f, 52f), style = Stroke(5f)) // luz da TV nas costas
        drawArc(brilho, 200f, 110f, false, cab - Offset(28f, 28f), Size(56f, 56f), style = Stroke(4f))
    }
}
