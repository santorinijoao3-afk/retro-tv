package com.retrotv.app

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Estações no Brasil. O início é calculado (equinócios e solstícios, fórmula de Meeus), no horário de Brasília. */
enum class Estacao { VERAO, OUTONO, INVERNO, PRIMAVERA;
    companion object {
        private val MEEUS = listOf(
            doubleArrayOf(2451623.80984, 365242.37404, .05169, -.00411, -.00057), doubleArrayOf(2451716.56767, 365241.62603, .00325, .00888, -.00030),
            doubleArrayOf(2451810.21715, 365242.01767, -.11575, .00337, .00078), doubleArrayOf(2451900.05952, 365242.74049, -.06223, -.00823, .00032))

        private fun inicio(ano: Int, i: Int): LocalDate {
            val y = (ano - 2000) / 1000.0; val k = MEEUS[i]
            val jd = k[0] + y * (k[1] + y * (k[2] + y * (k[3] + y * k[4])))
            return Instant.ofEpochSecond(((jd - 2440587.5) * 86400).toLong() - 70).atOffset(ZoneOffset.ofHours(-3)).toLocalDate()
        }

        fun de(d: LocalDate): Estacao = when {
            d.isBefore(inicio(d.year, 0)) || !d.isBefore(inicio(d.year, 3)) -> VERAO
            d.isBefore(inicio(d.year, 1)) -> OUTONO
            d.isBefore(inicio(d.year, 2)) -> INVERNO
            else -> PRIMAVERA
        }
    }
}

private fun DrawScope.travessas() {
    drawLine(Color(0xFF3B3157), Offset(265f, 130f), Offset(265f, 430f), 8f); drawLine(Color(0xFF3B3157), Offset(130f, 280f), Offset(400f, 280f), 8f)
}

private fun DrawScope.folha(c: Offset, r: Float, giro: Float, cor: Color) = rotate(giro, c) {
    drawPath(Path().apply { moveTo(c.x - r, c.y); quadraticTo(c.x, c.y - r * .9f, c.x + r, c.y); quadraticTo(c.x, c.y + r * .9f, c.x - r, c.y); close() }, cor)
    drawLine(Color.Black.copy(alpha = .22f), c - Offset(r * 1.25f, 0f), c + Offset(r * .7f, 0f), 1.3f)
}

private val OUTONO = listOf(0xFFE07A2E, 0xFFC9482B, 0xFFE8B13A, 0xFFA65A2A).map { Color(it) }

