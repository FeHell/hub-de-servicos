package br.com.hubdeservicos.android.ui

import br.com.hubdeservicos.android.auth.FormaPagamentoAnuncio
import br.com.hubdeservicos.android.auth.PagamentoAnuncioResultado
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PagamentoPixTest {
    @Test fun selecionarPixDescartaTentativaAnteriorSemPerderRascunho() {
        val pix = FormaPagamentoAnuncio.PIX
        val anuncio = RascunhoAnuncio(vagas = setOf("GARCOM"), cartaoId = "cartao",
            formaPagamento = pix, idempotenciaPagamento = "anterior", etapaAtual = 2)
        for (status in listOf("PENDENTE", "PROCESSANDO", "INDETERMINADO", "EXPIRADO", "RECUSADO")) {
            val anterior = Estado(anuncio = anuncio, pagamentoAnuncio = PagamentoAnuncioResultado(
                "anterior", status, 1000, "BRL", "PIX", "", "", pix, "codigo-antigo"))
            val cartao = anterior.selecionarPagamento(FormaPagamentoAnuncio.CARTAO_CREDITO)
            assertTrue(cartao.podeSelecionarPagamento)
            assertEquals(FormaPagamentoAnuncio.CARTAO_CREDITO, cartao.anuncio.formaPagamento)
            assertEquals(null, cartao.pagamentoAnuncio)
            for (origem in listOf(anterior, cartao)) {
                val novo = origem.selecionarPagamento(pix)
                assertEquals(anuncio.copy(idempotenciaPagamento = null), novo.anuncio)
                assertEquals(null, novo.pagamentoAnuncio)
            }
        }
    }

    @Test fun naoSubstituiPagamentoConfirmadoEmEnvioOuCartaoJaSubmetido() {
        val pix = FormaPagamentoAnuncio.PIX
        val cartao = PagamentoAnuncioResultado("atual", "PENDENTE", 1000, "BRL", "", "", "")
        val pago = cartao.copy(formaPagamento = pix, status = "PAGO")
        for (estado in listOf(Estado(carregando = true), Estado(pagamentoAnuncio = cartao),
            Estado(pagamentoAnuncio = pago))) {
            assertFalse(estado.podeSelecionarPagamento)
            assertEquals(estado, estado.selecionarPagamento(pix))
        }
    }

    @Test fun mascaraCpfCnpjToleraDigitacaoColagemETransicao() {
        assertEquals("5", MascaraCartao.documento("5"))
        assertEquals("529.982.247-25", MascaraCartao.documento("52998224725"))
        assertEquals("12.345.678/0001-90", MascaraCartao.documento("12.345.678/0001-90"))
        assertEquals("12.345.678/9012", MascaraCartao.documento("123456789012"))
        assertEquals("123.456.789-01", MascaraCartao.documento("12345678901"))
        assertEquals("12.345.678/9012-34", MascaraCartao.documento("12345678901234567890"))
        assertEquals("123.456.789", MascaraCartao.documento("123abc456def789"))
    }

    @Test fun resultadoPixLeQrCodigoUrlEExpiracaoDoBackend() {
        val resultado = PagamentoAnuncioResultado.de(JSONObject("""
            {"id":"11111111-1111-4111-8111-111111111111","status":"PENDENTE",
             "totalCentavos":1500,"moeda":"BRL","qrCode":"000201BR.GOV.BCB.PIX",
             "qrCodeUrl":"https://api.pagar.me/core/v1/transactions/tran_12345678/qrcode.png",
             "expiraEm":"2026-12-15T18:00:00Z","mensagem":"PIX gerado"}
        """), FormaPagamentoAnuncio.PIX)

        assertEquals(FormaPagamentoAnuncio.PIX, resultado.formaPagamento)
        assertEquals("000201BR.GOV.BCB.PIX", resultado.qrCode)
        assertEquals("https://api.pagar.me/core/v1/transactions/tran_12345678/qrcode.png", resultado.qrCodeUrl)
        assertEquals("2026-12-15T18:00:00Z", resultado.expiraEm)
        assertEquals("PIX", resultado.bandeira)
    }

    @Test fun codigoFiscalDinamicoExigeCpfOuCnpjValidoAntesDoPix() {
        val agora = ZonedDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneId.of("America/Sao_Paulo"))
        val jornada = JornadaTrabalho(ModalidadeJornada.DATA_ESPECIFICA, LocalDate.of(2026, 12, 20),
            null, LocalTime.of(9, 0), null)
        val anuncio = RascunhoAnuncio(push = true,
            datasPush = listOf(LocalDateTime.of(2026, 12, 20, 12, 0)),
            jornadas = listOf(jornada),
            formaPagamento = FormaPagamentoAnuncio.PIX)

        assertFalse(anuncio.podeContinuar("5299822472", agora))
        assertTrue(anuncio.podeContinuar("529.982.247-25", agora))
        assertFalse(anuncio.podeContinuar("12345678900", agora))
        assertTrue(anuncio.podeContinuar("11.222.333/0001-81", agora))
        assertFalse(anuncio.podeContinuar("1122233300018", agora))
    }
}
