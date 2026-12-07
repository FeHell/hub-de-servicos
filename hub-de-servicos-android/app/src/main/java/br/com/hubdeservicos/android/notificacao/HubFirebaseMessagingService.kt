package br.com.hubdeservicos.android.notificacao

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import br.com.hubdeservicos.android.HubApplication
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.ui.MainActivity
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class HubFirebaseMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        (application as? HubApplication)?.autenticacao?.tokenPushAtualizado(token)
    }

    override fun onMessageReceived(mensagem: RemoteMessage) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return

        CanalNotificacao.criar(this)
        val titulo = mensagem.notification?.title ?: mensagem.data["titulo"] ?: getString(R.string.app_name)
        val texto = mensagem.notification?.body ?: mensagem.data["conteudo"] ?: return
        val abrirApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notificacao = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, getString(R.string.notificacao_canal_id))
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }.setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(Notification.BigTextStyle().bigText(texto))
            .setContentIntent(abrirApp)
            .setAutoCancel(true)
            .build()

        getSystemService(NotificationManager::class.java).notify(
            (System.currentTimeMillis() and 0x7fffffff).toInt(), notificacao
        )
    }
}
