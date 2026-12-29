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
import androidx.compose.ui.graphics.drawscope.translate
import java.time.LocalDate
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Enfeite da sala do descanso conforme o dia. */
class Festa(val tipo: Tipo, val faixa: String?, val estacao: Estacao = Estacao.VERAO) {
    enum class Tipo { NENHUMA, NATAL, ANO_NOVO, JUNINA, CARNAVAL, MULHER, TIRADENTES, CORPUS_CHRISTI, INDEPENDENCIA, APARECIDA, REPUBLICA, PASCOA, MAES }

    companion object {
        val NENHUMA = Festa(Tipo.NENHUMA, null)

        /** `teste`: "25/12" ou "28/03/2027" finge que é esse dia. */
        fun hoje(teste: String? = null): Festa {
            val c = Calendar.getInstance()
            val p = teste?.split('/')?.mapNotNull { it.trim().toIntOrNull() }?.takeIf { it.size >= 2 }
            val dia = p?.get(0) ?: c.get(Calendar.DAY_OF_MONTH); val mes = p?.get(1) ?: (c.get(Calendar.MONTH) + 1); val ano = p?.getOrNull(2) ?: c.get(Calendar.YEAR)
            // datas que mudam todo ano: contadas a partir da Páscoa
            val hoje = LocalDate.of(ano, mes, dia); val pascoa = pascoa(ano)
            val estacao = Estacao.de(hoje); val maes = LocalDate.of(ano, 5, 1).let { it.plusDays((7 - it.dayOfWeek.value) % 7 + 7L) } // segundo domingo
            return when {
                hoje == pascoa -> Festa(Tipo.PASCOA, "Ele ressuscitou! Feliz Páscoa!", estacao)
                hoje == maes -> Festa(Tipo.MAES, "Feliz Dia das Mães!", estacao)
                !hoje.isBefore(pascoa.minusDays(50)) && !hoje.isAfter(pascoa.minusDays(47)) -> Festa(Tipo.CARNAVAL, "Feliz Carnaval!", estacao) // sábado a terça
                hoje == pascoa.plusDays(60) -> Festa(Tipo.CORPUS_CHRISTI, "Corpus Christi", estacao)
                mes == 3 && dia == 8 -> Festa(Tipo.MULHER, "Feliz Dia da Mulher!", estacao)
                mes == 4 && dia == 21 -> Festa(Tipo.TIRADENTES, "Dia de Tiradentes", estacao)
                mes == 9 && dia == 7 -> Festa(Tipo.INDEPENDENCIA, "Independência do Brasil", estacao)
                mes == 10 && dia == 12 -> Festa(Tipo.APARECIDA, "Nossa Senhora Aparecida", estacao)
                mes == 11 && dia == 15 -> Festa(Tipo.REPUBLICA, "Proclamação da República", estacao)
                mes == 12 && dia == 31 -> Festa(Tipo.ANO_NOVO, "Feliz ${ano + 1}!", estacao)
                mes == 1 && dia == 1 -> Festa(Tipo.ANO_NOVO, "Feliz $ano!", estacao)
                mes == 12 || mes == 1 && dia <= 6 -> Festa(Tipo.NATAL, null, estacao)
                mes == 6 -> Festa(Tipo.JUNINA, null, estacao)
                else -> Festa(Tipo.NENHUMA, null, estacao)
            }
        }

        /** Domingo de Páscoa (cálculo de Meeus/Jones/Butcher). */
        internal fun pascoa(ano: Int): LocalDate {
            val a = ano % 19; val b = ano / 100; val c = ano % 100
            val h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30
            val l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7
            val m = (a + 11 * h + 22 * l) / 451; val x = h + l - 7 * m + 114
            return LocalDate.of(ano, x / 31, x % 31 + 1)
        }
    }
}

private val FESTIVAS = listOf(0xFFE0453A, 0xFFF2B632, 0xFF3FB56B, 0xFF3F7FD8, 0xFFE86FB0).map { Color(it) }
private val BRASIL = listOf(0xFF1E9C4A, 0xFFF7D02C, 0xFF2456B8, 0xFFF4F1E8).map { Color(it) }
private fun pisca(t: Float, i: Int) = .45f + .55f * ((sin(t * 2.6f + i * 1.9f) + 1f) / 2f)

