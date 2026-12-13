package br.com.hubdeservicos.android.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.NotificacaoPush
import br.com.hubdeservicos.android.auth.ResultadoCaixaNotificacoes
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min

private const val DURACAO_ABERTURA_MS = 260L

private const val DURACAO_FECHAMENTO_MS = 220L

private const val ALPHA_FUNDO = 0.45f

internal class GavetaNotificacoesView(
    context: Context,
    private val carregar: (String, (ResultadoCaixaNotificacoes?) -> Unit) -> Unit
) : FrameLayout(context) {

    private val fundo: View

    private val painel: LinearLayout

    private val lista = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    private var idUsuarioAtual: String? = null

    private var abertura = 0

    private var aberta = false

    init {
        visibility = View.GONE
        fundo = View(context).apply {
            setBackgroundColor(context.getColor(R.color.gastro_oliva_escuro))
            alpha = 0f
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setOnClickListener { fechar() }
        }
        addView(fundo, FrameLayout.LayoutParams(-1, -1))
        painel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = fundoPainel()
            elevation = context.dp(8).toFloat()
            setPadding(context.dp(18), context.dp(18), context.dp(18), context.dp(18))
            isFocusableInTouchMode = true
        }
        val largura = larguraPainel()
        painel.translationX = largura.toFloat()
        addView(painel, FrameLayout.LayoutParams(largura, -1, Gravity.END))
        painel.addView(cabecalho())
        val rolagem = ScrollView(context).apply {
            isFillViewport = true
            addView(lista)
        }
        painel.addView(rolagem, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = context.dp(12) })
    }

    fun abrir(idUsuario: String) {
        if (aberta) return
        aberta = true
        abertura++
        idUsuarioAtual = idUsuario
        painel.animate().cancel()
        fundo.animate().cancel()
        val largura = painel.layoutParams?.width ?: larguraPainel()
        painel.translationX = largura.toFloat()
        fundo.alpha = 0f
        visibility = View.VISIBLE
        if (ValueAnimator.areAnimatorsEnabled()) {
            painel.animate().translationX(0f).setDuration(DURACAO_ABERTURA_MS)
                .setInterpolator(DecelerateInterpolator()).start()
            fundo.animate().alpha(ALPHA_FUNDO).setDuration(DURACAO_ABERTURA_MS).start()
        } else {
            painel.translationX = 0f
            fundo.alpha = ALPHA_FUNDO
        }
        buscar(idUsuario)
        painel.requestFocus()
    }

    fun fechar() {
        if (!aberta) return
        aberta = false
        abertura++
        painel.animate().cancel()
        fundo.animate().cancel()
        if (ValueAnimator.areAnimatorsEnabled()) {
            painel.animate().translationX(painel.width.toFloat()).setDuration(DURACAO_FECHAMENTO_MS)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction { if (!aberta) visibility = View.GONE }
                .start()
            fundo.animate().alpha(0f).setDuration(DURACAO_FECHAMENTO_MS).start()
        } else {
            visibility = View.GONE
        }
    }

    fun estaAberta() = aberta

    fun dispensar() {
        aberta = false
        abertura++
        painel.animate().cancel()
        fundo.animate().cancel()
        visibility = View.GONE
    }

    private fun buscar(idUsuario: String) {
        val decisao = abertura
        mostrarCarregando()
        carregar(idUsuario) { resultado ->
            if (decisao == abertura && aberta) mostrarResultado(resultado)
        }
    }

    private fun cabecalho(): LinearLayout {
        val serifa = Typeface.create("serif", Typeface.BOLD)
        val cabecalho = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titulo = context.texto(context.getString(R.string.notificacoes_titulo), 20, R.color.gastro_oliva, serifa)
            .apply { isAccessibilityHeading = true }
        cabecalho.addView(titulo, LinearLayout.LayoutParams(0, -2, 1f))
        val fechar = ImageButton(context).apply {
            setImageResource(R.drawable.gastro_fechar)
            background = context.acaoVisual(R.color.gastro_terracota_clara, 12)
            contentDescription = context.getString(R.string.notificacoes_fechar)
            setOnClickListener { fechar() }
        }
        cabecalho.addView(fechar, LinearLayout.LayoutParams(context.dp(48), context.dp(48)))
        return cabecalho
    }

    private fun mostrarCarregando() {
        lista.removeAllViews()
        val progresso = ProgressBar(context)
        val parametrosProgresso = LinearLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = context.dp(28)
        }
        lista.addView(progresso, parametrosProgresso)
        val texto = context.texto(context.getString(R.string.notificacoes_carregando), 15, R.color.gastro_texto_suave)
        lista.adicionar(texto, 12)
    }

    private fun mostrarErro() {
        lista.removeAllViews()
        val texto = context.texto(context.getString(R.string.notificacoes_erro_carregar), 15, R.color.gastro_erro)
            .apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        lista.adicionar(texto, 20)
        val tentar = context.botaoCadastro(R.string.tentar_novamente, true, false) {
            idUsuarioAtual?.let { buscar(it) }
        }
        lista.adicionar(tentar, 14)
    }

    private fun mostrarResultado(resultado: ResultadoCaixaNotificacoes?) {
        if (resultado == null) {
            mostrarErro()
            return
        }
        lista.removeAllViews()
        if (resultado.itens.isEmpty()) {
            val vazio = context.texto(context.getString(R.string.notificacoes_vazio), 15, R.color.gastro_texto_suave)
            lista.adicionar(vazio, 20)
            return
        }
        for (item in resultado.itens) {
            lista.adicionar(itemView(item), 12)
        }
        if (resultado.falhaMarcarLeitura) {
            val aviso = context.texto(context.getString(R.string.notificacoes_erro_leitura), 14, R.color.gastro_erro)
                .apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
            lista.adicionar(aviso, 16)
        }
    }

    private fun itemView(item: NotificacaoPush): LinearLayout {
        val cartao = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(14), context.dp(14), context.dp(14), context.dp(14))
            background = context.superficie(R.color.gastro_papel, 14, R.color.gastro_linha)
        }
        val naoLida = item.lidaEm == null
        val tipoTitulo = if (naoLida) Typeface.DEFAULT_BOLD else null
        val titulo = context.texto(item.titulo, 16, if (naoLida) R.color.gastro_oliva else R.color.gastro_texto,
            tipoTitulo)
        val linhaTitulo = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(titulo, LinearLayout.LayoutParams(0, -2, 1f))
            if (naoLida) addView(indicadorNaoLida(), LinearLayout.LayoutParams(context.dp(8), context.dp(8)))
        }
        cartao.addView(linhaTitulo)
        val conteudo = context.texto(item.conteudo, 15, R.color.gastro_texto)
        cartao.addView(conteudo, LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(6) })
        val data = context.texto(formatarData(item.criadaEm), 13, R.color.gastro_texto_suave)
        cartao.addView(data, LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(6) })
        return cartao
    }

    private fun indicadorNaoLida(): View {
        val drawable = GradientDrawable()
        drawable.shape = GradientDrawable.OVAL
        drawable.setColor(context.getColor(R.color.gastro_terracota))
        val indicador = View(context)
        indicador.background = drawable
        indicador.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        return indicador
    }

    private fun fundoPainel(): GradientDrawable {
        val raio = context.dp(18).toFloat()
        val drawable = GradientDrawable()
        drawable.shape = GradientDrawable.RECTANGLE
        drawable.setColor(context.getColor(R.color.gastro_papel))
        drawable.cornerRadii = floatArrayOf(raio, raio, 0f, 0f, 0f, 0f, raio, raio)
        return drawable
    }

    private fun larguraPainel(): Int {
        val larguraTela = resources.displayMetrics.widthPixels
        val maxima = (larguraTela * 0.85).toInt()
        val largura = min(context.dp(360), maxima)
        return largura
    }

    private fun formatarData(criadaEm: String): String {
        val instante = runCatching { Instant.parse(criadaEm) }.getOrNull() ?: return criadaEm
        val formato = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR"))
        val formatada = instante.atZone(ZoneId.systemDefault()).format(formato)
        return formatada
    }
}
