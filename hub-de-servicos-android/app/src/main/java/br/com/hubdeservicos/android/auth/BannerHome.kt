package br.com.hubdeservicos.android.auth

import br.com.hubdeservicos.android.rede.comConexaoHttp
import java.io.ByteArrayOutputStream
import java.time.Duration
import java.time.Instant
import org.json.JSONObject

data class BannerHome(
    val id: String, val url: String, val expiraEmMs: Long, val empresa: String,
    val vagas: List<String>, val jornadas: List<String>, val visualizado: Boolean = false
) {
    companion object {
        private val origem = Regex("https://hcti[.]io/v1/image/[a-zA-Z0-9_-]{1,100}([.]png)?")

        fun ler(resposta: JSONObject, inicioMs: Long): List<BannerHome> {
            val agora = Instant.parse(resposta.getString("agora"))
            val itens = resposta.getJSONArray("banners")
            return (0 until itens.length()).mapNotNull { i ->
                runCatching {
                    val item = itens.getJSONObject(i)
                    val url = item.getString("url")
                    require(origem.matches(url))
                    val fim = Instant.parse(item.getString("fim"))
                    require(!agora.isBefore(Instant.parse(item.getString("inicio"))) && agora.isBefore(fim))
                    val vagas = item.getJSONArray("vagas")
                    val jornadas = item.getJSONArray("jornadas")
                    BannerHome(item.getString("id"), url, inicioMs + Duration.between(agora, fim).toMillis(),
                        if (item.isNull("empresa")) "" else item.getString("empresa"),
                        List(vagas.length()) { vagas.getString(it) },
                        List(jornadas.length()) {
                            val turno = jornadas.getJSONObject(it)
                            turno.getString("datas") + " · " + turno.getString("horario")
                        }, item.optBoolean("visualizado", false))
                }.getOrNull()
            }.distinctBy { it.id }
        }

        // A imagem pública nunca recebe o token de sessão do Hub.
        internal fun baixar(url: String): ByteArray {
            require(origem.matches(url))
            return comConexaoHttp(url) { conexao ->
                conexao.setRequestProperty("Accept", "image/png")
                require(conexao.responseCode == 200 && conexao.contentType?.substringBefore(';') == "image/png")
                val saida = ByteArrayOutputStream()
                conexao.inputStream.use { fluxo ->
                    val bloco = ByteArray(8192)
                    while (true) {
                        val lidos = fluxo.read(bloco)
                        if (lidos < 0) break
                        require(saida.size() + lidos <= 2_000_000)
                        saida.write(bloco, 0, lidos)
                    }
                }
                saida.toByteArray()
            }
        }
    }
}
