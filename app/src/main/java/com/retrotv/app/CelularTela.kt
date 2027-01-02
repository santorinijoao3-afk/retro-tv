package com.retrotv.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.delay

/** Código QR desenhado na tela (preto no branco, com margem). */
@Composable
fun CodigoQR(texto: String, lado: Int) {
    val m = remember(texto) { QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 1)) }
    Canvas(Modifier.size(lado.dp).clip(RoundedCornerShape(14.dp)).background(Color.White)) {
        val q = size.width / m.width
        for (y in 0 until m.height) for (x in 0 until m.width)
            if (m[x, y]) drawRect(Color(0xFF100E17), Offset(x * q, y * q), Size(q + .6f, q + .6f))
    }
}

/** Janela "Controle virtual": código QR, endereço e quem já entrou. */
@Composable
fun JanelaCelular(controles: List<Jogador>, fechar: () -> Unit) {
    val f = remember { FocusRequester() }
    var endereco by remember { mutableStateOf(Celular.endereco()) }
    LaunchedEffect(Unit) { while (true) { delay(3000); endereco = Celular.endereco() } }
    androidx.compose.ui.window.Dialog(fechar, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        LaunchedEffect(Unit) { delay(60); runCatching { f.requestFocus() } }
        Row(
            Modifier.widthIn(max = 860.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF1A1724)).padding(28.dp).teclasDeMenu(fechar),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val e = endereco
            if (e != null) CodigoQR(e, 250)
            else Box(Modifier.size(250.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF2A2536)), contentAlignment = Alignment.Center) {
                Text("Sem Wi-Fi", color = Amarelo, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(30.dp))
            Column(Modifier.weight(1f)) {
                Text("📱 Controle virtual", color = Claro, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(4.dp))
                Text("Use o celular como controle, sem instalar nada.", color = Apagado, fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))
                listOf(
                    "Ligue o celular no mesmo Wi-Fi da TV.",
                    "Aponte a câmera do celular para o código ao lado.",
                    "Toque no link que aparecer e deite o celular.",
                ).forEachIndexed { i, t ->
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(24.dp).background(Verde, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                            Text("${i + 1}", color = Fundo, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(t, color = Claro, fontSize = 15.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (e != null) {
                    Text("Ou digite no navegador:", color = Apagado, fontSize = 12.sp)
                    Text(e.removePrefix("http://"), color = Amarelo, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                } else Text("A TV não está conectada a uma rede Wi-Fi ou cabo.", color = Amarelo, fontSize = 14.sp)
                Spacer(Modifier.height(14.dp))
                val celulares = controles.filter { it.celular }
                if (celulares.isEmpty()) Text("Nenhum celular conectado ainda.", color = Apagado, fontSize = 13.sp)
                else Row(verticalAlignment = Alignment.CenterVertically) {
                    celulares.forEach { j ->
                        IconeJogador(j.numero, 34, celular = true)
                        Spacer(Modifier.width(4.dp))
                        Text("Jogador ${j.numero}", color = corJogador(j.numero), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(14.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Botao("Fechar", Modifier.focusRequester(f)) { fechar() }
            }
        }
    }
}
