package br.com.hubdeservicos.android

import android.app.Application
import br.com.hubdeservicos.android.auth.SessaoApp
import br.com.hubdeservicos.android.auth.ApiAutenticacao
import br.com.hubdeservicos.android.auth.SessaoKeystore
import br.com.hubdeservicos.android.notificacao.CanalNotificacao
import br.com.hubdeservicos.android.ui.AutenticacaoModel
import com.google.firebase.messaging.FirebaseMessaging

class HubApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CanalNotificacao.criar(this)
    }

    val autenticacao by lazy {
        val origem = BuildConfig.API_ORIGEM.trimEnd('/')
        val api = ApiAutenticacao(origem)
        AutenticacaoModel(SessaoApp(api, SessaoKeystore(this, origem)), api, api, api, api) { receberToken ->
            FirebaseMessaging.getInstance().token.addOnSuccessListener(receberToken)
        }
    }
}
