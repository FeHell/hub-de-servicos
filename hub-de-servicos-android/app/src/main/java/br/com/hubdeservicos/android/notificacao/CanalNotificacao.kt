package br.com.hubdeservicos.android.notificacao

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import br.com.hubdeservicos.android.R

internal object CanalNotificacao {
    fun criar(contexto: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val canal = NotificationChannel(
            contexto.getString(R.string.notificacao_canal_id),
            contexto.getString(R.string.notificacao_canal_nome),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = contexto.getString(R.string.notificacao_canal_descricao)
        }
        contexto.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }
}
