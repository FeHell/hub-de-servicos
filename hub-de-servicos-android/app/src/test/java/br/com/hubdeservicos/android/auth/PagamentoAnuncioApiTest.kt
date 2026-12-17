package br.com.hubdeservicos.android.auth

import br.com.hubdeservicos.android.ui.JornadaTrabalho
import br.com.hubdeservicos.android.ui.ModalidadeJornada
import java.net.ServerSocket
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PagamentoAnuncioApiTest {
    @Test fun enviaJornadasNoPayloadDoCartao() {
        ServerSocket(0).use { servidor ->
            val executor = Executors.newSingleThreadExecutor()
            val id = "11111111-1111-4111-8111-111111111111"
            val servidorTask = executor.submit {
                servidor.accept().use { socket ->
                    val leitura = socket.getInputStream().bufferedReader(Charsets.UTF_8)
                    val caminho = leitura.readLine().substringBeforeLast(' ')
                    val cabecalhos = generateSequence { leitura.readLine()?.takeUnless(String::isEmpty) }
                        .associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
                    val tamanho = cabecalhos["content-length"]?.toInt() ?: 0
                    val corpo = CharArray(tamanho)
                    corpo.indices.forEach { corpo[it] = leitura.read().toChar() }
                    assertEquals("Bearer jwt", cabecalhos["authorization"])
                    assertEquals("POST /api/v1/app/anuncios/pagamentos", caminho)
                    val pedido = JSONObject(String(corpo))
                    val jornada = pedido.getJSONArray("jornadas").getJSONObject(0)
                    assertEquals("INTERVALO_DATAS", jornada.getString("modalidade"))
                    assertEquals("2026-12-20", jornada.getString("dataInicio"))
                    assertEquals("2026-12-22", jornada.getString("dataFim"))
                    assertEquals("22:00", jornada.getString("horaInicio"))
                    assertEquals("02:00", jornada.getString("horaFim"))
                    assertEquals("card_12345678", pedido.getString("cartaoId"))
                    val resposta = """{"id":"$id","status":"PAGO","totalCentavos":1500,"moeda":"BRL",
                        "bandeira":"visa","ultimosQuatro":"4242","mensagem":"Pagamento aprovado."}"""
                    val bytes = resposta.toByteArray(Charsets.UTF_8)
                    socket.getOutputStream().apply {
                        write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n" +
                            "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray())
                        write(bytes)
                        flush()
                    }
                }
            }
            try {
                val api = ApiAutenticacao("http://127.0.0.1:${servidor.localPort}")
                val pedido = PedidoPagamentoAnuncio(
                    idempotencia = id,
                    vagas = setOf("GARCOM"),
                    vagasPersonalizadas = emptyList(),
                    push = true,
                    datasPush = listOf(LocalDateTime.of(2026, 12, 20, 12, 0)),
                    banner = false,
                    periodosBanner = 0,
                    inicioBanner = null,
                    cartaoId = "card_12345678",
                    jornadas = listOf(JornadaTrabalho(ModalidadeJornada.INTERVALO_DATAS,
                        LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22),
                        LocalTime.of(22, 0), LocalTime.of(2, 0)))
                )
                val resultado = api.pagarAnuncio("jwt", pedido)
                assertEquals("PAGO", resultado.status)
                assertEquals(1500, resultado.totalCentavos)
                servidorTask.get(5, TimeUnit.SECONDS)
            } finally {
                servidor.close()
                executor.shutdownNow()
            }
        }
    }
}
