package br.com.hubdeservicos.android.ui

import br.com.hubdeservicos.android.auth.ConfiguracaoAnuncio
import br.com.hubdeservicos.android.auth.FormaPagamentoAnuncio
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JornadaTrabalhoTest {
    private val zona = ZoneId.of("America/Sao_Paulo")
    private val agora = ZonedDateTime.of(2026, 12, 16, 10, 0, 30, 0, zona)
    private val dataFutura = LocalDate.of(2026, 12, 20)

    private fun jornada(
        modalidade: ModalidadeJornada = ModalidadeJornada.DATA_ESPECIFICA,
        dataInicio: LocalDate = dataFutura,
        dataFim: LocalDate? = null,
        horaInicio: LocalTime = LocalTime.of(9, 0),
        horaFim: LocalTime? = LocalTime.of(17, 0)
    ) = JornadaTrabalho(modalidade, dataInicio, dataFim, horaInicio, horaFim)

    @Test fun dataEspecificaAceitaTerminoOpcionalERejeitaDataFinal() {
        assertNull(jornada().validar(agora))
        assertNull(jornada(horaFim = null).validar(agora))
        assertNotNull(jornada(dataFim = dataFutura, modalidade = ModalidadeJornada.DATA_ESPECIFICA).validar(agora))
    }

    @Test fun intervaloExigeDataFimEHorarioFimEValidaOrdemDasDatas() {
        assertNotNull(jornada(ModalidadeJornada.INTERVALO_DATAS).validar(agora))
        assertNotNull(jornada(ModalidadeJornada.INTERVALO_DATAS, dataFim = dataFutura, horaFim = null).validar(agora))
        assertNotNull(jornada(ModalidadeJornada.INTERVALO_DATAS, dataFim = dataFutura.minusDays(1)).validar(agora))
        assertNull(jornada(ModalidadeJornada.INTERVALO_DATAS, dataFim = dataFutura).validar(agora))
        assertNull(jornada(ModalidadeJornada.INTERVALO_DATAS, dataFim = dataFutura.plusDays(2)).validar(agora))
    }

    @Test fun horariosIguaisSaoRejeitadosEMenorIndicaDiaSeguinte() {
        assertNotNull(jornada(horaInicio = LocalTime.of(10, 0), horaFim = LocalTime.of(10, 0)).validar(agora))
        assertNull(jornada(ModalidadeJornada.INTERVALO_DATAS, dataFim = dataFutura,
            horaInicio = LocalTime.of(22, 0), horaFim = LocalTime.of(2, 0)).validar(agora))
        assertNull(jornada(horaInicio = LocalTime.of(22, 0), horaFim = LocalTime.of(2, 0)).validar(agora))
    }

    @Test fun inicioNoPassadoEhBloqueadoEmSaoPauloTruncadoAoMinuto() {
        val noMesmoMinuto = jornada(dataInicio = LocalDate.of(2026, 12, 16), horaInicio = LocalTime.of(10, 0),
            horaFim = null)
        val umMinutoAntes = jornada(dataInicio = LocalDate.of(2026, 12, 16), horaInicio = LocalTime.of(9, 59),
            horaFim = null)
        assertNull(noMesmoMinuto.validar(agora))
        assertNotNull(umMinutoAntes.validar(agora))

        // 13:00:30 UTC equivale a 10:00:30 em America/Sao_Paulo.
        val agoraUtc = ZonedDateTime.ofInstant(Instant.parse("2026-12-16T13:00:30Z"), zona)
        assertNotNull(jornada(dataInicio = LocalDate.of(2026, 12, 16), horaInicio = LocalTime.of(9, 59),
            horaFim = null).validar(agoraUtc))
        assertNull(jornada(dataInicio = LocalDate.of(2026, 12, 16), horaInicio = LocalTime.of(10, 0),
            horaFim = null).validar(agoraUtc))
    }

    @Test fun rascunhoRejeitaJornadaAusenteDuplicadaETotalAcimaDe31() {
        val base = RascunhoAnuncio(push = true, datasPush = listOf(LocalDateTime.of(2026, 12, 20, 12, 0)),
            jornadas = listOf(jornada()), cartaoId = "card_12345678")
        assertTrue(base.podeAvancarTrabalho(agora))
        assertFalse(base.copy(jornadas = emptyList()).podeAvancarTrabalho(agora))
        assertFalse(base.copy(jornadas = listOf(jornada(), jornada())).podeAvancarTrabalho(agora))
        val sobrepostas = listOf(
            jornada(horaInicio = LocalTime.of(9, 0), horaFim = LocalTime.of(12, 0)),
            jornada(horaInicio = LocalTime.of(11, 0), horaFim = LocalTime.of(14, 0))
        )
        assertTrue(base.copy(jornadas = sobrepostas).podeAvancarTrabalho(agora))

        val trintaEUm = (0 until 31).map {
            base.jornadas.single().copy(dataInicio = dataFutura.plusDays(it.toLong()))
        }
        assertTrue(base.copy(jornadas = trintaEUm).podeAvancarTrabalho(agora))
        val trintaEDois = trintaEUm + base.jornadas.single().copy(dataInicio = dataFutura.plusDays(31))
        assertFalse(base.copy(jornadas = trintaEDois).podeAvancarTrabalho(agora))
    }

    @Test fun fluxoDeEtapasValidaTrabalhoEDivulgacaoNoRascunho() {
        val jornada = jornada()
        val trabalho = RascunhoAnuncio(jornadas = listOf(jornada))
        assertTrue(trabalho.podeAvancarTrabalho(agora))
        assertFalse(trabalho.podeAvancarDivulgacao())

        val divulgacao = trabalho.copy(push = true, datasPush = listOf(LocalDateTime.of(2026, 12, 20, 12, 0)))
        assertTrue(divulgacao.podeAvancarDivulgacao())
        assertFalse(divulgacao.copy(datasPush = emptyList()).podeAvancarDivulgacao())
        assertFalse(divulgacao.copy(push = false, datasPush = emptyList()).podeAvancarDivulgacao())

        val pagamento = divulgacao.copy(cartaoId = "card_12345678")
        assertTrue(pagamento.podeContinuar(agora = agora))
        assertFalse(pagamento.copy(cartaoId = null).podeContinuar(agora = agora))
        assertFalse(pagamento.copy(formaPagamento = FormaPagamentoAnuncio.PIX).podeContinuar(agora = agora))
        assertTrue(pagamento.copy(formaPagamento = FormaPagamentoAnuncio.PIX)
            .podeContinuar("52998224725", agora))
    }

    @Test fun sugestaoDeHorarioUsaSaoPauloComSegundosZerados() {
        val agoraComSegundos = ZonedDateTime.of(2026, 12, 16, 23, 55, 45, 123_000_000, zona)
        assertEquals(LocalDateTime.of(2026, 12, 17, 0, 5), sugestaoHorario(agoraComSegundos))

        val agoraUtc = ZonedDateTime.ofInstant(Instant.parse("2026-12-17T02:55:45.999Z"), zona)
        assertEquals(0, sugestaoHorario(agoraUtc).second)
        assertEquals(0, sugestaoHorario(agoraUtc).nano)
        assertEquals(LocalDateTime.of(2026, 12, 17, 0, 5), sugestaoHorario(agoraUtc))
    }

    @Test fun resumoMostraDatasEHorariosDaModalidade() {
        assertEquals("20/12/2026 · 09:00 às 17:00", jornada().resumo())
        assertEquals("20/12/2026 a 22/12/2026 · 22:00 às 02:00",
            jornada(ModalidadeJornada.INTERVALO_DATAS, dataFim = dataFutura.plusDays(2),
                horaInicio = LocalTime.of(22, 0), horaFim = LocalTime.of(2, 0)).resumo())
        assertEquals("20/12/2026 · 09:00", jornada(horaFim = null).resumo())
    }
}