/** O que se vê pela janela em cada estação. */
fun DrawScope.janelaDaEstacao(e: Estacao, t: Float, dia: Boolean) {
    val sombra = if (dia) 1f else .62f
    fun Color.luz() = Color(red * sombra, green * sombra, blue * sombra, alpha)
    clipRect(148f, 136f, 384f, 424f) { // só o vidro: não passa por cima das cortinas
        when (e) {
            Estacao.VERAO -> { // praia com coqueiro
                drawRect(Brush.verticalGradient(listOf(Color(0xFF2FA9C9).luz(), Color(0xFF1C7FB0).luz()), 345f, 405f), Offset(130f, 345f), Size(270f, 60f))
                for (i in 0 until 7) { val x = 120f + (i * 53f + t * 9f) % 290f; drawLine(Color.White.copy(alpha = .5f * sombra), Offset(x, 356f + i % 3 * 13f), Offset(x + 24f, 356f + i % 3 * 13f), 2.4f, StrokeCap.Round) }
                drawOval(Color(0xFFF1D79A).luz(), Offset(90f, 392f), Size(360f, 90f))
                drawPath(Path().apply { moveTo(166f, 432f); quadraticTo(172f, 350f, 196f, 292f); lineTo(203f, 295f); quadraticTo(184f, 352f, 181f, 432f); close() }, Color(0xFF8A5F3C).luz())
                val topo = Offset(200f, 292f); val v = sin(t * 1.1f) * 3f
                for ((dx, dy) in listOf(-58f to -8f, -44f to -34f, -8f to -48f, 34f to -40f, 58f to -10f, 44f to 22f, -40f to 22f)) drawPath(Path().apply {
                    moveTo(topo.x, topo.y); quadraticTo(topo.x + dx * .5f + v, topo.y + dy - 14f, topo.x + dx + v, topo.y + dy + 12f); quadraticTo(topo.x + dx * .5f + v, topo.y + dy + 4f, topo.x, topo.y); close() }, Color(0xFF2E9A55).luz())
                drawCircle(Color(0xFF6B4A2A).luz(), 5f, topo + Offset(-5f, 5f)); drawCircle(Color(0xFF6B4A2A).luz(), 5f, topo + Offset(6f, 6f))
            }
            Estacao.OUTONO -> { // galho com folhas que caem
                drawOval(Color(0xFF9A6A35).luz(), Offset(80f, 396f), Size(260f, 90f)); drawOval(Color(0xFFB87A34).luz(), Offset(230f, 402f), Size(260f, 90f))
                val g = Path().apply { moveTo(126f, 186f); quadraticTo(190f, 172f, 246f, 196f); moveTo(180f, 178f); quadraticTo(210f, 158f, 232f, 152f); moveTo(126f, 250f); quadraticTo(158f, 236f, 182f, 246f) }
                drawPath(g, Color(0xFF5A3E2A).luz(), style = Stroke(7f, cap = StrokeCap.Round))
                for (i in 0 until 17) folha(Offset(138f + (i * 37f) % 116f, 146f + (i * 29f) % 62f + sin(t + i) * 1.5f), 11f, i * 47f + sin(t * 1.4f + i) * 7f, OUTONO[i % 4].luz())
                for (i in 0 until 5) folha(Offset(138f + i * 12f, 236f + i % 2 * 13f), 9f, i * 61f, OUTONO[i % 4].luz())
                for (i in 0 until 8) { val p = (t * .11f + i * .125f) % 1f; folha(Offset(150f + (i * 71f) % 230f + sin(p * 11f + i) * 22f, 190f + p * 235f), 8f, p * 620f + i * 40f, OUTONO[i % 4].luz()) }
            }
            Estacao.INVERNO -> { // céu fechado, garoa e vidro embaçado
                drawRect(Brush.verticalGradient(if (dia) listOf(Color(0xFF8FA2B8), Color(0xFFC3CFDA)) else listOf(Color(0xFF141C33), Color(0xFF35415C)), 130f, 430f), Offset(130f, 130f), Size(270f, 300f))
                for (k in 0 until 4) { val x = 100f + ((t * (5f + k) + k * 97f) % 360f); drawOval((if (dia) Color(0xFFE3E9EF) else Color(0xFF55607A)).copy(alpha = .6f), Offset(x - 60f, 150f + k * 27f), Size(150f, 42f)) }
                drawPath(Path().apply { moveTo(130f, 392f); quadraticTo(200f, 340f, 262f, 384f); quadraticTo(330f, 330f, 400f, 376f); lineTo(400f, 430f); lineTo(130f, 430f); close() }, Color(0xFF5F7C78).luz())
                for (i in 0 until 26) { val y = 130f + (t * (190f + i % 4 * 22f) + i * 53f) % 310f; val x = 134f + (i * 41f) % 270f; drawLine(Color(0xFFDCEBFA).copy(alpha = .45f), Offset(x, y), Offset(x - 3f, y + 13f), 1.8f, StrokeCap.Round) }
                for ((x, y) in listOf(130f to 430f, 400f to 430f, 130f to 130f, 400f to 130f)) drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .5f), Color.Transparent), Offset(x, y), 92f), 92f, Offset(x, y))
            }
            Estacao.PRIMAVERA -> { // ipê-amarelo florido e borboletas
                drawOval(Color(0xFF55A84E).luz(), Offset(70f, 384f), Size(270f, 100f)); drawOval(Color(0xFF6FBE59).luz(), Offset(220f, 394f), Size(280f, 100f))
                drawPath(Path().apply { moveTo(196f, 424f); quadraticTo(204f, 350f, 200f, 300f); moveTo(202f, 340f); quadraticTo(182f, 310f, 170f, 290f); moveTo(202f, 330f); quadraticTo(226f, 306f, 238f, 280f) }, Color(0xFF6B4A32).luz(), style = Stroke(8f, cap = StrokeCap.Round))
                for (i in 0 until 26) { val a = i * 2.4f; val r = 11f * kotlin.math.sqrt(i.toFloat()); drawCircle((if (i % 3 == 0) Color(0xFFFFE257) else if (i % 3 == 1) Color(0xFFF7C82A) else Color(0xFFFFD23C)).luz(), 16f, Offset(202f + cos(a) * r * 1.15f, 262f + sin(a) * r * .8f + sin(t * .8f + i) * 1.2f)) }
                for (i in 0 until 9) flor(142f + i * 31f, 411f + (i * 7f) % 13f, 7.5f, listOf(Color(0xFFE86FB0), Color(0xFFF7F3EC), Color(0xFFB07BE0))[i % 3].luz(), Color(0xFFFFE27A).luz())
                for (i in 0 until 6) { val p = (t * .1f + i * .17f) % 1f; drawOval(Color(0xFFFFE257).luz(), Offset(150f + (i * 47f) % 120f + sin(p * 9f + i) * 14f, 290f + p * 130f), Size(8f, 5f)) }
                for (i in 0..1) borboleta(Offset(325f + sin(t * .5f + i * 3f) * 42f, 235f + i * 90f + sin(t * 1.1f + i) * 20f), 9f, t + i, if (i == 0) Color(0xFFE8762E) else Color(0xFF6FA8F0))
            }
        }
        travessas()
    }
}

