package br.com.hubdeservicos.android.auth

import br.com.hubdeservicos.android.ui.JornadaTrabalho
import br.com.hubdeservicos.android.ui.ModalidadeJornada
import java.net.ServerSocket
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PagamentoPixApiTest {
    @Test fun criaEConsultaPixNosEndpointsAutenticados() {
        ServerSocket(0).use { servidor ->
            val executor = Executors.newSingleThreadExecutor()
            val id = "11111111-1111-4111-8111-111111111111"
            val respostas = listOf(
                """{"id":"$id","status":"PENDENTE","totalCentavos":1500,"moeda":"BRL",
                   "qrCode":"000201BR.GOV.BCB.PIX","qrCodeUrl":"https://api.pagar.me/qrcode.png",
                   "expiraEm":"2026-12-15T18:00:00Z","mensagem":"PIX gerado"}""",
                """{"id":"$id","status":"PAGO","totalCentavos":1500,"moeda":"BRL",
                   "mensagem":"Pagamento PIX confirmado."}"""
            )
            val servidorTask = executor.submit {
                respostas.forEachIndexed { indice, resposta ->
                    servidor.accept().use { socket ->
                        val leitura = socket.getInputStream().bufferedReader(Charsets.UTF_8)
                        val primeiraLinha = leitura.readLine()
                        val caminho = primeiraLinha.substringBeforeLast(' ')
                        val cabecalhos = generateSequence { leitura.readLine()?.takeUnless(String::isEmpty) }
                            .associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
                        val tamanho = cabecalhos["content-length"]?.toInt() ?: 0
                        val corpo = CharArray(tamanho)
                        corpo.indices.forEach { corpo[it] = leitura.read().toChar() }
                        assertEquals("Bearer jwt", cabecalhos["authorization"])
                        if (indice == 0) {
                            assertEquals("POST /api/v1/app/anuncios/pagamentos/pix", caminho)
                            val pedido = JSONObject(String(corpo))
                            assertEquals(id, pedido.getString("idempotencia"))
                            assertTrue(!pedido.has("documento"))
                            assertTrue(!pedido.has("cartaoId"))
                            assertEquals(1, pedido.getJSONArray("datasPush").length())
                            val jornadas = pedido.getJSONArray("jornadas")
                            assertEquals(1, jornadas.length())
                            val jornada = jornadas.getJSONObject(0)
                            assertEquals("DATA_ESPECIFICA", jornada.getString("modalidade"))
                            assertEquals("2026-12-20", jornada.getString("dataInicio"))
                            assertTrue(jornada.isNull("dataFim"))
                            assertEquals("09:00", jornada.getString("horaInicio"))
                            assertEquals("17:00", jornada.getString("horaFim"))
                        } else {
                            assertEquals("GET /api/v1/app/anuncios/pagamentos/pix/$id", caminho)
                        }
                        val bytes = resposta.toByteArray(Charsets.UTF_8)
                        socket.getOutputStream().apply {
                            write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n" +
                                "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray())
                            write(bytes)
                            flush()
                        }
                    }
                }
            }
            try {
                val api = ApiAutenticacao("http://127.0.0.1:${servidor.localPort}")
                val pedido = PedidoPagamentoPix(id,
                    vagas = setOf("GARCOM"), vagasPersonalizadas = emptyList(), push = true,
                    datasPush = listOf(java.time.LocalDateTime.of(2026, 12, 20, 12, 0)),
                    banner = false, periodosBanner = 0, inicioBanner = null,
                    jornadas = listOf(JornadaTrabalho(ModalidadeJornada.DATA_ESPECIFICA,
                        LocalDate.of(2026, 12, 20), null, LocalTime.of(9, 0), LocalTime.of(17, 0))))
                val criado = api.pagarAnuncioPix("jwt", pedido)
                val consultado = api.consultarPagamentoPix("jwt", id)
                assertEquals(FormaPagamentoAnuncio.PIX, criado.formaPagamento)
                assertEquals("000201BR.GOV.BCB.PIX", criado.qrCode)
                assertEquals("PAGO", consultado.status)
                assertEquals(FormaPagamentoAnuncio.PIX, consultado.formaPagamento)
                servidorTask.get(5, TimeUnit.SECONDS)
            } finally {
                servidor.close()
                executor.shutdownNow()
            }
        }
    }
}
