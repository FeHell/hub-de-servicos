package br.com.hubdeservicos.android.auth

import br.com.hubdeservicos.android.rede.comConexaoHttp
import org.json.JSONObject

data class ConfiguracaoTokenizacao(val publicKey: String, val ambiente: String)
data class CartaoSeguro(val id: String, val bandeira: String, val ultimosQuatro: String)

interface CartoesApi {
    fun configuracaoCartoes(acesso: String): ConfiguracaoTokenizacao
    fun listarCartoes(acesso: String): List<CartaoSeguro>
    fun adicionarCartao(acesso: String, numero: String, titular: String, documento: String,
                        validade: String, cvv: String, label: String): List<CartaoSeguro>
    fun excluirCartao(acesso: String, idCartao: String): List<CartaoSeguro>
}
