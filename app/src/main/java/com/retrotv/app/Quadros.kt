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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

private const val QW = 152f
private const val QH = 108f

/** Um quadrinho na parede para cada plataforma do app (desenhos próprios); plataforma nova ganha o dela sozinha. */
fun DrawScope.quadrosPlataformas(escrever: DrawScope.(Offset, String) -> Unit) = Plataforma.entries.forEachIndexed { i, p ->
    translate(492f + (i % 3) * (QW + 22f), 100f + (i / 3) * (QH + 22f)) {
        drawRoundRect(Color.Black.copy(alpha = .28f), Offset(5f, 7f), Size(QW, QH), CornerRadius(6f))
        drawRoundRect(Color(0xFF6B4A3A), Offset.Zero, Size(QW, QH), CornerRadius(6f))
        drawRoundRect(Color(0xFF8A6450), Offset(1.5f, 1.5f), Size(QW - 3f, QH - 3f), CornerRadius(5f), style = Stroke(3f))
        val cor = Color(p.cor)
        drawRect(Brush.verticalGradient(listOf(cor.copy(alpha = .95f), Color(0xFF1C1826)), 0f, QH * 1.5f), Offset(7f, 7f), Size(QW - 14f, QH - 14f))
        translate(QW / 2, if (p == Plataforma.ARCADE) 44f else 47f) { if (p == Plataforma.ARCADE) scale(.86f, .86f, Offset.Zero) { aparelho(p) } else aparelho(p) }
        escrever(Offset(QW / 2, QH - 19f), p.nome)
        drawPath(Path().apply { moveTo(7f, 7f); lineTo(64f, 7f); lineTo(24f, QH - 7f); lineTo(7f, QH - 7f); close() }, Color.White.copy(alpha = .06f)) // vidro
    }
}

private fun DrawScope.caixa(c: Color, x: Float, y: Float, w: Float, h: Float, r: Float = 2f) = drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(r))
private fun DrawScope.bola(c: Color, x: Float, y: Float, r: Float) = drawCircle(c, r, Offset(x, y))
private fun DrawScope.cruz(c: Color, x: Float, y: Float, t: Float) { caixa(c, x - t, y - t / 3, t * 2, t * 2 / 3, 1.5f); caixa(c, x - t / 3, y - t, t * 2 / 3, t * 2, 1.5f) }

