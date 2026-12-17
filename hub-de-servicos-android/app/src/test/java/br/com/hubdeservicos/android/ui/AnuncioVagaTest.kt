package br.com.hubdeservicos.android.ui

import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.CadastroUsuario
import br.com.hubdeservicos.android.auth.ConfiguracaoAnuncio
import br.com.hubdeservicos.android.auth.FormaPagamentoAnuncio
import br.com.hubdeservicos.android.auth.PapelUsuario
import br.com.hubdeservicos.android.auth.Remuneracao
import br.com.hubdeservicos.android.auth.Usuario
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnuncioVagaTest {
    private val data = LocalDateTime.of(2026, 12, 20, 18, 30)
    private val agora = ZonedDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneId.of("America/Sao_Paulo"))
    private val jornada = JornadaTrabalho(
        ModalidadeJornada.DATA_ESPECIFICA,
        LocalDate.of(2026, 12, 20),
        null,
        LocalTime.of(9, 0),
        LocalTime.of(17, 0)
    )
    private val configuracao = ConfiguracaoAnuncio(
        precoPushPorData = BigDecimal("10.00"),
        precoBannerPorPeriodo = BigDecimal("5.00"),
        horasPorPeriodoBanner = 10,
        maximoPeriodosBanner = 48
    )

    @Test fun pushCobraUmaVezPorDataEscolhida() {
        assertEquals(BigDecimal("10.00"), PrecificacaoAnuncio.pushTotal(configuracao, true, 1))
        assertEquals(BigDecimal("30.00"), PrecificacaoAnuncio.pushTotal(configuracao, true, 3))
        assertEquals(BigDecimal.ZERO, PrecificacaoAnuncio.pushTotal(configuracao, true, 0))
        assertEquals(BigDecimal.ZERO, PrecificacaoAnuncio.pushTotal(configuracao, false, 3))
    }

    @Test fun cobraBannerPorPeriodoDeDezHoras() {
        assertEquals(BigDecimal("5.00"), PrecificacaoAnuncio.bannerTotal(configuracao, true, 1))
        assertEquals(BigDecimal("15.00"), PrecificacaoAnuncio.bannerTotal(configuracao, true, 3))
        assertEquals(BigDecimal("60.00"), PrecificacaoAnuncio.bannerTotal(configuracao, true, 12))
        assertEquals(BigDecimal.ZERO, PrecificacaoAnuncio.bannerTotal(configuracao, false, 3))
    }

    @Test fun totalSomaDatasDePushEBannerSemDependerDosTiposDeVaga() {
        // Os tipos de vaga só ajudam a montar a mensagem e o banner; não entram no cálculo.
        assertEquals(BigDecimal("10.00"), PrecificacaoAnuncio.total(configuracao, true, 1, false, 1))
        assertEquals(BigDecimal("5.00"), PrecificacaoAnuncio.total(configuracao, false, 0, true, 1))
        assertEquals(BigDecimal("15.00"), PrecificacaoAnuncio.total(configuracao, true, 1, true, 1))
        assertEquals(BigDecimal("25.00"), PrecificacaoAnuncio.total(configuracao, true, 2, true, 1))
        assertEquals(BigDecimal("40.00"), PrecificacaoAnuncio.total(configuracao, true, 2, true, 4))
        assertEquals(BigDecimal.ZERO, PrecificacaoAnuncio.total(configuracao, false, 0, false, 2))
    }

    @Test fun rascunhoExigeDataDePushQuandoOPushEstaSelecionado() {
        val completo = rascunho(push = true, datasPush = listOf(data))
        assertTrue(completo.podeContinuar(agora = agora))
        assertEquals(BigDecimal("10.00"), completo.total(configuracao))
        assertFalse(rascunho(push = true, datasPush = emptyList()).podeContinuar(agora = agora))
        assertEquals(BigDecimal.ZERO, rascunho(push = true, datasPush = emptyList()).total(configuracao))
    }

    @Test fun rascunhoExigeInicioDoBannerQuandoOBannerEstaSelecionado() {
        assertTrue(rascunho(banner = true, inicioBanner = data, periodosBanner = 2).podeContinuar(agora = agora))
        assertEquals(BigDecimal("10.00"),
            rascunho(banner = true, inicioBanner = data, periodosBanner = 2).total(configuracao))
        assertFalse(rascunho(banner = true, inicioBanner = null).podeContinuar(agora = agora))
    }

    @Test fun rascunhoNaoExigeTipoDeVagaParaFecharNegocio() {
        val base = rascunho(push = true, datasPush = listOf(data))
        assertTrue(base.podeContinuar(agora = agora))
        assertTrue(base.copy(vagas = emptySet()).podeContinuar(agora = agora))
        assertEquals(BigDecimal("10.00"), base.copy(vagas = emptySet()).total(configuracao))
    }

    @Test fun rascunhoExigeDivulgacaoEPagamentoSelecionado() {
        val base = rascunho(push = true, datasPush = listOf(data))
        assertFalse(base.copy(push = false, datasPush = emptyList()).podeContinuar(agora = agora))
        assertFalse(base.copy(formaPagamento = FormaPagamentoAnuncio.CARTAO_CREDITO, cartaoId = null)
            .podeContinuar(agora = agora))
        assertTrue(base.copy(formaPagamento = FormaPagamentoAnuncio.CARTAO_CREDITO, cartaoId = "card_12345678")
            .podeContinuar(agora = agora))
        assertFalse(base.copy(formaPagamento = FormaPagamentoAnuncio.PIX).podeContinuar(agora = agora))
        assertTrue(base.copy(formaPagamento = FormaPagamentoAnuncio.PIX).podeContinuar("52998224725", agora))
        assertTrue(base.copy(formaPagamento = FormaPagamentoAnuncio.PIX).podeContinuar("11222333000181", agora))
        assertFalse(base.copy(formaPagamento = FormaPagamentoAnuncio.PIX).podeContinuar("12345678900", agora))
    }

    @Test fun jornadaRecusaDataPassadaHorarioFinalIgualDuplicatasEAcimaDoLimite() {
        assertEquals("A jornada não pode começar no passado.",
            jornada.copy(dataInicio = LocalDate.of(2026, 11, 30)).validar(agora))
        assertEquals("O horário final deve ser diferente do horário inicial.",
            jornada.copy(horaFim = jornada.horaInicio).validar(agora))

        val base = rascunho(push = true, datasPush = listOf(data))
        assertFalse(base.copy(jornadas = listOf(jornada, jornada)).jornadasValidas(agora))
        val acimaDoLimite = List(MAXIMO_JORNADAS + 1) { indice ->
            jornada.copy(dataInicio = jornada.dataInicio.plusDays(indice.toLong()))
        }
        assertFalse(base.copy(jornadas = acimaDoLimite).jornadasValidas(agora))
    }

    @Test fun sugestaoDeHorarioAcrescentaDezMinutosComSegundosZerados() {
        val instante = ZonedDateTime.of(2026, 12, 16, 10, 1, 59, 999_000_000,
            ZoneId.of("America/Sao_Paulo"))

        assertEquals(LocalDateTime.of(2026, 12, 16, 10, 11), sugestaoHorario(instante))
    }

    @Test fun ofereceVagasSugeridasIncluindoOsExemplosDoPedido() {
        assertTrue(R.string.vaga_garcom in VAGAS_SUGERIDAS_ANUNCIO)
        assertTrue(R.string.vaga_cozinheira in VAGAS_SUGERIDAS_ANUNCIO)
        assertTrue(R.string.vaga_saladeira in VAGAS_SUGERIDAS_ANUNCIO)
        assertEquals(VAGAS_SUGERIDAS_ANUNCIO.size, VAGAS_SUGERIDAS_ANUNCIO.toSet().size)
    }

    @Test fun telaEncontrarTrabalhadorExigePerfilEmpresa() {
        assertEquals(PapelUsuario.EMPRESA, Tela.ENCONTRAR_TRABALHADOR.papelNecessario)
        assertTrue(estadoCom(setOf(PapelUsuario.EMPRESA)).podeAcessar(Tela.ENCONTRAR_TRABALHADOR))
        assertFalse(estadoCom(setOf(PapelUsuario.TRABALHADOR)).podeAcessar(Tela.ENCONTRAR_TRABALHADOR))
        assertFalse(estadoCom(emptySet()).podeAcessar(Tela.ENCONTRAR_TRABALHADOR))
    }

    private fun rascunho(
        push: Boolean = false,
        datasPush: List<LocalDateTime> = emptyList(),
        banner: Boolean = false,
        periodosBanner: Int = 1,
        inicioBanner: LocalDateTime? = null
    ) = RascunhoAnuncio(
        vagas = setOf("Garçom"),
        push = push,
        datasPush = datasPush,
        banner = banner,
        periodosBanner = periodosBanner,
        inicioBanner = inicioBanner,
        jornadas = listOf(jornada),
        cartaoId = "card_12345678"
    )

    private fun estadoCom(papeis: Set<PapelUsuario>) = Estado(
        tela = Tela.HOME, usuario = Usuario("usuario-test", "teste@example.test"),
        perfil = CadastroUsuario(null, null, emptyList(), papeis, Remuneracao(), null)
    )
}