/** Tudo que fica atrás das pessoas. */
fun DrawScope.enfeites(festa: Festa, t: Float, dia: Boolean, faixa: DrawScope.(Offset, String) -> Unit) {
    if (festa.tipo != Festa.Tipo.PASCOA && festa.tipo != Festa.Tipo.ANO_NOVO && festa.tipo != Festa.Tipo.INDEPENDENCIA) janelaDaEstacao(festa.estacao, t, dia)
    when (festa.tipo) {
        Festa.Tipo.NENHUMA -> { cantoDaEstacao(festa.estacao, t); return }
        Festa.Tipo.PASCOA -> pascoa(t)
        Festa.Tipo.MAES -> { varal { x, y, i -> coracao(x, y + 11f, 11f, if (i % 2 == 0) Color(0xFFE8518A) else Color(0xFFF7F3EC)) }; mimosDaMamae(t); coracoesSubindo(t) }
        Festa.Tipo.NATAL -> { varal { x, y, i -> lampada(x, y, i, t) }; arvore(t) }
        Festa.Tipo.ANO_NOVO -> { fogos(t); arvore(t) }
        Festa.Tipo.JUNINA -> { varal { x, y, i -> bandeirinha(x, y, i, t) }; mesa(); quitutes(); lanterna(1478f, 300f, 0, t); lanterna(1560f, 330f, 2, t) }
        Festa.Tipo.CARNAVAL -> { serpentinas(t); mesa(); fantasia(t) }
        Festa.Tipo.MULHER -> { varal { x, y, i -> coracao(x, y + 11f, 11f, if (i % 2 == 0) Color(0xFFE8518A) else Color(0xFFB07BE0)) }; mesa(); flores(1527f, 598f, t); coracoesSubindo(t) }
        Festa.Tipo.TIRADENTES -> { varal { x, y, i -> bandeirinha(x, y, i, t, listOf(Color(0xFFF4F1E8), Color(0xFFD0322C))) }; mastro(t) { bandeiraMinas() } }
        Festa.Tipo.CORPUS_CHRISTI -> { varal { x, y, i -> flor(x, y + 9f, 9f, FESTIVAS[i % 5], Color(0xFFFFE9A0)) }; tapeteDeFlores(); mesa(); calice(t) }
        Festa.Tipo.INDEPENDENCIA -> { fogos(t, BRASIL); varal { x, y, i -> bandeirinha(x, y, i, t, BRASIL.take(2)) }; mastro(t) { bandeiraBrasil() } }
        Festa.Tipo.REPUBLICA -> { varal { x, y, i -> estrela(Offset(x, y + 11f), 12f, BRASIL[i % 4]) }; mastro(t) { bandeiraBrasil() } }
        Festa.Tipo.APARECIDA -> { varal { x, y, i -> lampada(x, y, i, t, listOf(Color(0xFFFFE27A), Color(0xFF8FC4FF))) }; mesa(); padroeira(t) }
    }
    val ouro = festa.tipo == Festa.Tipo.PASCOA
    festa.faixa?.let {
        drawLine(Color(0xFF8A6450), Offset(470f, 6f), Offset(560f, 26f), 3f); drawLine(Color(0xFF8A6450), Offset(1130f, 6f), Offset(1040f, 26f), 3f)
        for (l in listOf(-1f, 1f)) drawPath(Path().apply { moveTo(800f + l * 235f, 30f); lineTo(800f + l * 285f, 30f); lineTo(800f + l * 268f, 53f); lineTo(800f + l * 285f, 76f); lineTo(800f + l * 235f, 76f); close() }, if (ouro) Color(0xFFB8862B) else Color(0xFFA62E28))
        drawRoundRect(if (ouro) Color(0xFFD9A63A) else Color(0xFFE0453A), Offset(550f, 18f), Size(500f, 56f), CornerRadius(8f))
        drawRoundRect(if (ouro) Color(0xFFFFF6DC) else Color(0xFFF2C94C), Offset(557f, 24f), Size(486f, 44f), CornerRadius(6f), style = Stroke(2f))
        faixa(Offset(800f, 46f), it)
    }
    if (festa.tipo == Festa.Tipo.ANO_NOVO || festa.tipo == Festa.Tipo.CARNAVAL) for (i in 0 until 46) { // confete caindo
        val x = (i * 173f) % 1600f + sin(t * 1.3f + i) * 18f; val y = (t * (38f + i % 5 * 9f) + i * 97f) % 660f
        drawRect(FESTIVAS[i % 5].copy(alpha = .75f), Offset(x, y), Size(7f, 3f + 6f * ((sin(t * 4f + i) + 1f) / 2f)))
    }
}