private fun DrawScope.borboleta(c: Offset, r: Float, t: Float, cor: Color) {
    val a = .35f + .65f * abs(sin(t * 7f))
    for (l in listOf(-1f, 1f)) { drawOval(cor, Offset(c.x + (if (l < 0) -r * 1.5f * a else 0f), c.y - r), Size(r * 1.5f * a, r * 1.15f)); drawOval(cor.copy(alpha = .8f), Offset(c.x + (if (l < 0) -r * 1.1f * a else 0f), c.y), Size(r * 1.1f * a, r * .9f)) }
    drawLine(Color(0xFF2A2030), c - Offset(0f, r * .8f), c + Offset(0f, r * .7f), 2.4f, StrokeCap.Round)
}

/** Cantinho da sala na estação (só quando não há festa). */
fun DrawScope.cantoDaEstacao(e: Estacao, t: Float) {
    when (e) {
        Estacao.VERAO -> { // ventilador de pé
            val c = Offset(1526f, 456f)
            drawOval(Color.Black.copy(alpha = .3f), Offset(1478f, 690f), Size(98f, 18f)); drawOval(Color(0xFF4A4358), Offset(1484f, 682f), Size(84f, 18f)); drawRect(Color(0xFF6A6280), Offset(1522f, 500f), Size(8f, 188f))
            val g = sin(t * .5f) * 10f
            rotate(g, c) {
                drawCircle(Color(0xFF1C1826).copy(alpha = .55f), 60f, c)
                rotate(t * 520f, c) { for (k in 0 until 4) rotate(k * 90f, c) { drawOval(Color(0xFF7FD0E8).copy(alpha = .7f), Offset(c.x - 13f, c.y - 52f), Size(30f, 50f)) } }
                for (k in 0 until 12) rotate(k * 30f, c) { drawLine(Color(0xFFB9B4C6).copy(alpha = .55f), c, c - Offset(0f, 60f), 1.6f) }
                drawCircle(Color(0xFFB9B4C6), 60f, c, style = Stroke(4f)); drawCircle(Color(0xFFE0453A), 11f, c)
            }
            for (k in 0 until 3) { val p = (t * .8f + k * .33f) % 1f; drawLine(Color.White.copy(alpha = .22f * (1f - p)), Offset(1462f - p * 26f, 430f + k * 26f), Offset(1446f - p * 26f, 430f + k * 26f), 3f, StrokeCap.Round) }
        }
        Estacao.OUTONO -> { mesa(); caneca(1500f, t, Color(0xFFC9482B))
            drawPath(Path().apply { moveTo(1538f, 556f); lineTo(1566f, 556f); lineTo(1572f, 598f); lineTo(1532f, 598f); close() }, Color(0xFF8A5F3C))
            for (i in 0 until 7) { val f = Offset(1552f + (i - 3) * 13f, 506f + abs(i - 3) * 11f - i % 2 * 14f + sin(t + i) * 1.5f); drawLine(Color(0xFF6B4A32), Offset(1552f, 558f), f, 3f); folha(f, 14f, -90f + (i - 3) * 24f, OUTONO[i % 4]) }
            for (i in 0 until 6) folha(Offset(1452f + i * 26f, 700f + i % 3 * 7f), 10f, i * 53f, OUTONO[i % 4])
        }
        Estacao.INVERNO -> { mesa(); caneca(1498f, t, Color(0xFF3F7FD8))
            for ((i, c) in listOf(0xFFE8E2D4, 0xFFB5473C, 0xFFE8E2D4).withIndex()) drawRoundRect(Color(c), Offset(1528f, 584f - i * 14f), Size(58f, 14f), CornerRadius(7f)) // cobertas dobradas
            for (k in 0 until 6) drawLine(Color.Black.copy(alpha = .12f), Offset(1535f + k * 9f, 558f), Offset(1535f + k * 9f, 596f), 1.6f)
        }
        Estacao.PRIMAVERA -> { mesa(); flores(1527f, 598f, t); borboleta(Offset(1500f + sin(t * .6f) * 34f, 402f + sin(t * 1.3f) * 16f), 13f, t, Color(0xFFE8762E)) }
    }
}

