package br.com.hubdeservicos.android.ui

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.FormaPagamentoAnuncio
import br.com.hubdeservicos.android.auth.PagamentoAnuncioResultado
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

internal class CelebracaoPagamentoView(
    context: Context,
    pagamento: PagamentoAnuncioResultado,
    voltar: () -> Unit
) : LinearLayout(context) {
    private val animacoes = mutableListOf<Animator>()

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        background = context.superficie(R.color.gastro_papel, 18, R.color.gastro_linha)
        setPadding(context.dp(22), context.dp(28), context.dp(22), context.dp(22))

        adicionar(LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            listOf("✨", "🎉", "📣", "✨").forEachIndexed { index, simbolo ->
                val icone = context.texto(simbolo, if (index == 1 || index == 2) 34 else 27,
                    R.color.gastro_oliva).apply {
                    gravity = Gravity.CENTER
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    tag = "celebracao_$index"
                }
                addView(icone, LayoutParams(context.dp(52), context.dp(56)))
            }
        })

        val selo = TextView(context).apply {
            text = "✓"
            textSize = 50f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(context.getColor(R.color.gastro_papel))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(context.getColor(R.color.gastro_oliva))
            }
            contentDescription = context.getString(R.string.pagamento_sucesso_titulo)
        }
        addView(selo, LayoutParams(context.dp(104), context.dp(104)).apply {
            topMargin = context.dp(16)
        })

        adicionar(context.texto(context.getString(R.string.pagamento_sucesso_titulo), 27,
            R.color.gastro_oliva, Typeface.create("serif", Typeface.BOLD)).apply {
            gravity = Gravity.CENTER
            isAccessibilityHeading = true
        }, 20)
        adicionar(context.texto(context.getString(R.string.pagamento_sucesso_mensagem), 17,
            R.color.gastro_texto).apply { gravity = Gravity.CENTER }, 10)

        val valor = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"))
            .format(BigDecimal.valueOf(pagamento.totalCentavos, 2))
        val comprovante = if (pagamento.formaPagamento == FormaPagamentoAnuncio.PIX) {
            context.getString(R.string.pagamento_sucesso_pix, valor)
        } else {
            context.getString(R.string.pagamento_sucesso_cartao,
                pagamento.bandeira.ifBlank { "Cartão" }, pagamento.ultimosQuatro, valor)
        }
        adicionar(context.texto(comprovante, 15,
            R.color.gastro_texto_suave).apply { gravity = Gravity.CENTER }, 16)
        adicionar(context.botaoCadastro(R.string.pagamento_sucesso_voltar, true, acao = voltar), 24)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!ValueAnimator.areAnimatorsEnabled() || animacoes.isNotEmpty()) return

        findViewWithTag<View>("celebracao_0")?.let { animarFlutuacao(it, -context.dp(6), context.dp(5), 930) }
        findViewWithTag<View>("celebracao_1")?.let { animarFlutuacao(it, -context.dp(9), context.dp(4), 780) }
        findViewWithTag<View>("celebracao_2")?.let { animarFlutuacao(it, -context.dp(5), context.dp(8), 870) }
        findViewWithTag<View>("celebracao_3")?.let { animarFlutuacao(it, -context.dp(8), context.dp(5), 990) }
        getChildAt(1)?.let { selo ->
            animacoes += ObjectAnimator.ofFloat(selo, View.SCALE_X, 1f, 1.08f).apply {
                duration = 820
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
            }
            animacoes += ObjectAnimator.ofFloat(selo, View.SCALE_Y, 1f, 1.08f).apply {
                duration = 820
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
            }
        }
        animacoes.forEach(Animator::start)
    }

    override fun onDetachedFromWindow() {
        animacoes.forEach(Animator::cancel)
        animacoes.clear()
        super.onDetachedFromWindow()
    }

    private fun animarFlutuacao(view: View, inicio: Int, fim: Int, duracao: Long) {
        val flutuacao = ObjectAnimator.ofFloat(view, View.TRANSLATION_Y,
            inicio.toFloat(), fim.toFloat()).apply {
            duration = duracao
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
        }
        val rotacao = ObjectAnimator.ofFloat(view, View.ROTATION, -8f, 8f).apply {
            duration = duracao
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
        }
        animacoes += AnimatorSet().apply {
            playTogether(flutuacao, rotacao)
            startDelay = view.tag.toString().last().digitToInt() * 75L
        }
    }
}
