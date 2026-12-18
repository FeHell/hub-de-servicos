package br.com.hubdeservicos.android.ui

import android.animation.ValueAnimator
import android.app.AlertDialog
import android.content.Context
import android.graphics.Rect
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import br.com.hubdeservicos.android.R

internal class BannerHomeView(
    context: Context, private val padrao: View, private val banners: BannersHome,
    private val gavetaAberta: () -> Boolean = { false }
) : LinearLayout(context) {
    private val imagem = ImageView(context).apply {
        scaleType = ImageView.ScaleType.FIT_CENTER
        adjustViewBounds = true
        isFocusable = true
        setOnClickListener { abrirDetalhes() }
    }
    private val posicao = context.texto("", 14, R.color.gastro_papel).apply { gravity = Gravity.CENTER }
    private val anterior = seta(-1, R.string.banner_anterior)
    private val proximo = seta(1, R.string.banner_proximo)
    private val anuncio = LinearLayout(context).apply {
        orientation = VERTICAL
        clipToOutline = true
        background = context.superficie(R.color.gastro_oliva_escuro, 18)
        adicionar(imagem)
        adicionar(LinearLayout(context).apply {
            gravity = Gravity.CENTER
            addView(anterior, LayoutParams(context.dp(52), context.dp(48)))
            addView(posicao, LayoutParams(0, -2, 1f))
            addView(proximo, LayoutParams(context.dp(52), context.dp(48)))
        })
    }
    private var itens = emptyList<BannerPronto>()
    private var atual: BannerPronto? = null
    private var dialogo: AlertDialog? = null
    private val area = Rect()
    private val exibirNaTela = ViewTreeObserver.OnPreDrawListener {
        // Só conta a imagem em tela, fora da gaveta e da pré-carga dos demais itens.
        val item = atual
        if (item != null && !item.dados.visualizado && hasWindowFocus() && !gavetaAberta() &&
            dialogo == null && imagem.isShown && imagem.getGlobalVisibleRect(area)) {
            banners.visualizar(item)
        }
        true
    }
    private val trocar = Runnable { exibir(1) }
    private val vencer = Runnable { exibir(0) }
    private val receber: (List<BannerPronto>) -> Unit = {
        itens = it
        exibir(0)
    }

    init {
        orientation = VERTICAL
        adicionar(padrao)
        adicionar(anuncio)
        anuncio.visibility = GONE
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(exibirNaTela)
        banners.observador = receber
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(exibirNaTela)
        if (banners.observador === receber) banners.observador = null
        dialogo?.setOnDismissListener(null)
        dialogo?.dismiss()
        removeCallbacks(trocar)
        removeCallbacks(vencer)
        super.onDetachedFromWindow()
    }

    private fun seta(passo: Int, rotulo: Int) = Button(context).apply {
        text = if (passo < 0) "‹" else "›"
        textSize = 24f
        setPadding(0, 0, 0, 0)
        setTextColor(context.getColor(R.color.gastro_papel))
        background = context.acaoVisual(R.color.gastro_oliva_escuro, 12)
        contentDescription = context.getString(rotulo)
        setOnClickListener { exibir(passo) }
    }

    private fun exibir(passo: Int) {
        removeCallbacks(trocar)
        removeCallbacks(vencer)
        val agora = SystemClock.elapsedRealtime()
        itens = itens.filter { it.dados.expiraEmMs > agora }
        val indice = itens.indexOf(atual)
        if (indice < 0) dialogo?.dismiss()
        padrao.visibility = if (itens.isEmpty()) VISIBLE else GONE
        anuncio.visibility = if (itens.isEmpty()) GONE else VISIBLE
        if (itens.isEmpty()) {
            atual = null
            imagem.setImageDrawable(null)
            return
        }
        val selecionado = if (indice < 0) 0 else (indice + passo + itens.size) % itens.size
        val item = itens[selecionado]
        atual = item
        imagem.setImageBitmap(item.imagem)
        imagem.contentDescription = context.getString(R.string.banner_descricao,
            item.dados.vagas.joinToString().ifBlank { context.getString(R.string.banner_vagas) },
            item.dados.jornadas.firstOrNull().orEmpty())
        anterior.visibility = if (itens.size > 1) VISIBLE else GONE
        proximo.visibility = anterior.visibility
        posicao.text = if (itens.size > 1) context.getString(R.string.banner_posicao, selecionado + 1, itens.size)
            else context.getString(R.string.banner_detalhes)
        posicao.setOnClickListener { abrirDetalhes() }
        posicao.minHeight = context.dp(48)
        postDelayed(vencer, itens.minOf { it.dados.expiraEmMs } - agora)
        val acessibilidade = context.getSystemService(AccessibilityManager::class.java)
        if (itens.size > 1 && dialogo == null && ValueAnimator.areAnimatorsEnabled() &&
            acessibilidade?.isTouchExplorationEnabled != true) postDelayed(trocar, 8_000)
    }

    private fun abrirDetalhes() {
        val item = atual?.dados ?: return
        if (item.expiraEmMs <= SystemClock.elapsedRealtime()) return exibir(0)
        removeCallbacks(trocar)
        val mensagem = buildString {
            if (item.vagas.isNotEmpty()) appendLine(item.vagas.joinToString("\n")).appendLine()
            appendLine(context.getString(R.string.banner_jornadas))
            append(item.jornadas.joinToString("\n"))
        }
        dialogo = AlertDialog.Builder(context)
            .setTitle(item.empresa.ifBlank { context.getString(R.string.banner_vagas) })
            .setMessage(mensagem)
            .setPositiveButton(android.R.string.ok, null)
            .setOnDismissListener {
                dialogo = null
                if (isAttachedToWindow) exibir(0)
            }.show()
    }
}