private fun DrawScope.caneca(x: Float, t: Float, cor: Color) {
    drawCircle(cor, 12f, Offset(x + 19f, 578f), style = Stroke(5f)); drawRoundRect(cor, Offset(x - 19f, 560f), Size(38f, 38f), CornerRadius(6f)); drawOval(Color(0xFF4A2A1C), Offset(x - 16f, 556f), Size(32f, 9f))
    for (k in 0..1) { val b = sin(t * 1.8f + k * 2f) * 5f; drawPath(Path().apply { moveTo(x - 7f + k * 14f, 552f); cubicTo(x - 15f + k * 14f + b, 540f, x + 1f + k * 14f - b, 530f, x - 7f + k * 14f + b, 516f) }, Color.White.copy(alpha = .30f), style = Stroke(3.5f, cap = StrokeCap.Round)) }
}

/** Páscoa: o amanhecer da ressurreição na janela, com a luz enchendo a sala. */
fun DrawScope.pascoa(t: Float) {
    val sol = Offset(268f, 296f); val respira = .5f + .5f * sin(t * .8f)
    // sala aquecida e raios que saem da janela pela parede
    drawRect(Brush.radialGradient(listOf(Color(0xFFFFC765).copy(alpha = .34f), Color(0xFFFFA94D).copy(alpha = .10f), Color.Transparent), sol, 1150f), Offset.Zero, Size(1600f, 900f))
    clipRect(0f, 0f, 1600f, 642f) { rotate(sin(t * .12f) * 5f, sol) { for (k in 0 until 16) rotate(k * 22.5f, sol) {
        drawPath(Path().apply { moveTo(sol.x, sol.y); lineTo(sol.x + 1500f, sol.y - 58f); lineTo(sol.x + 1500f, sol.y + 58f); close() },
            Brush.radialGradient(listOf(Color(0xFFFFE9A8).copy(alpha = if (k % 2 == 0) .15f + .05f * respira else .07f), Color.Transparent), sol, 1250f)) } } }
    clipRect(130f, 130f, 400f, 430f) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF3E4C9A), Color(0xFFC46A9A), Color(0xFFFFA65C), Color(0xFFFFE39A)), 130f, 330f), Offset(130f, 130f), Size(270f, 300f))
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFFBE6), Color(0xFFFFE48A).copy(alpha = .75f), Color.Transparent), sol, 140f + 12f * respira), 152f, sol)
        rotate(t * 2.5f, sol) { for (k in 0 until 18) rotate(k * 20f, sol) { drawPath(Path().apply { moveTo(sol.x + 40f, sol.y - 3f); lineTo(sol.x + 200f, sol.y - 11f); lineTo(sol.x + 200f, sol.y + 11f); lineTo(sol.x + 40f, sol.y + 3f); close() }, Color(0xFFFFF6CF).copy(alpha = .30f)) } }
        drawCircle(Color(0xFFFFFDF0), 38f, sol)
        for (k in 0 until 4) { val x = 130f + ((t * (3f + k) + k * 88f) % 360f) - 60f; val y = 160f + k * 24f; val c = Color(0xFFFFE3D2).copy(alpha = .75f); drawOval(c, Offset(x, y), Size(74f, 13f)); drawOval(c, Offset(x + 18f, y - 7f), Size(36f, 16f)) }
        // o monte com as três cruzes; na do meio, o pano branco
        drawPath(Path().apply { moveTo(120f, 372f); cubicTo(180f, 340f, 214f, 318f, 268f, 316f); cubicTo(322f, 318f, 356f, 344f, 410f, 366f); lineTo(410f, 440f); lineTo(120f, 440f); close() }, Color(0xFF4A3048))
        fun cruz(x: Float, base: Float, h: Float, e: Float) { drawLine(Color(0xFF2E1B26), Offset(x, base), Offset(x, base - h), e); drawLine(Color(0xFF2E1B26), Offset(x - h * .29f, base - h * .72f), Offset(x + h * .29f, base - h * .72f), e) }
        cruz(196f, 342f, 68f, 6f); cruz(340f, 340f, 68f, 6f); cruz(268f, 324f, 112f, 9f)
        val v = sin(t * 1.2f) * 3f
        drawPath(Path().apply { moveTo(238f, 240f); quadraticTo(268f, 262f, 298f, 240f); lineTo(301f, 246f); cubicTo(306f + v, 262f, 302f + v, 276f, 306f + v, 288f); lineTo(294f + v, 286f); cubicTo(294f, 272f, 292f, 262f, 290f, 254f); quadraticTo(268f, 272f, 246f, 254f)
            cubicTo(244f, 264f, 244f, 274f, 243f + v, 284f); lineTo(231f + v, 286f); cubicTo(235f, 272f, 232f, 260f, 235f, 246f); close() }, Color(0xFFFFFDF6))
        // o sepulcro vazio, a pedra removida e a luz saindo
        drawPath(Path().apply { moveTo(120f, 440f); lineTo(120f, 384f); cubicTo(146f, 350f, 218f, 346f, 252f, 384f); cubicTo(270f, 402f, 274f, 424f, 276f, 440f); close() }, Color(0xFF7A6257))
        val porta = Offset(188f, 404f)
        drawPath(Path().apply { moveTo(porta.x - 10f, 392f); lineTo(porta.x + 210f, 418f); lineTo(porta.x + 180f, 440f); lineTo(porta.x - 20f, 440f); close() }, Brush.radialGradient(listOf(Color(0xFFFFF6CF).copy(alpha = .85f), Color.Transparent), porta, 200f))
        drawRoundRect(Color(0xFFFFF9DE), Offset(162f, 372f), Size(52f, 70f), CornerRadius(26f)); drawRoundRect(Color(0xFFD9A858), Offset(162f, 372f), Size(52f, 70f), CornerRadius(26f), style = Stroke(3f))
        drawCircle(Color(0xFFFFE9A0).copy(alpha = .30f + .20f * respira), 52f, porta)
        drawCircle(Color(0xFF94796A), 29f, Offset(243f, 412f)); drawCircle(Color(0xFF6A5247), 29f, Offset(243f, 412f), style = Stroke(3f)); drawArc(Color(0xFFFFE3A8), 130f, 110f, false, Offset(217f, 386f), Size(52f, 52f), style = Stroke(3f))
        for (i in 0 until 8) flor(286f + i * 14f, 416f + (i * 5f) % 11f, 6f, if (i % 2 == 0) Color(0xFFFFFDF6) else Color(0xFFF7B7D2), Color(0xFFFFD84A))
    }
    drawRoundRect(Color(0xFFE9C46A), Offset(130f, 130f), Size(270f, 300f), CornerRadius(8f), style = Stroke(7f))
    // cantinho: toalha branca, cruz com lírios e a Palavra aberta
    mesa()
    drawPath(Path().apply { moveTo(1462f, 598f); lineTo(1592f, 598f); lineTo(1596f, 632f); for (k in 0 until 6) quadraticTo(1585f - k * 23f, 646f, 1574f - k * 23f, 632f); close() }, Color(0xFFFBF7EA))
    val c = Offset(1526f, 440f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3C4).copy(alpha = .60f + .15f * respira), Color.Transparent), c + Offset(0f, 30f), 120f), 120f, c + Offset(0f, 30f))
    drawLine(Color(0xFF7A4E30), Offset(1526f, 416f), Offset(1526f, 598f), 13f); drawLine(Color(0xFF7A4E30), Offset(1484f, 466f), Offset(1568f, 466f), 13f)
    drawPath(Path().apply { moveTo(1488f, 460f); quadraticTo(1526f, 488f, 1564f, 460f); lineTo(1567f, 470f); lineTo(1570f, 520f); lineTo(1555f, 514f); lineTo(1554f, 480f); quadraticTo(1526f, 502f, 1498f, 480f); lineTo(1497f, 514f); lineTo(1482f, 520f); lineTo(1485f, 470f); close() }, Color(0xFFFFFDF6))
    for ((lx, ly, g) in listOf(Triple(1482f, 546f, -28f), Triple(1504f, 562f, -10f), Triple(1552f, 560f, 12f), Triple(1574f, 544f, 30f))) {
        drawLine(Color(0xFF3F9A5A), Offset(lx, ly + 8f), Offset(1526f + (lx - 1526f) * .5f, 598f), 3.5f)
        rotate(g, Offset(lx, ly)) { // lírio
            for (k in -1..1) rotate(k * 34f, Offset(lx, ly + 10f)) { drawOval(Color(0xFFFFFDF6), Offset(lx - 6.5f, ly - 20f), Size(13f, 31f)); drawLine(Color(0xFFE6E3C8), Offset(lx, ly - 14f), Offset(lx, ly + 8f), 1.4f) }
            for (k in -1..1) drawLine(Color(0xFFF2B632), Offset(lx, ly + 4f), Offset(lx + k * 5f, ly - 11f), 1.8f, StrokeCap.Round)
        }
    }
    drawPath(Path().apply { moveTo(1526f, 588f); quadraticTo(1510f, 576f, 1492f, 583f); lineTo(1490f, 597f); quadraticTo(1510f, 591f, 1526f, 600f); quadraticTo(1542f, 591f, 1562f, 597f); lineTo(1560f, 583f); quadraticTo(1542f, 576f, 1526f, 588f); close() }, Color(0xFFFFF8E6))
    drawLine(Color(0xFFC0392F), Offset(1526f, 588f), Offset(1526f, 600f), 2.5f)
    pomba(Offset(1520f + sin(t * .5f) * 10f, 350f + sin(t * .9f) * 8f), t)
    // centelhas douradas subindo
    for (i in 0 until 34) { val p = (t * (.035f + i % 4 * .008f) + i * .137f) % 1f; val x = (i * 137f) % 1600f + sin(t * .7f + i) * 16f
        drawCircle(Color(0xFFFFE9A0).copy(alpha = .75f * sin(p * PI.toFloat())), 1.8f + i % 3, Offset(x, 640f - p * 600f)) }
}

