package br.com.hubdeservicos.android.ui

import android.content.Context
import android.graphics.Typeface
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.PapelUsuario
import br.com.hubdeservicos.android.auth.Usuario

internal class HomeView(
    context: Context, usuario: Usuario, estado: Estado, abrirPerfil: () -> Unit, sair: () -> Unit,
    selecionar: (PapelUsuario, Boolean) -> Unit,
    localizacao: LocalizacaoUi, atualizarLocalizacao: () -> Unit, abrirTela: (Tela) -> Unit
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
        adicionar(apresentacao, 20)
        adicionar(PreferenciasHomeView(context, estado, selecionar), 20)
        // Acesso a "Conta que vou receber" temporariamente oculto: o botão não é exibido a princípio.
        // if (estado.podeAcessar(Tela.CREDENCIAMENTO)) {
        //     adicionar(context.botaoCadastro(R.string.credenciamento_titulo, !estado.carregando, false) {
        //         abrirTela(Tela.CREDENCIAMENTO)
        //     }, 12)
        // }
        if (estado.podeAcessar(Tela.ENCONTRAR_TRABALHADOR)) {
            adicionar(context.botaoCadastro(R.string.encontrar_trabalhador_titulo, !estado.carregando) {
                abrirTela(Tela.ENCONTRAR_TRABALHADOR)
            }, 12)
        }
        if (estado.podeAcessar(Tela.LOCALIZACAO_VAGA)) {
            adicionar(context.botaoCadastro(R.string.localizacao_vaga_botao, !estado.carregando, false) {
                abrirTela(Tela.LOCALIZACAO_VAGA)
            }, 12)
            estado.localizacaoVaga?.let { local ->
                adicionar(context.texto(
                    context.getString(R.string.localizacao_vaga_resumo, resumirEndereco(local.rotulo)),
                    14, R.color.gastro_texto_suave
                ).apply { maxLines = 2 }, 6)
            }
        }
        if (estado.podeAcessar(Tela.CARTAO_CREDITO)) {
            adicionar(context.botaoCadastro(R.string.cartao_credito_titulo, !estado.carregando, false) {
                abrirTela(Tela.CARTAO_CREDITO)
            }, 12)
        }
        (estado.erroPerfil ?: estado.erro?.let(context::getString))?.let { erro ->
            adicionar(context.texto(erro, 15, R.color.gastro_erro)
                .apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }, 12)
        }
        adicionar(PendenciasCadastroView(context, estado.perfil, !estado.carregando, abrirPerfil), 16)

        adicionar(Button(context).apply {
            setText(R.string.sair)
            minimumHeight = context.dp(48)
            isAllCaps = false
            setTextColor(context.getColor(R.color.gastro_oliva))
            background = context.acaoVisual(R.color.gastro_terracota_clara, 12)
            isEnabled = !estado.carregando
            alpha = if (isEnabled) 1f else 0.55f
            setOnClickListener { sair() }
        }, 20)
    }
}
