package br.com.hubdeservicos.android.ui

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Typeface
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.text.method.DigitsKeyListener
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.CartaoSeguro
import br.com.hubdeservicos.android.auth.ConfiguracaoAnuncio
import br.com.hubdeservicos.android.auth.EnderecoCobranca
import br.com.hubdeservicos.android.rede.ResultadoCep
import br.com.hubdeservicos.android.rede.cepParaConsulta
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// Fluxo de divulgação com cobrança no backend pelo cartão salvo da empresa.
internal class EncontrarTrabalhadorView(
    context: Context,
    private val estado: Estado,
    private val voltar: () -> Unit,
    private val guardarRascunho: (RascunhoAnuncio) -> Unit,
    private val abrirCadastroCartao: () -> Unit,
    private val consultarCep: (String, (ResultadoCep) -> Unit) -> Unit,
    private val pagarAnuncio: (RascunhoAnuncio) -> Unit,
    private val consultarPagamento: (String) -> Unit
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
    private val enderecoInicial = estado.anuncio.enderecoCobranca
    private val cepCobranca = context.entrada(InputType.TYPE_CLASS_NUMBER,
        context.getString(R.string.anuncio_endereco_cep)).apply {
        setText(formatarCep(enderecoInicial.cep))
        filters = arrayOf(InputFilter.LengthFilter(9))
    }
    private val logradouroCobranca = campoEndereco(R.string.anuncio_endereco_logradouro,
        enderecoInicial.logradouro, 100)
    private val numeroCobranca = campoEndereco(R.string.anuncio_endereco_numero,
        enderecoInicial.numero, 20)
    private val complementoCobranca = campoEndereco(R.string.anuncio_endereco_complemento,
        enderecoInicial.complemento, 128)
    private val bairroCobranca = campoEndereco(R.string.anuncio_endereco_bairro,
        enderecoInicial.bairro, 80)
    private val cidadeCobranca = campoEndereco(R.string.anuncio_endereco_cidade,
        enderecoInicial.cidade, 64)
    private val ufCobranca = campoEndereco(R.string.anuncio_endereco_uf,
        enderecoInicial.uf, 2).apply {
        filters = arrayOf(InputFilter.LengthFilter(2), InputFilter.AllCaps())
    }
    private val statusCep = context.texto("", 13, R.color.gastro_texto_suave).apply {
        visibility = View.GONE
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private val secaoEnderecoCobranca = LinearLayout(context).apply {
        orientation = VERTICAL
        background = context.superficie(R.color.gastro_fundo, 12, R.color.gastro_linha)
        setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
        adicionar(context.texto(context.getString(R.string.anuncio_endereco_titulo), 16,
            R.color.gastro_texto, Typeface.DEFAULT_BOLD))
        adicionar(context.texto(context.getString(R.string.anuncio_endereco_ajuda), 13,
            R.color.gastro_texto_suave), 4)
        adicionar(cepCobranca, 8)
        adicionar(statusCep, 2)
        adicionar(logradouroCobranca, 4)
        adicionar(numeroCobranca, 4)
        adicionar(complementoCobranca, 4)
        adicionar(bairroCobranca, 4)
        adicionar(cidadeCobranca, 4)
        adicionar(ufCobranca, 4)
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
        if (pushSelecionado && datasPush.isEmpty()) datasPush.add(agora())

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
            if (selecionado && datasPush.isEmpty()) datasPush.add(agora())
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
            if (selecionado && inicioBanner == null) inicioBanner = agora()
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
        adicionar(secaoCartao, 12)
        adicionar(secaoEnderecoCobranca, 8)
        adicionar(resultadoPagamento, 8)
        aplicarMascaraCep()
        configurarBuscaCep()
        observarAlteracoesEndereco()

        adicionar(dica, 14)
        adicionar(botaoConfirmar, 8)
        adicionar(context.botaoCadastro(R.string.perfil_voltar, true, false, voltar), 8)
        atualizarSeletorBanner()
        atualizarInicioBanner()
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
        secaoCartao.visibility = View.VISIBLE
        renderizarCartao()
        val pagamento = estado.pagamentoAnuncio
        resultadoPagamento.visibility = if (pagamento == null) View.GONE else View.VISIBLE
        if (pagamento != null) {
            val situacao = when (pagamento.status) {
                "PAGO" -> context.getString(R.string.anuncio_pagamento_aprovado,
                    MascaraMoeda.formato(BigDecimal.valueOf(pagamento.totalCentavos, 2)),
                    pagamento.bandeira, pagamento.ultimosQuatro)
                else -> pagamento.mensagem
            }
            resultadoPagamento.text = "$situacao\n${context.getString(R.string.pagamento_referencia, pagamento.id)}"
            resultadoPagamento.setTextColor(context.getColor(when (pagamento.status) {
                "PAGO" -> R.color.gastro_oliva
                "RECUSADO", "ERRO" -> R.color.gastro_erro
                else -> R.color.gastro_texto
            }))
        }
        botaoConfirmar.text = context.getString(when (pagamento?.status) {
            "PAGO" -> R.string.pagamento_confirmado
            "PENDENTE", "PROCESSANDO" -> R.string.pagamento_consultar
            "INDETERMINADO" -> R.string.pagamento_verificar
            "RECUSADO", "ERRO" -> R.string.pagamento_tentar_novamente
            else -> R.string.anuncio_confirmar
        })
    }

    private fun renderizarCartao() {
        secaoCartao.removeAllViews()
        if (!cartoesCarregados) {
            secaoEnderecoCobranca.visibility = View.GONE
            secaoCartao.adicionar(context.texto(context.getString(R.string.cartao_carregando), 14,
                R.color.gastro_texto_suave))
            return
        }
        if (cartoes.isEmpty()) {
            secaoEnderecoCobranca.visibility = View.GONE
            secaoCartao.adicionar(context.texto(context.getString(R.string.cartao_sem_cartoes), 14,
                R.color.gastro_texto_suave))
            secaoCartao.adicionar(context.botaoCadastro(R.string.cartao_cadastrar, true, false) {
                salvar()
                abrirCadastroCartao()
            }, 8)
            return
        }
        secaoEnderecoCobranca.visibility = View.VISIBLE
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
        enderecoCobranca = enderecoCobrancaAtual(),
        cartaoId = cartaoSelecionadoId,
        idempotenciaPagamento = estado.anuncio.idempotenciaPagamento
    )

    private fun campoEndereco(rotulo: Int, valor: String, limite: Int) =
        context.entrada(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS,
            context.getString(rotulo)).apply {
            setText(valor)
            filters = arrayOf(InputFilter.LengthFilter(limite))
        }

    private fun enderecoCobrancaAtual() = EnderecoCobranca(
        cep = cepCobranca.text.toString().filter { it.isDigit() },
        logradouro = logradouroCobranca.text.toString().trim(),
        numero = numeroCobranca.text.toString().trim(),
        complemento = complementoCobranca.text.toString().trim(),
        bairro = bairroCobranca.text.toString().trim(),
        cidade = cidadeCobranca.text.toString().trim(),
        uf = ufCobranca.text.toString().trim().uppercase()
    )

    private fun aplicarMascaraCep() {
        cepCobranca.keyListener = DigitsKeyListener.getInstance("0123456789-")
        cepCobranca.addTextChangedListener(object : TextWatcher {
            private var formatando = false

            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(s: Editable) {
                if (formatando) return
                val cursor = cepCobranca.selectionStart.coerceIn(0, s.length)
                val digitosAntesDoCursor = s.substring(0, cursor).count(Char::isDigit)
                val formatado = formatarCep(s.toString())
                if (formatado == s.toString()) return
                val novoCursor = if (digitosAntesDoCursor == 0) 0 else {
                    var vistos = 0
                    formatado.indexOfFirst { it.isDigit() && ++vistos == digitosAntesDoCursor }
                        .let { if (it < 0) formatado.length else it + 1 }
                }
                formatando = true
                try {
                    s.replace(0, s.length, formatado)
                    cepCobranca.setSelection(novoCursor.coerceAtMost(s.length))
                } finally {
                    formatando = false
                }
            }
        })
    }

    private fun configurarBuscaCep() {
        var emConsulta: String? = null
        var ultimoCep = cepParaConsulta(cepCobranca.text.toString()).takeIf {
            enderecoInicial.logradouro.isNotBlank() && enderecoInicial.cidade.isNotBlank()
        }
        cepCobranca.setOnFocusChangeListener { _, temFoco ->
            if (temFoco || !isAttachedToWindow || cepCobranca.text.isBlank()) return@setOnFocusChangeListener
            val consultado = cepParaConsulta(cepCobranca.text.toString())
            if (consultado == null) {
                statusCep.setText(R.string.anuncio_cep_invalido)
                statusCep.visibility = View.VISIBLE
                return@setOnFocusChangeListener
            }
            if (consultado == emConsulta || consultado == ultimoCep) return@setOnFocusChangeListener
            emConsulta = consultado
            statusCep.setText(R.string.anuncio_cep_buscando)
            statusCep.visibility = View.VISIBLE
            val originais = listOf(logradouroCobranca, bairroCobranca, cidadeCobranca, ufCobranca)
                .map { it.text.toString() }
            consultarCep(consultado) { resultado ->
                if (!isAttachedToWindow || emConsulta != consultado ||
                    cepParaConsulta(cepCobranca.text.toString()) != consultado) return@consultarCep
                emConsulta = null
                when (resultado) {
                    is ResultadoCep.Encontrado -> {
                        ultimoCep = consultado
                        fun preencher(campo: android.widget.EditText, original: String, valor: String) {
                            if (campo.text.toString() == original && valor.isNotBlank()) campo.setText(valor)
                        }
                        preencher(logradouroCobranca, originais[0], resultado.logradouro)
                        preencher(bairroCobranca, originais[1], resultado.bairro)
                        resultado.municipio?.let { municipio ->
                            preencher(cidadeCobranca, originais[2], municipio.nome)
                            preencher(ufCobranca, originais[3], municipio.uf)
                        }
                        statusCep.visibility = View.GONE
                    }
                    ResultadoCep.NaoEncontrado -> {
                        ultimoCep = consultado
                        statusCep.setText(R.string.anuncio_cep_nao_encontrado)
                    }
                    ResultadoCep.Indisponivel -> statusCep.setText(R.string.anuncio_cep_indisponivel)
                    ResultadoCep.Invalido -> statusCep.setText(R.string.anuncio_cep_invalido)
                }
            }
        }
    }

    private fun formatarCep(valor: String): String {
        val digitos = valor.filter(Char::isDigit).take(8)
        return if (digitos.length > 5) digitos.take(5) + "-" + digitos.drop(5) else digitos
    }

    private fun observarAlteracoesEndereco() {
        listOf(cepCobranca, logradouroCobranca, numeroCobranca, complementoCobranca,
            bairroCobranca, cidadeCobranca, ufCobranca).forEach { campo ->
            campo.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable) = atualizarResumo()
            })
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
        val valido = rascunhoAtual().podeContinuar()
        val podePagar = valido && !estado.carregando && estado.pagamentoAnuncio?.status != "PAGO"
        botaoConfirmar.isEnabled = podePagar
        botaoConfirmar.alpha = if (podePagar) 1f else 0.55f
        dica.visibility = if (valido) View.GONE else View.VISIBLE
        dica.text = context.getString(when {
            !pushSelecionado && !bannerSelecionado -> R.string.anuncio_dica_sem_divulgacao
            pushSelecionado && datasPush.isEmpty() -> R.string.anuncio_dica_sem_data_push
            bannerSelecionado && inicioBanner == null -> R.string.anuncio_dica_sem_inicio_banner
            !cartoesCarregados || cartoes.isEmpty() || cartaoSelecionadoId == null -> R.string.anuncio_dica_sem_cartao
            !rascunhoAtual().enderecoCobranca.valido() -> R.string.anuncio_dica_endereco_cobranca
            else -> R.string.anuncio_dica_sem_cartao
        })
    }

    private fun confirmar() {
        val rascunho = rascunhoAtual()
        if (!rascunho.podeContinuar()) return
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
