package br.com.hubdeservicos.android.auth

import java.math.BigDecimal
import org.json.JSONObject

data class CadastroUsuario(
    val nome: String?,
    val telefone: String?,
    val pendencias: List<String>,
    val papeis: Set<PapelUsuario>,
    val remuneracao: Remuneracao,
    val municipio: Municipio?,
    val localizacaoVaga: LocalizacaoVaga? = null,
    val enderecoCobranca: EnderecoCobranca? = null,
    val documentoPagador: String? = null
) {
    override fun toString(): String = "CadastroUsuario[nome=$nome, telefone=$telefone, pendencias=$pendencias, " +
        "papeis=$papeis, remuneracao=$remuneracao, municipio=$municipio, localizacaoVaga=$localizacaoVaga, " +
        "enderecoCobranca=${if (enderecoCobranca == null) "ausente" else "informado"}, " +
        "documentoPagador=${if (documentoPagador == null) "ausente" else "[REDACTED]"}]"

    companion object {
        internal fun de(json: JSONObject): CadastroUsuario {
            val pendencias = json.getJSONArray("pendencias")
            return CadastroUsuario(
                json.optString("nome").takeUnless { json.isNull("nome") },
                json.optString("telefone").takeUnless { json.isNull("telefone") },
                List(pendencias.length()) { pendencias.getString(it) },
                json.optJSONArray("papeis")?.let { lista ->
                    PapelUsuario.entries.filter { papel -> (0 until lista.length()).any { lista.getString(it) == papel.name } }.toSet()
                }.orEmpty(),
                json.optJSONObject("remuneracao").let {
                    Remuneracao(it?.decimal("valorHora"), it?.decimal("valorDiaria"))
                },
                json.optJSONObject("municipio")?.let {
                    Municipio.de(it)
                },
                json.optJSONObject("localizacaoVaga")?.let {
                    LocalizacaoVaga.de(it)
                },
                json.optJSONObject("enderecoCobranca")?.let(EnderecoCobranca::de),
                json.optString("documentoPagador").takeUnless { json.isNull("documentoPagador") || it.isBlank() }
            )
        }
    }
}

// Ponto escolhido no mapa da vaga e persistido no perfil do usuário Empresa.
data class LocalizacaoVaga(val latitude: Double, val longitude: Double, val rotulo: String) {
    companion object {
        internal fun de(json: JSONObject) = LocalizacaoVaga(
            json.getDouble("latitude"), json.getDouble("longitude"), json.getString("rotulo")
        )
    }
}

enum class PapelUsuario { EMPRESA, TRABALHADOR }

data class Remuneracao(val valorHora: BigDecimal? = null, val valorDiaria: BigDecimal? = null) {
    internal fun json() = JSONObject()
        .put("valorHora", valorHora?.toPlainString() ?: JSONObject.NULL)
        .put("valorDiaria", valorDiaria?.toPlainString() ?: JSONObject.NULL)
}

// Os valores monetários são transportados como texto decimal em base 10.
private fun JSONObject.decimal(chave: String): BigDecimal? = if (isNull(chave)) null else getString(chave).toBigDecimal()

data class Municipio(val codigoIbge: Int, val nome: String, val uf: String, val manual: Boolean = false) {
    companion object {
        internal fun de(json: JSONObject) = Municipio(json.getInt("codigoIbge"), json.getString("nome"),
            json.getString("uf"), json.optBoolean("manual"))
    }
}
