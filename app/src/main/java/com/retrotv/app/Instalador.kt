package com.retrotv.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log

/** Recebe a resposta do instalador do Android (confirmar, deu certo, deu erro). */
class Instalador : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = respostaInstalador(c, i)
}

/** Confirmar, deu certo ou deu erro. Chamada pela tela do app (MainActivity) ou pelo Instalador. */
fun respostaInstalador(c: Context, i: Intent) {
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            // o Android pede a confirmação da pessoa: abre a tela "Instalar"
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION") val confirmar = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                runCatching { c.startActivity(confirmar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { Atualizacao.erro = Atualizacao.AJUDA_LIBERAR }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> Atualizacao.erro = "Instalação cancelada. Aperte Instalar agora para tentar de novo."
            else -> {
                val msg = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.w("RetroTV", "instalação falhou: $msg")
                Atualizacao.erro = "A TV não deixou instalar ($msg). " + Atualizacao.AJUDA_LIBERAR
            }
        }
    }

/** Depois de atualizar, o Android fecha o app: aqui ele abre de novo, já na versão nova. */
class Atualizado : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        runCatching { c.startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("atualizado", true)) }
    }
}
