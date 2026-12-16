package br.com.hubdeservicos.android.ui

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.CartaoSeguro
import br.com.hubdeservicos.android.auth.ConfiguracaoAnuncio
import br.com.hubdeservicos.android.auth.FormaPagamentoAnuncio
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors

// Fluxo de divulgação com cobrança no backend pelo cartão salvo da empresa.
internal class EncontrarTrabalhadorView(
    context: Context,
    private val estado: Estado,
    private val voltar: () -> Unit,
    private val guardarRascunho: (RascunhoAnuncio) -> Unit,
    private val abrirCadastroCartao: () -> Unit,
    private val abrirMeuCadastro: () -> Unit,
    private val pagarAnuncio: (RascunhoAnuncio) -> Unit,
    private val consultarPagamento: (String) -> Unit,
    private val alterarFormaPagamento: (FormaPagamentoAnuncio) -> Unit
) : LinearLayout(context) {
    private val precificacao: ConfiguracaoAnuncio = requireNotNull(estado.configuracaoAnuncio)
    private val vagasSelecionadas = estado.anuncio.vagas.toMutableSet()
    private val vagasPersonalizadas = estado.anuncio.vagasPersonalizadas.toMutableList()
    private var pushSelecionado = estado.anuncio.push
    private val datasPush = estado.anuncio.datasPush.toMutableList()
    private var bannerSelecionado = estado.anuncio.banner
    private var periodosBanner = estado.anuncio.periodosBanner
        .coerceIn(1, precificacao.maximoPeriodosBanner)
    private var inicioBanner: LocalDateTime? = estado.anuncio.inicioBanner
    private var formaPagamento = estado.anuncio.formaPagamento
    private val cartoes: List<CartaoSeguro> = estado.cartoes
    private val cartoesCarregados: Boolean = estado.cartoesCarregados
    private val nomeEmpresa: String = estado.perfil?.nome?.trim().orEmpty()
    private var cartaoSelecionadoId: String? = estado.anuncio.cartaoId
        ?.takeIf { id -> cartoes.any { it.id == id } }
        ?: cartoes.firstOrNull()?.id

    private val formatoDataHora =
        DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", Locale.forLanguageTag("pt-BR"))

    private val listaVagas = LinearLayout(context).apply { orientation = VERTICAL }
    private val campoPersonalizada = context.entrada(
        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS,
        context.getString(R.string.vaga_personalizada_hint)
    ).apply { filters = arrayOf(InputFilter.LengthFilter(40)) }
    private val secaoDatasPush = LinearLayout(context).apply { orientation = VERTICAL }
    private val listaDatasPush = LinearLayout(context).apply { orientation = VERTICAL }
    private val seletorBanner = LinearLayout(context).apply {
        orientation = VERTICAL
        background = context.superficie(R.color.gastro_fundo, 12, R.color.gastro_linha)
        setPadding(context.dp(14), context.dp(10), context.dp(14), context.dp(10))
        visibility = if (bannerSelecionado) View.VISIBLE else View.GONE
    }
    private val duracaoBanner = context.texto("", 16, R.color.gastro_texto, Typeface.DEFAULT_BOLD).apply {
        textAlignment = View.TEXT_ALIGNMENT_CENTER
        minimumWidth = context.dp(80)
    }
    private val botaoMenosBanner = botaoPasso("-") { alterarPeriodoBanner(-1) }
    private val botaoMaisBanner = botaoPasso("+") { alterarPeriodoBanner(1) }
    private val botaoInicioBanner = context.botaoCadastro(R.string.banner_inicio_escolher, true, false) {
        escolherInicioBanner()
    }
    private val resumoVagas = context.texto("", 15, R.color.gastro_texto, Typeface.DEFAULT_BOLD)
    private val resumoPush = context.texto("", 15, R.color.gastro_texto_suave)
    private val resumoBanner = context.texto("", 15, R.color.gastro_texto_suave)
    private val totalValor = context.texto("", 20, R.color.gastro_oliva, Typeface.DEFAULT_BOLD)
    private val dica = context.texto("", 14, R.color.gastro_terracota)
        .apply { visibility = View.GONE }
    private val botaoConfirmar: Button = context.botaoCadastro(R.string.anuncio_confirmar, false) { confirmar() }

    private val secaoCartao = LinearLayout(context).apply { orientation = VERTICAL }
    private val seletorFormaPagamento = LinearLayout(context).apply { orientation = VERTICAL }
    private val secaoPix = LinearLayout(context).apply {
        orientation = VERTICAL
        visibility = View.GONE
    }
    private val secaoQrPix = LinearLayout(context).apply {
        orientation = VERTICAL
        visibility = View.GONE
        background = context.superficie(R.color.gastro_fundo, 12, R.color.gastro_linha)
        setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
    }
    private val imagemQrPix = ImageView(context).apply {
        contentDescription = context.getString(R.string.pix_qr_descricao)
        scaleType = ImageView.ScaleType.FIT_CENTER
        setBackgroundColor(context.getColor(R.color.gastro_papel))
        setPadding(context.dp(8), context.dp(8), context.dp(8), context.dp(8))
        visibility = View.GONE
    }
    private val secaoEnderecoCobranca = LinearLayout(context).apply {
        orientation = VERTICAL
        background = context.superficie(R.color.gastro_fundo, 12, R.color.gastro_linha)
        setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
    }
    private val resultadoPagamento = context.texto("", 14, R.color.gastro_oliva)
        .apply {
            visibility = View.GONE
            setTextIsSelectable(true)
        }

    init {
        orientation = VERTICAL
        background = context.superficie(R.color.gastro_papel, 18, R.color.gastro_linha)
        setPadding(context.dp(18), context.dp(18), context.dp(18), context.dp(18))
        if (pushSelecionado && datasPush.isEmpty()) datasPush.add(primeiroHorarioPush())
        if (bannerSelecionado && inicioBanner == null) inicioBanner = primeiroHorarioBanner()

        adicionar(context.texto(context.getString(R.string.encontrar_trabalhador_titulo), 27,
            R.color.gastro_oliva, Typeface.create("serif", Typeface.BOLD))
            .apply { isAccessibilityHeading = true })
        adicionar(context.texto(context.getString(R.string.encontrar_trabalhador_descricao), 16,
            R.color.gastro_texto), 10)
        (estado.erroPerfil ?: estado.erro?.let(context::getString))?.let {
            adicionar(context.texto(it, 14, R.color.gastro_erro).apply {
                setTextIsSelectable(true)
            }, 10)
        }

        tituloSecao(R.string.vaga_tipo_titulo, 20)
        adicionar(context.texto(context.getString(R.string.vaga_tipo_ajuda), 14,
            R.color.gastro_texto_suave), 4)
        for (recurso in VAGAS_SUGERIDAS_ANUNCIO) {
            val rotulo = context.getString(recurso)
            adicionarVagaNaLista(rotulo, rotulo in vagasSelecionadas)
        }
        for (rotulo in vagasPersonalizadas) {
            adicionarVagaNaLista(rotulo, rotulo in vagasSelecionadas)
        }
        adicionar(listaVagas, 10)
        val linhaPersonalizada = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(campoPersonalizada, LayoutParams(0, -2, 1f).apply { marginEnd = context.dp(8) })
            addView(context.botaoCadastro(R.string.vaga_personalizada_adicionar, true, false) {
                adicionarPersonalizada()
            })
        }
        adicionar(linhaPersonalizada, 10)

        tituloSecao(R.string.divulgacao_titulo, 24)
        adicionar(linhaAlternavel(
            context.getString(R.string.divulgacao_push_titulo),
            context.getString(R.string.divulgacao_push_descricao,
                MascaraMoeda.formato(precificacao.precoPushPorData)),
            pushSelecionado
        ) { selecionado ->
            pushSelecionado = selecionado
            if (selecionado && datasPush.isEmpty()) datasPush.add(primeiroHorarioPush())
            secaoDatasPush.visibility = if (selecionado) View.VISIBLE else View.GONE
            renderizarDatasPush()
            salvar()
            atualizarResumo()
        }, 10)
        montarSecaoDatasPush()
        adicionar(secaoDatasPush, 8)
        adicionar(linhaAlternavel(
            context.getString(R.string.divulgacao_banner_titulo),
            context.getString(R.string.divulgacao_banner_descricao,
                MascaraMoeda.formato(precificacao.precoBannerPorPeriodo), precificacao.horasPorPeriodoBanner),
            bannerSelecionado
        ) { selecionado ->
            bannerSelecionado = selecionado
            if (selecionado && inicioBanner == null) inicioBanner = primeiroHorarioBanner()
            seletorBanner.visibility = if (selecionado) View.VISIBLE else View.GONE
            atualizarInicioBanner()
            salvar()
            atualizarResumo()
        }, 8)
        val linhaDuracao = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(context.texto(context.getString(R.string.divulgacao_banner_periodo_rotulo), 15,
                R.color.gastro_texto, Typeface.DEFAULT_BOLD), LayoutParams(0, -2, 1f))
            addView(botaoMenosBanner)
            addView(duracaoBanner, LayoutParams(-2, -2).apply {
                marginStart = context.dp(8)
                marginEnd = context.dp(8)
            })
            addView(botaoMaisBanner)
        }
        seletorBanner.addView(linhaDuracao)
        seletorBanner.adicionar(context.texto(context.getString(R.string.banner_inicio_rotulo), 15,
            R.color.gastro_texto, Typeface.DEFAULT_BOLD), 12)
        seletorBanner.addView(botaoInicioBanner, LayoutParams(-1, -2).apply { topMargin = context.dp(6) })
        adicionar(seletorBanner, 8)

        tituloSecao(R.string.anuncio_total_titulo, 24)
        val cartaoTotal = LinearLayout(context).apply {
            orientation = VERTICAL
            background = context.superficie(R.color.gastro_fundo, 14, R.color.gastro_linha)
            setPadding(context.dp(14), context.dp(14), context.dp(14), context.dp(14))
            adicionar(resumoVagas)
            adicionar(resumoPush, 6)
            adicionar(resumoBanner, 6)
            addView(View(context).apply {
                setBackgroundColor(context.getColor(R.color.gastro_linha))
            }, LayoutParams(-1, context.dp(1)).apply {
                topMargin = context.dp(10)
                bottomMargin = context.dp(10)
            })
            adicionar(totalValor)
        }
        adicionar(cartaoTotal, 10)

        tituloSecao(R.string.pagamento_titulo, 24)
        adicionar(seletorFormaPagamento, 10)
        adicionar(secaoCartao, 12)
        montarSecaoPix()
        adicionar(secaoPix, 8)
        adicionar(secaoQrPix, 8)
        adicionar(secaoEnderecoCobranca, 8)
        renderizarEnderecoCobranca()
        adicionar(resultadoPagamento, 8)

        adicionar(dica, 14)
        adicionar(botaoConfirmar, 8)
        adicionar(context.botaoCadastro(R.string.perfil_voltar, true, false, voltar), 8)
        atualizarSeletorBanner()
        atualizarInicioBanner()
        renderizarSeletorPagamento()
        atualizarPagamento()
        atualizarResumo()
    }

    private fun montarSecaoDatasPush() {
        secaoDatasPush.apply {
            adicionar(context.texto(context.getString(R.string.push_datas_titulo), 15,
                R.color.gastro_texto, Typeface.DEFAULT_BOLD))
            adicionar(context.texto(context.getString(R.string.push_datas_ajuda), 13,
                R.color.gastro_texto_suave), 4)
            addView(listaDatasPush, LayoutParams(-1, -2).apply { topMargin = context.dp(8) })
            adicionar(context.botaoCadastro(R.string.push_adicionar_data, true, false) {
                adicionarDataPush()
            }, 8)
            visibility = if (pushSelecionado) View.VISIBLE else View.GONE
        }
        renderizarDatasPush()
    }

    private fun tituloSecao(recurso: Int, margem: Int) {
        adicionar(context.texto(context.getString(recurso), 18, R.color.gastro_oliva,
            Typeface.DEFAULT_BOLD).apply { isAccessibilityHeading = true }, margem)
    }

    private fun adicionarVagaNaLista(rotulo: String, selecionada: Boolean) {
        val margem = if (listaVagas.childCount == 0) 0 else 8
        listaVagas.adicionar(linhaAlternavel(rotulo, null, selecionada) { marcado ->
            alternarVaga(rotulo, marcado)
        }, margem)
    }

    private fun alternarVaga(rotulo: String, selecionada: Boolean) {
        if (selecionada) vagasSelecionadas.add(rotulo) else vagasSelecionadas.remove(rotulo)
        salvar()
        atualizarResumo()
    }

    private fun adicionarPersonalizada() {
        val rotulo = campoPersonalizada.text.toString().trim().replace(Regex("\\s+"), " ")
        if (rotulo.isEmpty()) {
            campoPersonalizada.error = context.getString(R.string.vaga_personalizada_vazia)
            campoPersonalizada.requestFocus()
            return
        }
        val rotulosExistentes = VAGAS_SUGERIDAS_ANUNCIO.map { context.getString(it) } + vagasPersonalizadas
        if (rotulosExistentes.any { it.equals(rotulo, ignoreCase = true) }) {
            campoPersonalizada.error = context.getString(R.string.vaga_personalizada_duplicada)
            campoPersonalizada.requestFocus()
            return
        }
        campoPersonalizada.error = null
        vagasPersonalizadas.add(rotulo)
        adicionarVagaNaLista(rotulo, selecionada = true)
        campoPersonalizada.text.clear()
        alternarVaga(rotulo, selecionada = true)
    }

    private fun agora() = LocalDateTime.now().withSecond(0).withNano(0)

    private fun primeiroHorarioPush() = LocalDateTime.now().plusMinutes(10).withSecond(0).withNano(0)

    private fun primeiroHorarioBanner() = primeiroHorarioPush()

    private fun formatar(data: LocalDateTime) = formatoDataHora.format(data)

    private fun escolherDataHora(inicial: LocalDateTime?, aoEscolher: (LocalDateTime) -> Unit) {
        val base = inicial ?: agora()
        DatePickerDialog(context, { _, ano, mes, dia ->
            TimePickerDialog(context, { _, hora, minuto ->
                aoEscolher(LocalDateTime.of(ano, mes + 1, dia, hora, minuto))
            }, base.hour, base.minute, true).show()
        }, base.year, base.monthValue - 1, base.dayOfMonth).show()
    }

    private fun adicionarDataPush() {
        escolherDataHora(null) { escolhida ->
            datasPush.add(escolhida)
            datasPush.sort()
            renderizarDatasPush()
            salvar()
            atualizarResumo()
        }
    }

    private fun renderizarDatasPush() {
        listaDatasPush.removeAllViews()
        datasPush.sorted().forEach { data ->
            listaDatasPush.adicionar(LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = context.superficie(R.color.gastro_fundo, 12, R.color.gastro_linha)
                setPadding(context.dp(12), context.dp(8), context.dp(12), context.dp(8))
                addView(context.texto(formatar(data), 15, R.color.gastro_texto, Typeface.DEFAULT_BOLD),
                    LayoutParams(0, -2, 1f))
                addView(context.botaoCadastro(R.string.push_remover_data, true, false) {
                    datasPush.remove(data)
                    renderizarDatasPush()
                    salvar()
                    atualizarResumo()
                }, LayoutParams(-2, -2).apply { marginStart = context.dp(8) })
            }, if (listaDatasPush.childCount == 0) 0 else 8)
        }
    }

    private fun escolherInicioBanner() {
        escolherDataHora(inicioBanner) { escolhida ->
            inicioBanner = escolhida
            atualizarInicioBanner()
            salvar()
            atualizarResumo()
        }
    }

    private fun atualizarInicioBanner() {
        botaoInicioBanner.text = inicioBanner?.let {
            context.getString(R.string.banner_inicio_valor, formatar(it))
        } ?: context.getString(R.string.banner_inicio_escolher)
    }

    private fun botaoPasso(rotulo: String, acao: () -> Unit) = Button(context).apply {
        text = rotulo
        textSize = 18f
        isAllCaps = false
        minimumWidth = context.dp(48)
        minimumHeight = context.dp(48)
        setTextColor(context.getColor(R.color.gastro_oliva))
        background = context.acaoVisual(R.color.gastro_terracota_clara, 12)
        setOnClickListener { acao() }
    }

    private fun alterarPeriodoBanner(delta: Int) {
        val novo = (periodosBanner + delta).coerceIn(1, precificacao.maximoPeriodosBanner)
        if (novo == periodosBanner) return
        periodosBanner = novo
        atualizarSeletorBanner()
        salvar()
        atualizarResumo()
    }

    private fun atualizarSeletorBanner() {
        duracaoBanner.text = context.getString(R.string.divulgacao_banner_duracao,
            periodosBanner * precificacao.horasPorPeriodoBanner)
        val podeDiminuir = periodosBanner > 1
        botaoMenosBanner.isEnabled = podeDiminuir
        botaoMenosBanner.alpha = if (podeDiminuir) 1f else 0.55f
        val podeAumentar = periodosBanner < precificacao.maximoPeriodosBanner
        botaoMaisBanner.isEnabled = podeAumentar
        botaoMaisBanner.alpha = if (podeAumentar) 1f else 0.55f
    }

    private fun totalAtual() =
        PrecificacaoAnuncio.total(precificacao, pushSelecionado, datasPush.size, bannerSelecionado, periodosBanner)

    private fun atualizarPagamento() {
        secaoCartao.visibility = if (formaPagamento == FormaPagamentoAnuncio.CARTAO_CREDITO)
            View.VISIBLE else View.GONE
        secaoPix.visibility = if (formaPagamento == FormaPagamentoAnuncio.PIX) View.VISIBLE else View.GONE
        if (formaPagamento == FormaPagamentoAnuncio.CARTAO_CREDITO) renderizarCartao()
        val pagamento = estado.pagamentoAnuncio
        resultadoPagamento.visibility = if (pagamento == null) View.GONE else View.VISIBLE
        if (pagamento != null) {
            val situacao = when (pagamento.status) {
                "PAGO" -> if (pagamento.formaPagamento == FormaPagamentoAnuncio.PIX) {
                    context.getString(R.string.pagamento_sucesso_pix,
                        MascaraMoeda.formato(BigDecimal.valueOf(pagamento.totalCentavos, 2)))
                } else {
                    context.getString(R.string.anuncio_pagamento_aprovado,
                        MascaraMoeda.formato(BigDecimal.valueOf(pagamento.totalCentavos, 2)),
                        pagamento.bandeira, pagamento.ultimosQuatro)
                }
                else -> pagamento.mensagem
            }
            resultadoPagamento.text = "$situacao\n${context.getString(R.string.pagamento_referencia, pagamento.id)}"
            resultadoPagamento.setTextColor(context.getColor(when (pagamento.status) {
                "PAGO" -> R.color.gastro_oliva
                "RECUSADO", "ERRO" -> R.color.gastro_erro
                else -> R.color.gastro_texto
            }))
        }
        renderizarQrPix(pagamento)
        botaoConfirmar.text = context.getString(when (pagamento?.status) {
            "PAGO" -> R.string.pagamento_confirmado
            "PENDENTE", "PROCESSANDO" -> R.string.pagamento_consultar
            "INDETERMINADO" -> R.string.pagamento_verificar
            "RECUSADO", "ERRO" -> R.string.pagamento_tentar_novamente
            else -> if (formaPagamento == FormaPagamentoAnuncio.PIX)
                R.string.pix_gerar else R.string.anuncio_confirmar
        })
    }

    private fun montarSecaoPix() {
        secaoPix.adicionar(context.texto(context.getString(R.string.pix_documento_rotulo), 15,
            R.color.gastro_texto, Typeface.DEFAULT_BOLD))
        secaoPix.adicionar(context.texto(context.getString(R.string.pix_documento_ajuda), 13,
            R.color.gastro_texto_suave), 4)
        val documento = estado.perfil?.documentoPagador.orEmpty()
        if (documentoCredenciamentoValido(documento)) {
            secaoPix.adicionar(context.texto(MascaraCartao.documento(documento), 15,
                R.color.gastro_oliva, Typeface.DEFAULT_BOLD), 6)
            secaoPix.adicionar(context.texto(context.getString(R.string.pix_documento_cadastro_ok), 13,
                R.color.gastro_texto_suave), 2)
        } else {
            secaoPix.adicionar(context.texto(context.getString(R.string.pix_documento_cadastro_pendente), 13,
                R.color.gastro_erro), 4)
            secaoPix.adicionar(context.botaoCadastro(R.string.pix_documento_editar_cadastro, true, false) {
                salvar()
                abrirMeuCadastro()
            }, 8)
        }
    }

    private fun renderizarSeletorPagamento() {
        seletorFormaPagamento.removeAllViews()
        seletorFormaPagamento.adicionar(context.texto(context.getString(R.string.pagamento_forma_rotulo),
            15, R.color.gastro_texto, Typeface.DEFAULT_BOLD))
        val pagamentoEmAberto = estado.pagamentoAnuncio?.status in
            setOf("PROCESSANDO", "PENDENTE", "INDETERMINADO")
        val pixAberto = pagamentoEmAberto &&
            estado.pagamentoAnuncio?.formaPagamento == FormaPagamentoAnuncio.PIX
        listOf(
            FormaPagamentoAnuncio.CARTAO_CREDITO to R.string.pagamento_forma_cartao,
            FormaPagamentoAnuncio.PIX to R.string.pagamento_forma_pix
        ).forEach { (forma, rotulo) ->
            val (linha, _) = linhaOpcao(context.getString(rotulo), null,
                { formaPagamento == forma }) {
                if (formaPagamento == forma) return@linhaOpcao
                if (pixAberto && forma == FormaPagamentoAnuncio.CARTAO_CREDITO) {
                    AlertDialog.Builder(context)
                        .setTitle(R.string.pix_trocar_forma_titulo)
                        .setMessage(R.string.pix_trocar_forma_confirmacao)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.pix_trocar_forma_confirmar) { _, _ ->
                            alterarFormaPagamento(forma)
                        }
                        .show()
                    return@linhaOpcao
                }
                if (pagamentoEmAberto) return@linhaOpcao
                formaPagamento = forma
                salvar()
                renderizarSeletorPagamento()
                atualizarPagamento()
                atualizarResumo()
            }
            if (pagamentoEmAberto && !(pixAberto && forma == FormaPagamentoAnuncio.CARTAO_CREDITO)) {
                linha.isEnabled = false
                linha.alpha = if (formaPagamento == forma) 1f else 0.55f
            }
            seletorFormaPagamento.adicionar(linha, 6)
        }
    }

    private fun renderizarQrPix(pagamento: br.com.hubdeservicos.android.auth.PagamentoAnuncioResultado?) {
        secaoQrPix.removeAllViews()
        imagemQrPix.visibility = View.GONE
        val codigo = pagamento?.takeIf {
            it.formaPagamento == FormaPagamentoAnuncio.PIX &&
                it.status in setOf("PENDENTE", "PROCESSANDO", "INDETERMINADO")
        }?.qrCode?.takeIf(String::isNotBlank)
        if (codigo == null) {
            secaoQrPix.visibility = View.GONE
            return
        }
        secaoQrPix.visibility = View.VISIBLE
        secaoQrPix.adicionar(context.texto(context.getString(R.string.pix_qr_instrucao), 14,
            R.color.gastro_texto))
        pagamento.qrCodeUrl?.let { carregarImagemQr(it) }
        if (imagemQrPix.visibility == View.VISIBLE || pagamento.qrCodeUrl != null) {
            secaoQrPix.addView(imagemQrPix, LayoutParams(context.dp(220), context.dp(220)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = context.dp(8)
            })
        }
        secaoQrPix.adicionar(context.texto(context.getString(R.string.pix_codigo_rotulo), 14,
            R.color.gastro_texto, Typeface.DEFAULT_BOLD), 8)
        secaoQrPix.adicionar(context.texto(codigo, 13, R.color.gastro_texto).apply {
            setTextIsSelectable(true)
            contentDescription = context.getString(R.string.pix_codigo_descricao)
        }, 4)
        pagamento.expiraEm?.let { valor ->
            val expiracao = runCatching { Instant.parse(valor).atZone(java.time.ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR")))
            }.getOrNull()
            expiracao?.let {
                secaoQrPix.adicionar(context.texto(context.getString(R.string.pix_expira_em, it), 13,
                    R.color.gastro_texto_suave), 6)
            }
        }
        secaoQrPix.adicionar(context.botaoCadastro(R.string.pix_codigo_copiar, true, false) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.pix_codigo_rotulo), codigo))
            Toast.makeText(context, R.string.pix_codigo_copiado, Toast.LENGTH_SHORT).show()
        }, 8)
    }

    private fun carregarImagemQr(url: String) {
        val uri = runCatching { URI(url) }.getOrNull() ?: return
        if (uri.scheme != "https" || uri.host != "api.pagar.me") return
        imagemQrPix.tag = url
        CarregadorQrPix.carregar(url) { bitmap ->
            imagemQrPix.post {
                if (imagemQrPix.tag == url && bitmap != null) {
                    imagemQrPix.setImageBitmap(bitmap)
                    imagemQrPix.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun renderizarCartao() {
        secaoCartao.removeAllViews()
        if (!cartoesCarregados) {
            secaoCartao.adicionar(context.texto(context.getString(R.string.cartao_carregando), 14,
                R.color.gastro_texto_suave))
            return
        }
        if (cartoes.isEmpty()) {
            secaoCartao.adicionar(context.texto(context.getString(R.string.cartao_sem_cartoes), 14,
                R.color.gastro_texto_suave))
            secaoCartao.adicionar(context.botaoCadastro(R.string.cartao_cadastrar, true, false) {
                salvar()
                abrirCadastroCartao()
            }, 8)
            return
        }
        val selecionado = cartoes.firstOrNull { it.id == cartaoSelecionadoId } ?: cartoes.first()
        secaoCartao.adicionar(LinearLayout(context).apply {
            orientation = VERTICAL
            background = context.superficie(R.color.gastro_fundo, 12, R.color.gastro_linha)
            setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
            adicionar(context.texto(context.getString(R.string.cartao_credito_final,
                selecionado.bandeira, selecionado.ultimosQuatro), 16, R.color.gastro_texto,
                Typeface.DEFAULT_BOLD))
            adicionar(context.botaoCadastro(R.string.cartao_trocar, true, false) {
                escolherCartao()
            }, 8)
        })
    }

    private fun escolherCartao() {
        val rotulos = cartoes.map {
            context.getString(R.string.cartao_credito_final, it.bandeira, it.ultimosQuatro)
        } + context.getString(R.string.cartao_cadastrar_outro)
        AlertDialog.Builder(context)
            .setTitle(R.string.cartao_escolher_titulo)
            .setItems(rotulos.toTypedArray()) { _, indice ->
                if (indice == cartoes.size) {
                    salvar()
                    abrirCadastroCartao()
                } else {
                    cartaoSelecionadoId = cartoes[indice].id
                    salvar()
                    renderizarCartao()
                    atualizarResumo()
                }
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun rascunhoAtual() = RascunhoAnuncio(
        vagas = vagasSelecionadas.toSet(),
        vagasPersonalizadas = vagasPersonalizadas.toList(),
        push = pushSelecionado,
        datasPush = datasPush.toList(),
        banner = bannerSelecionado,
        periodosBanner = periodosBanner,
        inicioBanner = inicioBanner,
        cartaoId = cartaoSelecionadoId,
        formaPagamento = formaPagamento,
        idempotenciaPagamento = estado.anuncio.idempotenciaPagamento
    )

    private fun renderizarEnderecoCobranca() {
        secaoEnderecoCobranca.removeAllViews()
        secaoEnderecoCobranca.adicionar(context.texto(
            context.getString(R.string.anuncio_endereco_titulo), 16,
            R.color.gastro_texto, Typeface.DEFAULT_BOLD))
        val endereco = estado.perfil?.enderecoCobranca?.takeIf { it.valido() }
        if (endereco == null) {
            secaoEnderecoCobranca.adicionar(context.texto(
                context.getString(R.string.anuncio_endereco_cadastro_pendente), 14,
                R.color.gastro_texto_suave), 4)
            secaoEnderecoCobranca.adicionar(context.botaoCadastro(
                R.string.anuncio_endereco_ir_cadastro, true, false) {
                salvar()
                abrirMeuCadastro()
            }, 8)
        } else {
            val cep = endereco.cep.filter(Char::isDigit).let { digitos ->
                if (digitos.length == 8) digitos.take(5) + "-" + digitos.drop(5) else digitos
            }
            val complemento = endereco.complemento.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
            secaoEnderecoCobranca.adicionar(context.texto(
                "${endereco.logradouro}, ${endereco.numero}$complemento\n" +
                    "${endereco.bairro} · ${endereco.cidade}/${endereco.uf}\nCEP $cep",
                14, R.color.gastro_texto_suave), 4)
            secaoEnderecoCobranca.adicionar(context.botaoCadastro(
                R.string.perfil_endereco_editar, true, false) {
                salvar()
                abrirMeuCadastro()
            }, 8)
        }
    }

    private fun atualizarResumo() {
        val totalPush = PrecificacaoAnuncio.pushTotal(precificacao, pushSelecionado, datasPush.size)
        val totalBanner = PrecificacaoAnuncio.bannerTotal(precificacao, bannerSelecionado, periodosBanner)
        val total = totalPush.add(totalBanner)
        resumoVagas.text = if (vagasSelecionadas.isEmpty()) {
            if (nomeEmpresa.isEmpty()) context.getString(R.string.anuncio_resumo_vagas_padrao_sem_nome)
            else context.getString(R.string.anuncio_resumo_vagas_padrao, nomeEmpresa)
        } else {
            context.getString(R.string.anuncio_resumo_vagas,
                vagasSelecionadas.sorted().joinToString(", "))
        }
        resumoPush.visibility = if (pushSelecionado) View.VISIBLE else View.GONE
        resumoPush.text = context.getString(R.string.anuncio_resumo_push, datasPush.size,
            MascaraMoeda.formato(totalPush))
        resumoBanner.visibility = if (bannerSelecionado) View.VISIBLE else View.GONE
        resumoBanner.text = context.getString(R.string.anuncio_resumo_banner,
            periodosBanner * precificacao.horasPorPeriodoBanner,
            MascaraMoeda.formato(totalBanner))
        totalValor.text = context.getString(R.string.anuncio_total, MascaraMoeda.formato(total))
        val enderecoCobrancaValido = estado.perfil?.enderecoCobranca?.valido() == true
        val documentoPagadorValido = documentoCredenciamentoValido(estado.perfil?.documentoPagador.orEmpty())
        val valido = rascunhoAtual().podeContinuar(estado.perfil?.documentoPagador) && enderecoCobrancaValido
        val podePagar = valido && !estado.carregando && estado.pagamentoAnuncio?.status != "PAGO"
        botaoConfirmar.isEnabled = podePagar
        botaoConfirmar.alpha = if (podePagar) 1f else 0.55f
        dica.visibility = if (valido) View.GONE else View.VISIBLE
        dica.text = context.getString(when {
            !pushSelecionado && !bannerSelecionado -> R.string.anuncio_dica_sem_divulgacao
            pushSelecionado && datasPush.isEmpty() -> R.string.anuncio_dica_sem_data_push
            bannerSelecionado && inicioBanner == null -> R.string.anuncio_dica_sem_inicio_banner
            formaPagamento == FormaPagamentoAnuncio.CARTAO_CREDITO &&
                (!cartoesCarregados || cartoes.isEmpty() || cartaoSelecionadoId == null) -> R.string.anuncio_dica_sem_cartao
            formaPagamento == FormaPagamentoAnuncio.PIX && !documentoPagadorValido ->
                R.string.pix_documento_cadastro_pendente
            !enderecoCobrancaValido -> R.string.anuncio_dica_endereco_cobranca
            else -> R.string.anuncio_dica_sem_cartao
        })
    }

    private fun confirmar() {
        val rascunho = rascunhoAtual()
        if (!rascunho.podeContinuar(estado.perfil?.documentoPagador)
            || estado.perfil?.enderecoCobranca?.valido() != true) return
        salvar()
        val pagamento = estado.pagamentoAnuncio
        if (pagamento?.status?.let { it in setOf("PROCESSANDO", "PENDENTE", "INDETERMINADO") } == true) {
            consultarPagamento(pagamento.id)
        } else {
            pagarAnuncio(rascunho)
        }
    }

    private fun salvar() {
        guardarRascunho(rascunhoAtual())
    }

    private fun linhaAlternavel(titulo: String, subtitulo: String?, selecionadoInicial: Boolean,
                                 aoAlternar: (Boolean) -> Unit): LinearLayout {
        var selecionado = selecionadoInicial
        return linhaOpcao(titulo, subtitulo, { selecionado }) {
            selecionado = !selecionado
            aoAlternar(selecionado)
        }.first
    }

    private fun linhaOpcao(titulo: String, subtitulo: String?, selecionado: () -> Boolean,
                           aoClicar: () -> Unit): Pair<LinearLayout, () -> Unit> {
        val simboloCheck = ImageView(context).apply {
            setImageResource(R.drawable.gastro_check)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val textos = LinearLayout(context).apply {
            orientation = VERTICAL
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            adicionar(context.texto(titulo, 16, R.color.gastro_texto, Typeface.DEFAULT_BOLD))
            subtitulo?.let {
                adicionar(context.texto(it, 14, R.color.gastro_texto_suave), 3)
            }
        }
        val descricao = if (subtitulo == null) titulo else "$titulo. $subtitulo"
        val linha = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = context.dp(56)
            isFocusable = true
            setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
            contentDescription = descricao
            addView(textos, LayoutParams(0, -2, 1f).apply { marginEnd = context.dp(12) })
            addView(simboloCheck, LayoutParams(context.dp(22), context.dp(22)))
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = CheckBox::class.java.name
                    info.isCheckable = true
                    info.isChecked = selecionado()
                }
            }
        }
        fun aplicar() {
            val marcado = selecionado()
            linha.background = context.superficie(
                if (marcado) R.color.gastro_terracota_clara else R.color.gastro_papel,
                12,
                if (marcado) R.color.gastro_terracota else R.color.gastro_linha
            )
            simboloCheck.visibility = if (marcado) View.VISIBLE else View.GONE
        }
        linha.setOnClickListener {
            aoClicar()
            aplicar()
        }
        aplicar()
        return linha to { aplicar() }
    }

    private object CarregadorQrPix {
        private val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "qr-pix-imagem").apply { isDaemon = true }
        }

        fun carregar(url: String, aoCarregar: (android.graphics.Bitmap?) -> Unit) {
            executor.execute {
                val bitmap = runCatching {
                    val conexao = URL(url).openConnection() as HttpURLConnection
                    conexao.connectTimeout = 5_000
                    conexao.readTimeout = 8_000
                    conexao.instanceFollowRedirects = false
                    try {
                        if (conexao.responseCode !in 200..299) return@runCatching null
                        conexao.inputStream.use(BitmapFactory::decodeStream)
                    } finally {
                        conexao.disconnect()
                    }
                }.getOrNull()
                aoCarregar(bitmap)
            }
        }
    }
}

internal class ValoresAnuncioIndisponiveisView(
    context: Context,
    carregando: Boolean,
    erro: Int?,
    voltar: () -> Unit,
    tentarNovamente: () -> Unit
) : LinearLayout(context) {
    init {
        orientation = VERTICAL
        background = context.superficie(R.color.gastro_papel, 18, R.color.gastro_linha)
        setPadding(context.dp(18), context.dp(18), context.dp(18), context.dp(18))
        adicionar(context.texto(context.getString(R.string.encontrar_trabalhador_titulo), 24,
            R.color.gastro_oliva, Typeface.create("serif", Typeface.BOLD)))
        if (carregando) {
            adicionar(context.texto(context.getString(R.string.anuncio_configuracao_carregando), 15,
                R.color.gastro_texto_suave), 10)
        } else {
            erro?.let { adicionar(context.texto(context.getString(it), 14, R.color.gastro_erro), 10) }
            adicionar(context.texto(context.getString(R.string.anuncio_configuracao_indisponivel), 15,
                R.color.gastro_texto_suave), 8)
            adicionar(context.botaoCadastro(R.string.tentar_novamente, true, false, tentarNovamente), 8)
        }
        adicionar(context.botaoCadastro(R.string.perfil_voltar, true, false, voltar), 8)
    }
}