private fun DrawScope.pomba(c: Offset, t: Float) {
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .40f), Color.Transparent), c, 70f), 70f, c)
    val b = Color(0xFFFFFEFA); val s = Color(0xFFDDE3F0); val asa = .72f + .28f * sin(t * 5f)
    fun lado(l: Float, cor: Color) = scale(1f, asa, c) { drawPath(Path().apply { moveTo(c.x - 4f * l, c.y); cubicTo(c.x + 4f * l, c.y - 34f, c.x + 30f * l, c.y - 52f, c.x + 56f * l, c.y - 50f); cubicTo(c.x + 50f * l, c.y - 34f, c.x + 44f * l, c.y - 24f, c.x + 34f * l, c.y - 14f); cubicTo(c.x + 26f * l, c.y - 4f, c.x + 14f * l, c.y + 6f, c.x - 4f * l, c.y + 8f); close() }, cor) }
    lado(1f, s)
    drawPath(Path().apply { moveTo(c.x + 14f, c.y + 6f); lineTo(c.x + 42f, c.y + 12f); lineTo(c.x + 37f, c.y + 20f); lineTo(c.x + 40f, c.y + 27f); lineTo(c.x + 10f, c.y + 16f); close() }, b)
    drawOval(b, Offset(c.x - 22f, c.y - 7f), Size(44f, 26f)); drawCircle(b, 10.5f, c + Offset(-22f, -3f)); lado(-1f, b)
    drawPath(Path().apply { moveTo(c.x - 31f, c.y - 5f); lineTo(c.x - 40f, c.y); lineTo(c.x - 31f, c.y + 2f); close() }, Color(0xFFF2A63C)); drawCircle(Color(0xFF2A2030), 1.7f, c + Offset(-25f, -5f))
    drawPath(Path().apply { moveTo(c.x - 37f, c.y + 1f); quadraticTo(c.x - 46f, c.y + 10f, c.x - 43f, c.y + 20f) }, Color(0xFF3F9A5A), style = Stroke(2.4f)) // ramo de oliveira
    for (k in 0 until 3) { folha(c + Offset(-47f, 8f + k * 5f), 5f, 25f, Color(0xFF55B06E)); folha(c + Offset(-37f, 9f + k * 5f), 5f, -30f, Color(0xFF55B06E)) }
}

