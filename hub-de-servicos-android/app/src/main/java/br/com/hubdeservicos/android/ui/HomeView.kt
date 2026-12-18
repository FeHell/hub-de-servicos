package br.com.hubdeservicos.android.ui

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.Usuario

internal class HomeView(
    context: Context, usuario: Usuario, estado: Estado, abrirPerfil: () -> Unit,
    localizacao: LocalizacaoUi, atualizarLocalizacao: () -> Unit, abrirTela: (Tela) -> Unit,
    banners: BannersHome? = null, gavetaAberta: () -> Boolean = { false }
) :
    LinearLayout(context) {

    init {
        orientation = VERTICAL
        val serifa = Typeface.create("serif", Typeface.BOLD)
        adicionar(context.texto(context.getString(R.string.saudacao, estado.perfil?.nome ?: usuario.email), 30, R.color.gastro_oliva, serifa)
            .apply { isAccessibilityHeading = true })

        adicionar(LocalizacaoHomeView(context, localizacao, estado.perfil?.municipio, !estado.carregando, atualizarLocalizacao), 14)
        val modo = estado.modoHome()
        val tituloPainel = when (modo) {
            ModoHome.EMPRESA -> R.string.home_chamada_empresa
            ModoHome.TRABALHADOR -> R.string.home_chamada_trabalhador
            else -> R.string.home_chamada
        }
        val descricaoPainel = when (modo) {
            ModoHome.EMPRESA -> R.string.home_painel_empresa_descricao
            ModoHome.TRABALHADOR -> R.string.home_painel_trabalhador_descricao
            ModoHome.AMBOS -> R.string.home_painel_ambos_descricao
            else -> null
        }
        val apresentacao = LinearLayout(context).apply {
            orientation = VERTICAL
            clipToOutline = true
            background = context.superficie(R.color.gastro_oliva_escuro, 18)
            addView(ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageResource(R.drawable.gastro_cozinha)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LayoutParams(-1, context.dp(188)))
            val textos = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(context.dp(18), context.dp(14), context.dp(18), context.dp(16))
                adicionar(context.texto(context.getString(tituloPainel), 24, R.color.gastro_papel, serifa))
                descricaoPainel?.let {
                    adicionar(context.texto(context.getString(it), 15, R.color.gastro_papel), 6)
                }
            }
            addView(textos)
        }
        if (banners != null && (modo == ModoHome.TRABALHADOR || modo == ModoHome.AMBOS)) {
            adicionar(BannerHomeView(context, apresentacao, banners, gavetaAberta), 20)
        } else adicionar(apresentacao, 20)
        // Acesso a "Conta que vou receber" temporariamente oculto: o botão não é exibido a princípio.
        // if (estado.podeAcessar(Tela.CREDENCIAMENTO)) {
        //     adicionar(context.botaoCadastro(R.string.credenciamento_titulo, !estado.carregando, false) {
        //         abrirTela(Tela.CREDENCIAMENTO)
        //     }, 12)
        // }
        if (estado.podeAcessar(Tela.ENCONTRAR_TRABALHADOR)) {
            adicionar(context.botaoEncontrarTrabalhador(!estado.carregando) {
                abrirTela(Tela.ENCONTRAR_TRABALHADOR)
            }, 20)
        }
        (estado.erroPerfil ?: estado.erro?.let(context::getString))?.let { erro ->
            adicionar(context.texto(erro, 15, R.color.gastro_erro)
                .apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }, 12)
        }
        adicionar(context.botaoCadastro(R.string.perfil_titulo, !estado.carregando, false, abrirPerfil),
            if (estado.podeAcessar(Tela.ENCONTRAR_TRABALHADOR)) 12 else 20)
    }
}

private fun Context.botaoEncontrarTrabalhador(habilitado: Boolean, acao: () -> Unit) =
    LinearLayout(this).apply {
        val ctx = this@botaoEncontrarTrabalhador
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = ctx.dp(84)
        setPadding(ctx.dp(16), ctx.dp(14), ctx.dp(14), ctx.dp(14))
        background = ctx.acaoVisual(R.color.gastro_oliva, 18)
        isEnabled = habilitado
        isFocusable = true
        isClickable = true
        alpha = if (habilitado) 1f else 0.55f
        val titulo = ctx.getString(R.string.encontrar_trabalhador_titulo)
        val descricao = ctx.getString(R.string.encontrar_trabalhador_home_descricao)
        contentDescription = "$titulo. $descricao"
        accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = Button::class.java.name
            }
        }
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_encontrar_trabalhador)
            background = ctx.superficie(R.color.gastro_terracota, 14)
            setPadding(ctx.dp(11), ctx.dp(11), ctx.dp(11), ctx.dp(11))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(ctx.dp(48), ctx.dp(48)))
        val textos = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            addView(ctx.texto(titulo, 19, R.color.gastro_papel, Typeface.DEFAULT_BOLD))
            addView(ctx.texto(descricao, 14, R.color.gastro_terracota_clara),
                LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = ctx.dp(3)
                })
        }
        addView(textos, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = ctx.dp(12)
            marginEnd = ctx.dp(8)
        })
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_avancar)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(ctx.dp(22), ctx.dp(22)))
        setOnClickListener { if (isEnabled) acao() }
    }
