package br.com.hubdeservicos.android.ui

import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.ConfiguracaoAnuncio
import br.com.hubdeservicos.android.auth.FormaPagamentoAnuncio
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

enum class ModalidadeJornada { DATA_ESPECIFICA, INTERVALO_DATAS }

const val MAXIMO_JORNADAS = 31

data class JornadaTrabalho(
    val modalidade: ModalidadeJornada,
    val dataInicio: LocalDate,
    val dataFim: LocalDate?,
    val horaInicio: LocalTime,
    val horaFim: LocalTime?
) {
    fun validar(agora: ZonedDateTime = ZonedDateTime.now(ZONA_JORNADA)): String? {
        if (modalidade == ModalidadeJornada.DATA_ESPECIFICA && dataFim != null) {
            return "A jornada com data específica não pode informar data de término."
        }
        if (modalidade == ModalidadeJornada.INTERVALO_DATAS) {
            if (dataFim == null || horaFim == null) return "Informe o período e o horário de término."
            if (dataFim.isBefore(dataInicio)) return "A data final deve ser igual ou posterior à inicial."
        }
        if (horaFim == horaInicio) return "O horário final deve ser diferente do horário inicial."
        val inicio = LocalDateTime.of(dataInicio, horaInicio)
        val inicioPermitido = agora.withZoneSameInstant(ZONA_JORNADA).toLocalDateTime()
            .truncatedTo(ChronoUnit.MINUTES)
        if (inicio.isBefore(inicioPermitido)) {
            return "A jornada não pode começar no passado."
        }
        return null
    }

    fun resumo(): String {
        val data = if (modalidade == ModalidadeJornada.DATA_ESPECIFICA) {
            dataInicio.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        } else {
            val formato = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")
            "${dataInicio.format(formato)} a ${dataFim?.format(formato)}"
        }
        val fim = horaFim?.let { " às ${it.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))}" }
            .orEmpty()
        return "$data · ${horaInicio.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))}$fim"
    }
}

internal val ZONA_JORNADA: ZoneId = ZoneId.of("America/Sao_Paulo")

// Sugestão de agendamento para push e banner: agora + 10 minutos em America/Sao_Paulo,
// com segundos e frações zerados. Não substitui a validação de data futura.
internal fun sugestaoHorario(agora: ZonedDateTime = ZonedDateTime.now(ZONA_JORNADA)): LocalDateTime =
    agora.withZoneSameInstant(ZONA_JORNADA).toLocalDateTime()
        .truncatedTo(ChronoUnit.MINUTES)
        .plusMinutes(10)

// Rascunho do anúncio que será enviado junto ao pagamento. A chave permanece estável
// enquanto o app recupera uma tentativa cujo resultado ainda não foi confirmado.
data class RascunhoAnuncio(
    val vagas: Set<String> = emptySet(),
    val vagasPersonalizadas: List<String> = emptyList(),
    val push: Boolean = false,
    val datasPush: List<LocalDateTime> = emptyList(),
    val banner: Boolean = false,
    val periodosBanner: Int = 1,
    val inicioBanner: LocalDateTime? = null,
    val jornadas: List<JornadaTrabalho> = emptyList(),
    val cartaoId: String? = null,
    val formaPagamento: FormaPagamentoAnuncio = FormaPagamentoAnuncio.CARTAO_CREDITO,
    val idempotenciaPagamento: String? = null,
    val etapaAtual: Int = 0
) {
    internal fun total(configuracao: ConfiguracaoAnuncio): BigDecimal =
        PrecificacaoAnuncio.total(configuracao, push, datasPush.size, banner, periodosBanner)

    internal fun jornadasValidas(agora: ZonedDateTime = ZonedDateTime.now(ZONA_JORNADA)): Boolean =
        jornadas.size in 1..MAXIMO_JORNADAS &&
            jornadas.distinct().size == jornadas.size &&
            jornadas.all { it.validar(agora) == null }

    internal fun podeContinuar(
        documentoPagador: String? = null,
        agora: ZonedDateTime = ZonedDateTime.now(ZONA_JORNADA)
    ): Boolean =
        jornadasValidas(agora) &&
            (push || banner) &&
            (!push || datasPush.isNotEmpty()) &&
            (!banner || inicioBanner != null) &&
            when (formaPagamento) {
                FormaPagamentoAnuncio.CARTAO_CREDITO -> cartaoId != null
                FormaPagamentoAnuncio.PIX -> {
                    val documento = documentoPagador.orEmpty().filter(Char::isDigit)
                    documento.length <= 14 && documentoCredenciamentoValido(documento)
                }
            }

    internal fun podeAvancarTrabalho(agora: ZonedDateTime = ZonedDateTime.now(ZONA_JORNADA)): Boolean =
        jornadasValidas(agora)

    internal fun podeAvancarDivulgacao(): Boolean =
        (push || banner) && (!push || datasPush.isNotEmpty()) && (!banner || inicioBanner != null)
}

internal val VAGAS_SUGERIDAS_ANUNCIO = listOf(
    R.string.vaga_garcom,
    R.string.vaga_cozinheira,
    R.string.vaga_saladeira,
    R.string.vaga_auxiliar_cozinha,
    R.string.vaga_copeira,
    R.string.vaga_barman,
    R.string.vaga_pizzaiolo,
    R.string.vaga_confeiteira
)

internal object PrecificacaoAnuncio {
    fun pushTotal(configuracao: ConfiguracaoAnuncio, pushSelecionado: Boolean, quantidadeDatas: Int): BigDecimal {
        require(quantidadeDatas >= 0)
        if (!pushSelecionado || quantidadeDatas == 0) return BigDecimal.ZERO
        return configuracao.precoPushPorData.multiply(BigDecimal(quantidadeDatas))
    }

    fun bannerTotal(configuracao: ConfiguracaoAnuncio, bannerSelecionado: Boolean, periodos: Int): BigDecimal {
        require(periodos in 1..configuracao.maximoPeriodosBanner)
        return if (bannerSelecionado) configuracao.precoBannerPorPeriodo.multiply(BigDecimal(periodos)) else BigDecimal.ZERO
    }

    fun total(configuracao: ConfiguracaoAnuncio, pushSelecionado: Boolean, quantidadeDatas: Int,
              bannerSelecionado: Boolean, periodos: Int) =
        pushTotal(configuracao, pushSelecionado, quantidadeDatas)
            .add(bannerTotal(configuracao, bannerSelecionado, periodos))
}
