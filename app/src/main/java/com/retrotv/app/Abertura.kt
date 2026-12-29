package com.retrotv.app

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val FIM = 3.1f

/** Abertura do app: a TV de tubo liga, chia e mostra a marca. Dura 3 s; a lista já carrega por trás. */
@Composable
fun Abertura(aoTerminar: () -> Unit) {
    val ctx = LocalContext.current
    var t by remember { mutableFloatStateOf(0f) }
    val som = remember {
        runCatching {
            MediaPlayer.create(ctx, R.raw.abertura, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(), 0)
                ?.apply { setVolume(.6f, .6f) }
        }.getOrNull()
    }
    DisposableEffect(Unit) { onDispose { runCatching { som?.release() } } }
    LaunchedEffect(Unit) {
        // passo limitado: se a TV engasgar carregando a lista, a animação espera em vez de pular
        repeat(3) { withFrameNanos { } }
        var antes = withFrameNanos { it }
        runCatching { som?.start() }
        while (t < FIM) withFrameNanos { agora -> t += min((agora - antes) / 1e9f, .05f); antes = agora }
        aoTerminar()
    }
    val medidor = rememberTextMeasurer()
    val marca = remember { medidor.measure("Retro TV", TextStyle(color = Claro, fontSize = 64.sp, fontWeight = FontWeight.Black)) }
    fun parte(de: Float, ate: Float) = ((t - de) / (ate - de)).coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - parte(2.7f, FIM) }.background(Color(0xFF050408))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height; val u = w / 960f
            // 1) ponto vira risco; 2) risco abre na vertical
            val risco = parte(.05f, .35f).pow(2); val abre = 1f - (1f - parte(.4f, .85f)).pow(3)
            val lado = max(w * risco, 6f * u); val alto = max(h * abre, 4f * u)
            clipRect((w - lado) / 2, (h - alto) / 2, (w + lado) / 2, (h + alto) / 2) {
                drawRect(Brush.radialGradient(listOf(Color(0xFF2C2550), Color(0xFF14111F), Color(0xFF08070C)), center, w * .62f))
                val chiado = 1f - parte(.75f, 1.15f)
                if (abre > 0f && chiado > 0f) { // chuvisco de TV sem canal
                    val r = Random((t * 30).toInt()); val c = 10f * u
                    repeat(420) { drawRect(Color.White.copy(alpha = r.nextFloat() * .55f * chiado), Offset(r.nextFloat() * w, r.nextInt((h / c).toInt()) * c), Size(c * (.6f + r.nextFloat() * 2.4f), c * .5f)) }
                }
                // 3) as quatro bolinhas entram voando e formam o símbolo
                val r = 17f * u; val cx = w / 2 - marca.size.width / 2f - 14f * u; val cy = h / 2
                listOf(Offset(1f, 0f) to Vermelho, Offset(0f, 1f) to Amarelo, Offset(0f, -1f) to Azul, Offset(-1f, 0f) to Verde).forEachIndexed { i, (d, cor) ->
                    val p = parte(.95f + i * .13f, 1.3f + i * .13f)
                    if (p > 0f) {
                        val f = 1f - (1f - p).pow(3); val salto = 1f + .35f * sin(p * Math.PI.toFloat())
                        val longe = Offset(d.x * w * .5f, d.y * h * .5f) * (1f - f)
                        val o = Offset(cx, cy) + d * (r * 1.75f) + longe
                        drawCircle(cor.copy(alpha = .22f * f), r * 2.1f, o); drawCircle(cor, r * salto, o)
                    }
                }
                // 4) o nome aparece da esquerda para a direita
                val nome = parte(1.45f, 1.85f)
                if (nome > 0f) {
                    val x = cx + 58f * u; val y = cy - marca.size.height / 2f
                    clipRect(x, 0f, x + marca.size.width * nome + 2f, h) { drawText(marca, topLeft = Offset(x, y)) }
                }
                // linhas do tubo
                var y = 0f; while (y < h) { drawRect(Color.Black.copy(alpha = .16f), Offset(0f, y), Size(w, 2f * u)); y += 5f * u }
                val clarao = (1f - parte(.4f, .8f)) * .5f
                if (clarao > 0f) drawRect(Color.White.copy(alpha = clarao))
            }
            if (t < .5f) drawRoundRect(Color(0xFFBFD4FF).copy(alpha = .25f), Offset((w - lado) / 2, h / 2 - 9f * u), Size(lado, 18f * u), CornerRadius(9f * u))
        }
    }
}
