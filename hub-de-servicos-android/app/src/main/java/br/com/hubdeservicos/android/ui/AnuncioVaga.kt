package br.com.hubdeservicos.android.ui

import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.ConfiguracaoAnuncio
import br.com.hubdeservicos.android.auth.FormaPagamentoAnuncio
import java.math.BigDecimal
import java.time.LocalDateTime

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
    val cartaoId: String? = null,
    val formaPagamento: FormaPagamentoAnuncio = FormaPagamentoAnuncio.CARTAO_CREDITO,
    val idempotenciaPagamento: String? = null
) {
    internal fun total(configuracao: ConfiguracaoAnuncio): BigDecimal =
        PrecificacaoAnuncio.total(configuracao, push, datasPush.size, banner, periodosBanner)

    internal fun podeContinuar(documentoPagador: String? = null): Boolean =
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