private inline fun DrawScope.varal(peca: (Float, Float, Int) -> Unit) {
    var i = 0
    for (k in 0 until 5) {
        val x0 = k * 320f
        val fio = Path().apply { moveTo(x0, -2f); quadraticTo(x0 + 160f, 22f, x0 + 320f, -2f) }
        drawPath(fio, Color(0xFF14101C), style = Stroke(2.5f))
        for (n in 0 until 8) { val p = (n + .5f) / 8f; peca(x0 + 320f * p, -2f + 48f * p * (1f - p), i++) }
    }
}

private fun DrawScope.lampada(x: Float, y: Float, i: Int, t: Float, cores: List<Color> = FESTIVAS) {
    val c = cores[i % cores.size]; val a = pisca(t, i)
    drawCircle(c.copy(alpha = .22f * a), 15f, Offset(x, y + 9f))
    drawRect(Color(0xFF14101C), Offset(x - 2.5f, y), Size(5f, 5f)); drawOval(c.copy(alpha = .35f + .65f * a), Offset(x - 4.5f, y + 4f), Size(9f, 13f))
}

private fun DrawScope.bandeirinha(x: Float, y: Float, i: Int, t: Float, cores: List<Color> = FESTIVAS) {
    val v = sin(t * 1.6f + i) * 2f
    drawPath(Path().apply { moveTo(x - 13f, y); lineTo(x + 13f, y); lineTo(x + 13f + v, y + 22f); lineTo(x + v, y + 14f); lineTo(x - 13f + v, y + 22f); close() }, cores[i % cores.size])
}

/** Árvore ao lado do televisor, com presentes. */
private fun DrawScope.arvore(t: Float) {
    val cx = 1526f
    drawRect(Color(0xFF5A3A28), Offset(cx - 10f, 660f), Size(20f, 34f))
    drawOval(Color.Black.copy(alpha = .3f), Offset(cx - 70f, 684f), Size(140f, 22f))
    for (k in 0 until 4) {
        val topo = 372f + k * 62f; val base = topo + 104f; val larg = 28f + k * 12f
        drawPath(Path().apply { moveTo(cx, topo); lineTo(cx + larg, base); quadraticTo(cx, base + 14f, cx - larg, base); close() }, if (k % 2 == 0) Color(0xFF1F6B42) else Color(0xFF278050))
    }
    for (i in 0 until 19) { // bolas e luzes
        val p = (i + 1.5f) / 21f; val y = 385f + p * 275f; val larg = 8f + p * 58f
        val x = cx + sin(i * 2.4f) * larg * .82f; val c = FESTIVAS[i % 5]
        if (i % 2 == 0) drawCircle(c, 5.5f, Offset(x, y)) else { drawCircle(Color(0xFFFFE27A).copy(alpha = .25f * pisca(t, i)), 11f, Offset(x, y)); drawCircle(Color(0xFFFFE9A0).copy(alpha = pisca(t, i)), 3.2f, Offset(x, y)) }
    }
    val e = Offset(cx, 368f)
    drawCircle(Color(0xFFFFD84A).copy(alpha = .20f + .12f * pisca(t, 3)), 30f, e)
    estrela(e, 17f, Color(0xFFFFD84A))
    fun presente(x: Float, y: Float, w: Float, h: Float, c: Color, f: Color) {
        drawRoundRect(c, Offset(x, y - h), Size(w, h), CornerRadius(3f)); drawRect(f, Offset(x + w / 2 - 3f, y - h), Size(6f, h)); drawRect(f, Offset(x, y - h * .62f), Size(w, 5f))
        drawCircle(f, 5f, Offset(x + w / 2 - 6f, y - h - 3f), style = Stroke(3f)); drawCircle(f, 5f, Offset(x + w / 2 + 6f, y - h - 3f), style = Stroke(3f))
    }
    presente(1466f, 708f, 42f, 34f, Color(0xFF3F7FD8), Color(0xFFF2C94C)); presente(1546f, 706f, 38f, 42f, Color(0xFFE0453A), Color(0xFFF4EBC8)); presente(1510f, 714f, 34f, 24f, Color(0xFF9C5BD6), Color(0xFFF4EBC8))
}

