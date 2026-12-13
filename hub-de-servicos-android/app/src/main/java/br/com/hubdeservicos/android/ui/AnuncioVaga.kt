package br.com.hubdeservicos.android.ui

import br.com.hubdeservicos.android.R
import java.math.BigDecimal
import java.time.LocalDateTime

enum class FormaPagamentoAnuncio { CARTAO_CREDITO, PIX }

// Rascunho local do anúncio de vaga. Nada aqui é enviado ao backend nesta versão.
data class RascunhoAnuncio(
    val vagas: Set<String> = emptySet(),
    val vagasPersonalizadas: List<String> = emptyList(),
    val push: Boolean = false,
    val datasPush: List<LocalDateTime> = emptyList(),
    val banner: Boolean = false,
    val periodosBanner: Int = 1,
    val inicioBanner: LocalDateTime? = null,
    val pagamento: FormaPagamentoAnuncio? = null,
    val cartaoId: String? = null
) {
    internal fun total(): BigDecimal =
        PrecificacaoAnuncio.total(push, datasPush.size, banner, periodosBanner)

    internal fun podeContinuar(): Boolean =
        (push || banner) &&
            (!push || datasPush.isNotEmpty()) &&
            (!banner || inicioBanner != null) &&
            pagamento != null &&
            (pagamento != FormaPagamentoAnuncio.CARTAO_CREDITO || cartaoId != null)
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

// O valor depende somente da divulgação escolhida: cada data de push custa R$ 10,00
// e o banner custa R$ 5,00 a cada 10 horas. Os tipos de vaga não entram no cálculo.
internal object PrecificacaoAnuncio {
    val PUSH: BigDecimal = BigDecimal("10.00")
    val BANNER_POR_PERIODO: BigDecimal = BigDecimal("5.00")
    const val HORAS_POR_PERIODO_BANNER = 10
    const val MAXIMO_PERIODOS_BANNER = 12

    fun pushTotal(pushSelecionado: Boolean, quantidadeDatas: Int): BigDecimal {
        require(quantidadeDatas >= 0)
        if (!pushSelecionado || quantidadeDatas == 0) return BigDecimal.ZERO
        return PUSH.multiply(BigDecimal(quantidadeDatas))
    }

    fun bannerTotal(bannerSelecionado: Boolean, periodos: Int): BigDecimal {
        require(periodos in 1..MAXIMO_PERIODOS_BANNER)
        return if (bannerSelecionado) BANNER_POR_PERIODO.multiply(BigDecimal(periodos)) else BigDecimal.ZERO
    }

    fun total(pushSelecionado: Boolean, quantidadeDatas: Int, bannerSelecionado: Boolean, periodos: Int) =
        pushTotal(pushSelecionado, quantidadeDatas).add(bannerTotal(bannerSelecionado, periodos))
}