/** Desenho de cada videogame, centrado em (0,0), com uns 110 x 60. */
private fun DrawScope.aparelho(p: Plataforma) {
    val preto = Color(0xFF1A181F); val cinza = Color(0xFFD5D2DA); val medio = Color(0xFF8F8A99)
    when (p) {
        Plataforma.NES -> { // controle retangular com dois botões vermelhos
            caixa(cinza, -54f, -24f, 108f, 48f, 4f); caixa(preto, -49f, -14f, 98f, 32f, 3f)
            cruz(cinza, -33f, 2f, 10f)
            caixa(medio, -17f, -8f, 28f, 5f); caixa(medio, -17f, 11f, 28f, 4f); caixa(cinza, -17f, 0f, 28f, 8f)
            caixa(preto, -13f, 2.5f, 8f, 3f); caixa(preto, -1f, 2.5f, 8f, 3f)
            for (x in listOf(22f, 38f)) { caixa(cinza, x - 7f, -4f, 14f, 14f); bola(Color(0xFFD0282E), x, 3f, 5.5f) }
        }
        Plataforma.SNES -> { // controle arredondado com quatro botões coloridos
            caixa(medio, -44f, -27f, 28f, 10f, 5f); caixa(medio, 16f, -27f, 28f, 10f, 5f)
            caixa(cinza, -34f, -21f, 68f, 36f, 8f); bola(cinza, -33f, 0f, 24f); bola(cinza, 33f, 0f, 24f)
            bola(Color(0xFFB9B4C2), 33f, 0f, 18f); cruz(preto, -33f, 0f, 11f)
            rotate(-35f, Offset(-7f, 4f)) { caixa(medio, -12f, 2f, 10f, 4f) }; rotate(-35f, Offset(7f, 4f)) { caixa(medio, 2f, 2f, 10f, 4f) }
            bola(Color(0xFF3F6FD8), 33f, -10f, 5f); bola(Color(0xFFD8343A), 43f, 0f, 5f); bola(Color(0xFFF2C230), 33f, 10f, 5f); bola(Color(0xFF2FA35A), 23f, 0f, 5f)
        }
        Plataforma.GBA -> { // portátil deitado, com um joguinho na tela
            val roxo = Color(0xFF6B5FC4)
            caixa(Color(0xFF4F459C), -50f, -27f, 26f, 10f, 5f); caixa(Color(0xFF4F459C), 24f, -27f, 26f, 10f, 5f)
            caixa(roxo, -56f, -23f, 112f, 48f, 17f); caixa(preto, -30f, -19f, 60f, 39f, 4f)
            caixa(Color(0xFF8FD3F0), -25f, -15f, 50f, 29f, 1f); caixa(Color(0xFF3FA35A), -25f, 7f, 50f, 7f, 0f)
            caixa(Color(0xFFE0453A), -10f, -1f, 6f, 8f, 1f); caixa(Color(0xFFB9743A), 5f, -6f, 12f, 5f, 0f); bola(Color(0xFFFFD84A), 11f, -11f, 2.2f)
            cruz(preto, -42f, 0f, 8f); bola(cinza, 38f, 4f, 4.5f); bola(cinza, 47f, -4f, 4.5f)
        }
        Plataforma.MEGA -> { // controle preto curvo com três botões
            drawPath(Path().apply {
                moveTo(-34f, -24f); cubicTo(-14f, -28f, 14f, -28f, 34f, -24f); cubicTo(58f, -20f, 62f, 24f, 44f, 27f)
                cubicTo(32f, 28f, 26f, 14f, 12f, 13f); lineTo(-12f, 13f); cubicTo(-26f, 14f, -32f, 28f, -44f, 27f); cubicTo(-62f, 24f, -58f, -20f, -34f, -24f); close()
            }, preto)
            bola(Color(0xFF36323F), -33f, -1f, 15f); cruz(medio, -33f, -1f, 10f)
            caixa(cinza, 8f, -19f, 14f, 4f)
            rotate(-22f, Offset(33f, 2f)) { for (x in listOf(20f, 33f, 46f)) { bola(Color(0xFF55505F), x, 3f, 6f); bola(cinza, x, 3f, 4.2f) } }
        }
        Plataforma.PS1 -> { // controle cinza de dois cabos com os símbolos
            for (l in listOf(-1f, 1f)) rotate(l * -14f, Offset(l * 36f, 0f)) { caixa(cinza, l * 40f - 12f, -8f, 24f, 40f, 12f) }
            caixa(medio, -48f, -26f, 26f, 9f, 4f); caixa(medio, 22f, -26f, 26f, 9f, 4f)
            caixa(cinza, -34f, -18f, 68f, 28f, 6f); bola(cinza, -34f, -2f, 21f); bola(cinza, 34f, -2f, 21f)
            cruz(preto, -34f, -2f, 11f); caixa(medio, -11f, 0f, 8f, 4f); caixa(medio, 3f, 0f, 8f, 4f)
            for ((x, y) in listOf(34f to -12f, 44f to -2f, 34f to 8f, 24f to -2f)) bola(preto, x, y, 5.6f)
            val s = Stroke(1.5f)
            drawPath(Path().apply { moveTo(34f, -15.2f); lineTo(37f, -10.2f); lineTo(31f, -10.2f); close() }, Color(0xFF4FD0A0), style = s)
            drawCircle(Color(0xFFF0605A), 2.8f, Offset(44f, -2f), style = s)
            drawLine(Color(0xFF7FA8F0), Offset(31.8f, 5.8f), Offset(36.2f, 10.2f), 1.5f, StrokeCap.Round); drawLine(Color(0xFF7FA8F0), Offset(36.2f, 5.8f), Offset(31.8f, 10.2f), 1.5f, StrokeCap.Round)
            drawRect(Color(0xFFE88AC0), Offset(21.6f, -4.4f), Size(4.8f, 4.8f), style = s)
        }
        Plataforma.ARCADE -> { // máquina de fliperama
            val azul = Color(0xFF2E4A8F)
            caixa(azul, -26f, -37f, 52f, 74f, 4f); caixa(Color(0xFFFFD84A), -22f, -34f, 44f, 10f)
            for (i in 0 until 4) caixa(Color(0xFFE0453A), -17f + i * 9.5f, -31f, 6f, 4f, 1f)
            caixa(preto, -21f, -21f, 42f, 28f, 3f); caixa(Color(0xFF14264A), -18f, -18f, 36f, 22f, 1f)
            for (l in 0 until 2) for (i in 0 until 4) caixa(Color(0xFF6FE08A), -14f + i * 8f, -15f + l * 6f, 4.5f, 3.5f, 0f) // invasores
            caixa(cinza, -3f, -1f, 6f, 3f, 0f)
            drawPath(Path().apply { moveTo(-26f, 9f); lineTo(26f, 9f); lineTo(32f, 19f); lineTo(-32f, 19f); close() }, Color(0xFF3A3550))
            drawLine(cinza, Offset(-15f, 15f), Offset(-15f, 7f), 2f); bola(Color(0xFFE0453A), -15f, 6f, 3.4f)
            for ((i, c) in listOf(0xFFF2C230, 0xFF3FB56B, 0xFFE0453A).withIndex()) bola(Color(c), 2f + i * 8f, 14f, 2.8f)
            caixa(preto, -8f, 23f, 16f, 11f, 1.5f); caixa(Color(0xFFFFD84A), -1f, 26f, 2f, 5f, 0f)
        }
    }
}