/** Fogos na janela. */
private fun DrawScope.fogos(t: Float, cores: List<Color> = FESTIVAS) {
    clipRect(130f, 130f, 400f, 430f) {
        for (k in 0 until 4) {
            val ciclo = (t + k * .62f) / 2.4f; val n = ciclo.toInt(); val p = ciclo - n
            val x = 165f + ((n * 83 + k * 71) % 200); val y = 170f + ((n * 47 + k * 59) % 140); val c = cores[(n + k) % cores.size]
            if (p < .3f) drawLine(Color(0xFFFFE9A0), Offset(x, 430f - (430f - y) * p / .3f), Offset(x, 446f - (430f - y) * p / .3f), 3f, StrokeCap.Round)
            else {
                val q = (p - .3f) / .7f; val r = 62f * (1f - (1f - q) * (1f - q)); val a = 1f - q
                drawCircle(c.copy(alpha = .20f * a), r * 1.1f, Offset(x, y))
                for (i in 0 until 14) { val g = i * 2f * PI.toFloat() / 14; val d = Offset(cos(g), sin(g)); drawLine(c.copy(alpha = a), Offset(x, y) + d * (r * .6f) + Offset(0f, q * 14f), Offset(x, y) + d * r + Offset(0f, q * 20f), 3.4f, StrokeCap.Round) }
            }
        }
    }
    drawLine(Color(0xFF3B3157), Offset(265f, 130f), Offset(265f, 430f), 8f); drawLine(Color(0xFF3B3157), Offset(130f, 280f), Offset(400f, 280f), 8f)
}

fun DrawScope.mesa() {
    drawOval(Color.Black.copy(alpha = .3f), Offset(1466f, 690f), Size(122f, 18f))
    drawRect(Color(0xFF5A3A28), Offset(1520f, 610f), Size(12f, 88f)); drawOval(Color(0xFF5A3A28), Offset(1494f, 688f), Size(64f, 14f))
    drawRoundRect(Color(0xFF7A5038), Offset(1462f, 598f), Size(130f, 14f), CornerRadius(7f))
}

/** Pipoca e milho da festa junina. */
private fun DrawScope.quitutes() {
    for (i in 0 until 9) drawCircle(Color(0xFFFFF3D0), 8f, Offset(1484f + i % 5 * 10f, 564f - i / 5 * 9f + i % 2 * 3f))
    drawPath(Path().apply { moveTo(1476f, 566f); lineTo(1532f, 566f); lineTo(1525f, 599f); lineTo(1483f, 599f); close() }, Color(0xFFE0453A))
    for (i in 0 until 3) drawLine(Color(0xFFF4EBC8), Offset(1489f + i * 15f, 567f), Offset(1490f + i * 13f, 598f), 5f)
    for (i in 0 until 2) {
        val y = 590f - i * 15f; drawRoundRect(Color(0xFFF2C230), Offset(1541f + i * 4f, y - 7f), Size(42f, 14f), CornerRadius(7f))
        drawOval(Color(0xFF5FA84A), Offset(1536f + i * 4f, y - 7f), Size(22f, 14f))
        for (k in 0 until 4) drawCircle(Color(0xFFD9A21E), 1.6f, Offset(1563f + i * 4f + k * 5f, y - 2f + k % 2 * 4f))
    }
}

private fun DrawScope.lanterna(x: Float, y: Float, i: Int, t: Float) {
    val b = y + sin(t + i) * 4f; val c = FESTIVAS[i]
    drawCircle(Color(0xFFFFC74A).copy(alpha = .14f + .08f * pisca(t, i)), 52f, Offset(x, b))
    drawPath(Path().apply { moveTo(x, b - 40f); lineTo(x + 30f, b - 6f); lineTo(x + 12f, b + 32f); lineTo(x - 12f, b + 32f); lineTo(x - 30f, b - 6f); close() }, c)
    drawPath(Path().apply { moveTo(x, b - 40f); lineTo(x + 11f, b - 6f); lineTo(x + 5f, b + 32f); lineTo(x - 5f, b + 32f); lineTo(x - 11f, b - 6f); close() }, Color(0xFFFFE9A0).copy(alpha = .55f))
    drawRect(Color(0xFFFFC74A), Offset(x - 8f, b + 32f), Size(16f, 6f))
}