/** Dia das Mães: flores, presente e balões de coração. */
fun DrawScope.mimosDaMamae(t: Float) {
    mesa()
    for ((i, b) in listOf(1484f to 350f, 1530f to 306f, 1572f to 356f).withIndex()) {
        val x = b.first + sin(t * .9f + i) * 5f; val y = b.second + sin(t * 1.2f + i * 2f) * 5f
        drawPath(Path().apply { moveTo(x, y + 26f); quadraticTo(x + 8f, y + 110f, 1562f, 556f) }, Color.White.copy(alpha = .4f), style = Stroke(1.6f))
        coracao(x, y, 27f, listOf(Color(0xFFE8518A), Color(0xFFE0453A), Color(0xFFB07BE0))[i]); drawOval(Color.White.copy(alpha = .35f), Offset(x - 19f, y - 14f), Size(10f, 12f))
    }
    scale(.72f, .72f, Offset(1498f, 598f)) { flores(1498f, 598f, t) }
    drawRoundRect(Color(0xFFF08CB8), Offset(1540f, 558f), Size(46f, 40f), CornerRadius(3f)); drawRect(Color(0xFFFFF6E6), Offset(1559f, 558f), Size(7f, 40f)); drawRect(Color(0xFFFFF6E6), Offset(1540f, 572f), Size(46f, 6f))
    drawCircle(Color(0xFFFFF6E6), 7f, Offset(1554f, 552f), style = Stroke(3.5f)); drawCircle(Color(0xFFFFF6E6), 7f, Offset(1571f, 552f), style = Stroke(3.5f))
}
