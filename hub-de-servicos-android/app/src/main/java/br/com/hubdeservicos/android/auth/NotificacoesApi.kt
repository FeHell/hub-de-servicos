package br.com.hubdeservicos.android.auth

import org.json.JSONObject

data class NotificacaoPush(
    val id: String,
    val idDisparo: String?,
    val titulo: String,
    val conteudo: String,
    val criadaEm: String,
    val lidaEm: String?
) {
    companion object {
        internal fun de(json: JSONObject) = NotificacaoPush(
            json.getString("id"),
            if (json.isNull("idDisparo")) null else json.getString("idDisparo"),
            json.getString("titulo"),
            json.getString("conteudo"),
            json.getString("criadaEm"),
            json.optString("lidaEm").takeUnless { json.isNull("lidaEm") || it.isBlank() }
        )
    }
}

data class PaginaNotificacoes(val itens: List<NotificacaoPush>, val total: Int)

data class ResultadoCaixaNotificacoes(val itens: List<NotificacaoPush>, val falhaMarcarLeitura: Boolean)

interface NotificacoesApi {
    fun listarNotificacoes(acesso: String, pagina: Int, tamanho: Int): PaginaNotificacoes
    fun marcarNotificacaoLida(acesso: String, idNotificacao: String): NotificacaoPush
}