/** Chapéu da data, visto de costas. c = centro da cabeça, r = raio. */
fun DrawScope.chapeu(festa: Festa, c: Offset, r: Float, t: Float, ela: Boolean = false) {
    fun o(x: Float, y: Float) = c + Offset(x * r, y * r)
    when (festa.tipo) {
        Festa.Tipo.NATAL -> {
            drawPath(Path().apply {
                val a = o(-.92f, -.45f); moveTo(a.x, a.y); val p1 = o(-.7f, -1.35f); val p2 = o(.1f, -1.75f); val p3 = o(.75f, -1.45f); cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
                val q1 = o(1.15f, -1.2f); val q2 = o(1.2f, -.9f); val q3 = o(1.16f, -.62f); cubicTo(q1.x, q1.y, q2.x, q2.y, q3.x, q3.y)
                val s1 = o(.98f, -.95f); val s2 = o(.92f, -.45f); quadraticTo(s1.x, s1.y, s2.x, s2.y); close()
            }, Color(0xFFD0322C))
            drawCircle(Color(0xFFF7F3EC), r * .17f, o(1.17f, -.55f + .02f * sin(t * 2f)))
            drawRoundRect(Color(0xFFF7F3EC), o(-1.05f, -.62f), Size(2.1f * r, .32f * r), CornerRadius(.16f * r))
        }
        Festa.Tipo.JUNINA -> {
            drawOval(Color(0xFFB98A3E), o(-1.6f, -.72f), Size(3.2f * r, .62f * r)); drawOval(Color(0xFFD9AE5C), o(-1.6f, -.78f), Size(3.2f * r, .56f * r))
            drawRoundRect(Color(0xFFE3BC6C), o(-.82f, -1.42f), Size(1.64f * r, .95f * r), CornerRadius(.45f * r)); drawRect(Color(0xFFC0392F), o(-.82f, -.74f), Size(1.64f * r, .17f * r))
        }
        Festa.Tipo.CARNAVAL -> { // plumas
            for (k in 0 until 9) {
                val g = -64f + k * 16f + sin(t * 2f + k) * 2f
                rotate(g, c) { drawOval(FESTIVAS[k % 5], o(-.17f, -1.95f + kotlin.math.abs(k - 4) * .07f), Size(.34f * r, 1.1f * r)); drawLine(Color.White.copy(alpha = .4f), o(0f, -1.8f), o(0f, -1f), 2f) }
            }
            drawRoundRect(Color(0xFFF2B632), o(-1.03f, -.72f), Size(2.06f * r, .26f * r), CornerRadius(.13f * r))
            for (k in 0 until 7) drawCircle(if (k % 2 == 0) Color(0xFFE0453A) else Color(0xFF3FB5B0), r * .075f, o(-.84f + k * .28f, -.59f))
        }
        Festa.Tipo.MULHER, Festa.Tipo.MAES -> if (ela) { val f = o(.72f, -.5f); flor(f.x, f.y, r * .30f, Color(0xFFE8518A), Color(0xFFFFE27A)) }
        Festa.Tipo.NENHUMA -> if (festa.estacao == Estacao.INVERNO) { // gorro de lã
            val cor = if (ela) Color(0xFFD9698E) else Color(0xFF3F6FB8)
            drawArc(cor, 180f, 180f, true, o(-1.04f, -1.16f), Size(2.08f * r, 1.7f * r)); drawRoundRect(cor.copy(red = cor.red * .8f, green = cor.green * .8f, blue = cor.blue * .8f), o(-1.08f, -.46f), Size(2.16f * r, .34f * r), CornerRadius(.12f * r))
            for (k in 0 until 9) drawLine(Color.White.copy(alpha = .16f), o(-.92f + k * .23f, -.42f), o(-.92f + k * .23f, -.17f), 2.5f)
            drawCircle(Color(0xFFF4EEE2), r * .2f, o(0f, -1.2f))
        }
        else -> Unit
    }
}

