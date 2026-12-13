package br.com.hubdeservicos.android.rede

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal data class EnderecoGeocodificado(
    val rotulo: String,
    val latitude: Double,
    val longitude: Double
)

// Geocodificação gratuita do OpenStreetMap pelo Nominatim, sem chave de API.
// A política de uso pede identificação no User-Agent e no máximo uma requisição por segundo.
internal object Nominatim {
    private const val BASE = "https://nominatim.openstreetmap.org"
    private const val AGENTE = "HubDeServicos/0.1 (Android)"
    private const val INTERVALO_MINIMO_MS = 1_000L

    private val trava = Any()
    private var ultimaRequisicao = 0L

    fun urlBusca(termo: String): String =
        "$BASE/search?format=jsonv2&limit=5&countrycodes=br&accept-language=pt-BR&q=" +
            URLEncoder.encode(termo, Charsets.UTF_8.name())

    fun urlReverso(latitude: Double, longitude: Double): String =
        "$BASE/reverse?format=jsonv2&accept-language=pt-BR&lat=$latitude&lon=$longitude"

    // Chamado fora da thread principal.
    fun buscar(termo: String): List<EnderecoGeocodificado> {
        if (termo.isBlank()) return emptyList()
        return interpretarBusca(requisitar(urlBusca(termo)))
    }

    // Chamado fora da thread principal.
    fun reverso(latitude: Double, longitude: Double): String? =
        interpretarReverso(requisitar(urlReverso(latitude, longitude)))

    fun interpretarBusca(json: String): List<EnderecoGeocodificado> = try {
        val array = JSONArray(json)
        (0 until array.length()).mapNotNull { indice ->
            val item = array.optJSONObject(indice) ?: return@mapNotNull null
            val latitude = item.optString("lat").toDoubleOrNull() ?: return@mapNotNull null
            val longitude = item.optString("lon").toDoubleOrNull() ?: return@mapNotNull null
            val rotulo = limparRotulo(item.optString("display_name").trim())
            if (rotulo.isEmpty()) null else EnderecoGeocodificado(rotulo, latitude, longitude)
        }
    } catch (_: JSONException) {
        emptyList()
    }

    fun interpretarReverso(json: String): String? = try {
        limparRotulo(JSONObject(json).optString("display_name").trim()).ifEmpty { null }
    } catch (_: JSONException) {
        null
    }

    // O Nominatim inclui regiões e mesorregiões no display_name, mas elas não ajudam a
    // identificar a vaga. Removemos esses trechos antes de exibir o endereço.
    private val SEGMENTO_REGIAO = Regex(
        """^(Região\s+(Sudeste|Sul|Nordeste|Norte|Centro-Oeste)|""" +
            """Região\s+(Imediata|Intermediária|Geográfica|Metropolitana)\b|""" +
            """Mesorregião\b|Microrregião\b).*$""",
        RegexOption.IGNORE_CASE
    )

    fun limparRotulo(rotulo: String): String {
        val segmentos = rotulo.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val mantidos = segmentos.filterNot(SEGMENTO_REGIAO::matches)
        return (if (mantidos.isEmpty()) segmentos else mantidos).joinToString(", ")
    }

    private fun requisitar(url: String): String = synchronized(trava) {
        val espera = INTERVALO_MINIMO_MS - (System.currentTimeMillis() - ultimaRequisicao)
        if (espera in 1..INTERVALO_MINIMO_MS) Thread.sleep(espera)
        try {
            comConexaoHttp(url) { conexao ->
                conexao.setRequestProperty("Accept", "application/json")
                conexao.setRequestProperty("User-Agent", AGENTE)
                if (conexao.responseCode != HttpURLConnection.HTTP_OK) throw IOException()
                conexao.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        } finally {
            ultimaRequisicao = System.currentTimeMillis()
        }
    }
}
