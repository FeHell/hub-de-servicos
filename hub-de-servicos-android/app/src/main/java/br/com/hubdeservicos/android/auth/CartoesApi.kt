package br.com.hubdeservicos.android.auth

import br.com.hubdeservicos.android.rede.comConexaoHttp
import java.net.URLEncoder
import org.json.JSONObject

data class ConfiguracaoTokenizacao(val publicKey: String, val ambiente: String)
data class CartaoSeguro(val id: String, val bandeira: String, val ultimosQuatro: String)

interface CartoesApi {
    fun configuracaoCartoes(acesso: String): ConfiguracaoTokenizacao
    fun listarCartoes(acesso: String): List<CartaoSeguro>
    fun adicionarCartao(acesso: String, token: String): List<CartaoSeguro>
}

internal fun tokenizarCartaoPagarme(publicKey: String, numero: String, titular: String, validade: String, cvv: String): String {
    val url = "https://api.pagar.me/core/v5/tokens?appId=${URLEncoder.encode(publicKey, "UTF-8")}"
    val payload = JSONObject().put("type", "card").put("card", JSONObject()
        .put("number", numero.filter(Char::isDigit)).put("holder_name", titular)
        .put("exp_month", validade.substringBefore('/').toInt())
        .put("exp_year", validade.substringAfter('/').let { if (it.length == 2) "20$it" else it }.toInt())
        .put("cvv", cvv))
    return comConexaoHttp(url, 15_000) { connection ->
        connection.requestMethod = "POST"
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.doOutput = true
        val bytes = payload.toString().toByteArray(Charsets.UTF_8)
        connection.setFixedLengthStreamingMode(bytes.size)
        connection.outputStream.use { it.write(bytes) }
        if (connection.responseCode !in 200..299) throw java.io.IOException("Tokenização recusada")
        JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }).getString("id")
    }
}