private fun DrawScope.estrela(c: Offset, r: Float, cor: Color) = drawPath(Path().apply {
    for (k in 0 until 10) { val a = -PI.toFloat() / 2 + k * PI.toFloat() / 5; val q = c + Offset(cos(a), sin(a)) * (if (k % 2 == 0) r else r * .44f); if (k == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }; close()
}, cor)

fun DrawScope.flor(x: Float, y: Float, r: Float, cor: Color, miolo: Color) {
    for (k in 0 until 6) { val a = k * PI.toFloat() / 3; drawCircle(cor, r * .46f, Offset(x + cos(a) * r * .58f, y + sin(a) * r * .58f)) }
    drawCircle(miolo, r * .36f, Offset(x, y))
}

fun DrawScope.coracao(x: Float, y: Float, r: Float, cor: Color) = drawPath(Path().apply {
    moveTo(x, y + r * .9f); cubicTo(x - r * 1.5f, y - r * .1f, x - r * .8f, y - r * 1.1f, x, y - r * .35f); cubicTo(x + r * .8f, y - r * 1.1f, x + r * 1.5f, y - r * .1f, x, y + r * .9f); close()
}, cor)

private fun DrawScope.coracoesSubindo(t: Float) { for (i in 0 until 9) {
    val p = ((t * .07f + i * .137f) % 1f); val x = 1440f + (i * 67f) % 145f + sin(t + i) * 10f
    coracao(x, 560f - p * 300f, 6f + i % 3 * 3f, Color(0xFFE8518A).copy(alpha = .75f * sin(p * PI.toFloat())))
} }

/** Vaso de flores sobre a mesinha. */
fun DrawScope.flores(x: Float, y: Float, t: Float) {
    val cores = listOf(Color(0xFFE8518A), Color(0xFFF7F3EC), Color(0xFFB07BE0), Color(0xFFE0453A), Color(0xFFF2B632), Color(0xFFE86FB0), Color(0xFFB07BE0))
    for ((i, d) in listOf(-46f to -96f, -26f to -126f, 0f to -108f, 26f to -130f, 46f to -98f, -12f to -148f, 14f to -80f).withIndex()) {
        val v = sin(t * .9f + i) * 2f; val f = Offset(x + d.first + v, y + d.second)
        drawPath(Path().apply { moveTo(x + d.first * .15f, y - 44f); quadraticTo(x + d.first * .3f, y - 80f, f.x, f.y) }, Color(0xFF2F8A52), style = Stroke(3.5f))
        flor(f.x, f.y, 18f, cores[i], Color(0xFFFFE27A))
    }
    drawPath(Path().apply { moveTo(x - 24f, y - 54f); lineTo(x + 24f, y - 54f); cubicTo(x + 30f, y - 20f, x + 20f, y - 6f, x + 15f, y); lineTo(x - 15f, y); cubicTo(x - 20f, y - 6f, x - 30f, y - 20f, x - 24f, y - 54f); close() }, Color(0xFF7FB8E8))
    drawRect(Color(0xFFF7F3EC), Offset(x - 26f, y - 38f), Size(52f, 6f))
}

private fun DrawScope.serpentinas(t: Float) { for (i in 0 until 9) {
    val x = 30f + i * 192f; val n = 5 + i % 3; val c = FESTIVAS[i % 5]
    drawPath(Path().apply { moveTo(x, -4f); for (k in 0 until n) { val y = -4f + k * 16f; val l = if (k % 2 == 0) 13f else -13f; quadraticTo(x + l + sin(t * 1.5f + k + i) * 3f, y + 8f, x, y + 16f) } }, c, style = Stroke(5f, cap = StrokeCap.Round))
} }

/** Máscara e pandeiro do Carnaval. */
private fun DrawScope.fantasia(t: Float) {
    val p = Offset(1496f, 560f); val g = sin(t * 5f) * 5f
    rotate(g, p) {
        drawCircle(Color(0xFFB9743A), 37f, p); drawCircle(Color(0xFFF7E9CF), 30f, p)
        for (k in 0 until 8) { val a = k * PI.toFloat() / 4 + .4f; drawCircle(Color(0xFFF2C94C), 6f, p + Offset(cos(a), sin(a)) * 34f); drawCircle(Color(0xFF8A6450), 2f, p + Offset(cos(a), sin(a)) * 34f) }
    }
    val m = Offset(1550f, 480f)
    drawLine(Color(0xFFF2C94C), m + Offset(30f, 8f), Offset(1566f, 596f), 5f, StrokeCap.Round)
    for (k in 0 until 5) rotate(-36f + k * 18f + sin(t * 2f + k) * 2f, m) { drawOval(FESTIVAS[(k + 1) % 5], m + Offset(-8f, -66f), Size(16f, 54f)) }
    drawPath(Path().apply {
        moveTo(m.x, m.y - 12f); cubicTo(m.x + 20f, m.y - 26f, m.x + 44f, m.y - 24f, m.x + 48f, m.y - 14f); cubicTo(m.x + 46f, m.y + 18f, m.x + 14f, m.y + 24f, m.x, m.y + 6f)
        cubicTo(m.x - 14f, m.y + 24f, m.x - 46f, m.y + 18f, m.x - 48f, m.y - 14f); cubicTo(m.x - 44f, m.y - 24f, m.x - 20f, m.y - 26f, m.x, m.y - 12f); close()
    }, Color(0xFF8E4BC9))
    for (l in listOf(-1f, 1f)) drawOval(Color(0xFF17142A), Offset(m.x + l * 23f - 11f, m.y - 9f), Size(22f, 14f))
    estrela(m + Offset(0f, -12f), 8f, Color(0xFFFFD84A))
}

/** Mastro com bandeira (112 x 78) balançando em fatias. */
private fun DrawScope.mastro(t: Float, bandeira: DrawScope.() -> Unit) {
    drawOval(Color.Black.copy(alpha = .3f), Offset(1444f, 690f), Size(74f, 16f)); drawRoundRect(Color(0xFF5A3A28), Offset(1456f, 684f), Size(50f, 14f), CornerRadius(5f))
    drawLine(Color(0xFFD8C08A), Offset(1481f, 336f), Offset(1481f, 688f), 6f, StrokeCap.Round); drawCircle(Color(0xFFF2C94C), 7f, Offset(1481f, 332f))
    for (k in 0 until 16) {
        val x = k * 7f; val dy = sin(t * 2.4f - k * .42f) * 5f * (k / 16f)
        translate(1484f, 346f + dy) { clipRect(x, 0f, x + 7.4f, 78f) { bandeira(); drawRect(Color.Black.copy(alpha = .10f * (1f + cos(t * 2.4f - k * .42f)) / 2f), Offset(x, 0f), Size(7.4f, 78f)) } }
    }
}

private fun DrawScope.bandeiraBrasil() {
    drawRect(Color(0xFF159447), Offset.Zero, Size(112f, 78f))
    drawPath(Path().apply { moveTo(56f, 7f); lineTo(103f, 39f); lineTo(56f, 71f); lineTo(9f, 39f); close() }, Color(0xFFFFD500))
    drawCircle(Color(0xFF1E3F92), 18.5f, Offset(56f, 39f))
    drawArc(Color.White, 218f, 100f, false, Offset(33f, 33f), Size(50f, 50f), style = Stroke(3.6f))
    for ((x, y) in listOf(47f to 43f, 52f to 49f, 58f to 45f, 63f to 51f, 66f to 44f, 55f to 53f, 61f to 28f, 46f to 48f)) drawCircle(Color.White, 1.1f, Offset(x, y))
}

/** Bandeira de Minas, nascida da Inconfidência de Tiradentes. */
private fun DrawScope.bandeiraMinas() {
    drawRect(Color(0xFFF7F4EC), Offset.Zero, Size(112f, 78f))
    drawPath(Path().apply { moveTo(56f, 14f); lineTo(82f, 60f); lineTo(30f, 60f); close() }, Color(0xFFD0322C))
}

private fun DrawScope.vela(x: Float, y: Float, h: Float, t: Float) {
    drawRoundRect(Color(0xFFF7F1DF), Offset(x - 5f, y - h), Size(10f, h), CornerRadius(3f))
    val c = Offset(x + sin(t * 6f + x) * 1.2f, y - h - 8f); drawCircle(Color(0xFFFFC74A).copy(alpha = .22f), 18f, c); drawOval(Color(0xFFFFD84A), c - Offset(3.5f, 7f), Size(7f, 14f))
}

/** Tapete colorido de flores, tradição de Corpus Christi. */
private fun DrawScope.tapeteDeFlores() {
    val c = Offset(850f, 795f)
    for (i in 0 until 40) { val a = i * 2f * PI.toFloat() / 40; flor(c.x + cos(a) * 556f, c.y + sin(a) * 82f, 13f, FESTIVAS[i % 5], Color(0xFFFFF3C4)) }
}

private fun DrawScope.calice(t: Float) {
    val x = 1527f; val ouro = Color(0xFFE2B23C)
    brilhoSanto(Offset(x, 495f), .42f + .10f * pisca(t, 1))
    for (k in 0 until 12) { val a = k * PI.toFloat() / 6; drawLine(Color(0xFFFFE27A).copy(alpha = .5f), Offset(x + cos(a) * 30f, 490f + sin(a) * 30f), Offset(x + cos(a) * 44f, 490f + sin(a) * 44f), 3f, StrokeCap.Round) }
    drawCircle(Color(0xFFFBF7EA), 23f, Offset(x, 490f)); drawLine(ouro, Offset(x, 478f), Offset(x, 502f), 3f); drawLine(ouro, Offset(x - 8f, 486f), Offset(x + 8f, 486f), 3f)
    drawPath(Path().apply { moveTo(x - 27f, 512f); lineTo(x + 27f, 512f); cubicTo(x + 26f, 546f, x + 10f, 552f, x + 5f, 556f); lineTo(x + 5f, 580f); lineTo(x + 21f, 597f); lineTo(x - 21f, 597f); lineTo(x - 5f, 580f); lineTo(x - 5f, 556f); cubicTo(x - 10f, 552f, x - 26f, 546f, x - 27f, 512f); close() }, ouro)
    drawCircle(Color(0xFFC0392F), 5f, Offset(x, 566f)); drawRect(Color.White.copy(alpha = .3f), Offset(x - 18f, 516f), Size(5f, 20f))
    vela(1480f, 598f, 44f, t); vela(1574f, 598f, 44f, t)
}

/** Imagem da Padroeira: manto azul bordado, coroa dourada, velas e flores. */
private fun DrawScope.padroeira(t: Float) {
    val x = 1527f; val ouro = Color(0xFFF2C94C)
    brilhoSanto(Offset(x, 505f), .42f + .10f * pisca(t, 2))
    drawRoundRect(ouro, Offset(x - 26f, 588f), Size(52f, 11f), CornerRadius(4f))
    drawPath(Path().apply { moveTo(x, 462f); cubicTo(x + 24f, 466f, x + 30f, 520f, x + 48f, 588f); lineTo(x - 48f, 588f); cubicTo(x - 30f, 520f, x - 24f, 466f, x, 462f); close() }, Color(0xFF1F3F9C))
    drawPath(Path().apply { moveTo(x, 498f); cubicTo(x + 10f, 520f, x + 14f, 560f, x + 17f, 588f); lineTo(x - 17f, 588f); cubicTo(x - 14f, 560f, x - 10f, 520f, x, 498f); close() }, Color(0xFFA6453A))
    drawPath(Path().apply { moveTo(x + 24f, 500f); quadraticTo(x + 32f, 540f, x + 44f, 584f); lineTo(x - 44f, 584f); quadraticTo(x - 32f, 540f, x - 24f, 500f) }, ouro, style = Stroke(2.5f))
    for ((dx, y) in listOf(-26f to 548f, 26f to 548f, -34f to 572f, 34f to 572f, -20f to 522f, 20f to 522f)) drawCircle(ouro, 2.6f, Offset(x + dx, y))
    drawOval(Color(0xFF6B4030), Offset(x - 10f, 470f), Size(20f, 26f)) // rosto
    drawOval(Color(0xFF6B4030), Offset(x - 6f, 516f), Size(12f, 18f)) // mãos postas
    drawPath(Path().apply { moveTo(x - 15f, 468f); lineTo(x - 19f, 446f); lineTo(x - 8f, 455f); lineTo(x, 440f); lineTo(x + 8f, 455f); lineTo(x + 19f, 446f); lineTo(x + 15f, 468f); close() }, ouro)
    drawLine(ouro, Offset(x, 442f), Offset(x, 426f), 3f); drawLine(ouro, Offset(x - 5f, 432f), Offset(x + 5f, 432f), 3f)
    vela(1474f, 598f, 36f, t); vela(1580f, 598f, 36f, t)
    for ((i, fx) in listOf(1489f, 1500f, 1556f, 1567f).withIndex()) flor(fx, 590f, 9f, if (i % 2 == 0) Color(0xFFF7F3EC) else Color(0xFFE86FB0), Color(0xFFFFE27A))
}

private fun DrawScope.brilhoSanto(c: Offset, forca: Float) =
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE9A0).copy(alpha = forca), Color.Transparent), c, 125f), 125f, c)
