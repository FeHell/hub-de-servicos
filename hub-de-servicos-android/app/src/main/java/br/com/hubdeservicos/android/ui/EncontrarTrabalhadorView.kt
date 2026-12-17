package br.com.hubdeservicos.android.ui

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.animation.ValueAnimator
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Switch
import android.widget.Toast
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.CartaoSeguro
import br.com.hubdeservicos.android.auth.ConfiguracaoAnuncio
import br.com.hubdeservicos.android.auth.FormaPagamentoAnuncio
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.LocalDate
import java.time.LocalTime
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    private val alterarFormaPagamento: (FormaPagamentoAnuncio) -> Unit,
    private val carregarQrCodePix: (String, (ByteArray?) -> Unit) -> Unit = { _, retorno -> retorno(null) }
) : LinearLayout(context) {
    private companion object {
        const val DURACAO_TRANSICAO_ETAPA_MS = 260L
    }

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
    private val jornadas = estado.anuncio.jornadas.toMutableList()
    private val botaoAdicionarJornada = context.botaoCadastro(R.string.jornada_adicionar, true, false) {
        abrirFormularioJornada()
    }
    private var etapaAtual = estado.anuncio.etapaAtual.coerceIn(0, 2)
    private var cartaoSelecionadoId: String? = estado.anuncio.cartaoId
        ?.takeIf { id -> cartoes.any { it.id == id } }
        ?: cartoes.firstOrNull()?.id

    private val formatoDataHora =
        DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", Locale.forLanguageTag("pt-BR"))

    private val listaVagas = LinearLayout(context).apply { orientation = VERTICAL }
    private val listaJornadas = LinearLayout(context).apply { orientation = VERTICAL }
    private val etapaTrabalho = LinearLayout(context).apply { orientation = VERTICAL }
    private val etapaDivulgacao = LinearLayout(context).apply { orientation = VERTICAL }
    private val etapaPagamento = LinearLayout(context).apply { orientation = VERTICAL }
    private val conteinerEtapas = FrameLayout(context).apply {
        clipChildren = true
        clipToPadding = true
    }
    private var destinoConteudo: LinearLayout? = null
    private var animandoEtapa = false
    private val progressoEtapa = context.texto("", 15, R.color.gastro_oliva, Typeface.DEFAULT_BOLD)
        .apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            isFocusable = true
        }
    private val barraProgresso = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
        isIndeterminate = false
        max = 3
        progress = etapaAtual + 1
        progressTintList = android.content.res.ColorStateList.valueOf(context.getColor(R.color.gastro_terracota))
        progressBackgroundTintList = android.content.res.ColorStateList.valueOf(context.getColor(R.color.gastro_linha))
        contentDescription = context.getString(R.string.anuncio_etapa_progresso, etapaAtual + 1)
    }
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
    private val botaoConfirmar: Button = context.botaoCadastro(R.string.anuncio_confirmar, false) { continuarEtapa() }
    private val botaoVoltarEtapa: Button = context.botaoCadastro(R.string.anuncio_etapa_voltar, true, false) {
        voltarEtapa()
    }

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

        this.adicionar(context.texto(context.getString(R.string.encontrar_trabalhador_titulo), 27,
            R.color.gastro_oliva, Typeface.create("serif", Typeface.BOLD))
            .apply { isAccessibilityHeading = true })
        this.adicionar(context.texto(context.getString(R.string.encontrar_trabalhador_descricao), 16,
            R.color.gastro_texto), 10)
        (estado.erroPerfil ?: estado.erro?.let(context::getString))?.let {
            this.adicionar(context.texto(it, 14, R.color.gastro_erro).apply {
                setTextIsSelectable(true)
            }, 10)
        }
        this.adicionar(progressoEtapa, 12)
        this.adicionar(barraProgresso, 4)
        etapaTrabalho.visibility = View.GONE
        etapaDivulgacao.visibility = View.GONE
        etapaPagamento.visibility = View.GONE
        listOf(etapaTrabalho, etapaDivulgacao, etapaPagamento).forEach { etapa ->
            conteinerEtapas.addView(etapa, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        }
        this.adicionar(conteinerEtapas, 12)

        destinoConteudo = etapaTrabalho
        tituloSecao(R.string.vaga_tipo_titulo, 20)
        adicionarEtapa(context.texto(context.getString(R.string.vaga_tipo_ajuda), 14,
            R.color.gastro_texto_suave), 4)
        for (recurso in VAGAS_SUGERIDAS_ANUNCIO) {
            val rotulo = context.getString(recurso)
            adicionarVagaNaLista(rotulo, rotulo in vagasSelecionadas)
        }
        for (rotulo in vagasPersonalizadas) {
            adicionarVagaNaLista(rotulo, rotulo in vagasSelecionadas)
        }
        adicionarEtapa(listaVagas, 10)
        val linhaPersonalizada = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(campoPersonalizada, LayoutParams(0, -2, 1f).apply { marginEnd = context.dp(8) })
            addView(context.botaoCadastro(R.string.vaga_personalizada_adicionar, true, false) {
                adicionarPersonalizada()
            })
        }
        adicionarEtapa(linhaPersonalizada, 10)
        montarSecaoJornadas()

        destinoConteudo = etapaDivulgacao
        tituloSecao(R.string.divulgacao_titulo, 24)
        adicionarEtapa(linhaAlternavel(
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
        adicionarEtapa(secaoDatasPush, 8)
        adicionarEtapa(linhaAlternavel(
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
        adicionarEtapa(seletorBanner, 8)

        destinoConteudo = etapaPagamento
        tituloSecao(R.string.pagamento_titulo, 24)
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
        adicionarEtapa(cartaoTotal, 10)
        adicionarEtapa(seletorFormaPagamento, 12)
        adicionarEtapa(secaoCartao, 12)
        montarSecaoPix()
        adicionarEtapa(secaoPix, 8)
        adicionarEtapa(secaoQrPix, 8)
        adicionarEtapa(secaoEnderecoCobranca, 8)
        renderizarEnderecoCobranca()
        adicionarEtapa(resultadoPagamento, 8)

        this.adicionar(dica, 14)
        this.adicionar(botaoConfirmar, 8)
        this.adicionar(botaoVoltarEtapa, 8)
        atualizarSeletorBanner()
        atualizarInicioBanner()
        renderizarSeletorPagamento()
        atualizarPagamento()
        atualizarResumo()
        atualizarEtapa()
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
        adicionarEtapa(context.texto(context.getString(recurso), 18, R.color.gastro_oliva,
            Typeface.DEFAULT_BOLD).apply { isAccessibilityHeading = true }, margem)
    }

    private fun adicionarEtapa(view: View, margem: Int = 0) {
        (destinoConteudo ?: this).adicionar(view, margem)
    }

    private fun montarSecaoJornadas() {
        tituloSecao(R.string.jornada_titulo, 22)
        adicionarEtapa(context.texto(context.getString(R.string.jornada_ajuda), 14,
            R.color.gastro_texto_suave), 4)
        adicionarEtapa(listaJornadas, 8)
        adicionarEtapa(botaoAdicionarJornada, 8)
        renderizarJornadas()
    }

    private fun opcaoModalidadeJornada(
        tituloId: Int,
        ajudaId: Int,
        selecionada: () -> Boolean,
        aoSelecionar: () -> Unit
    ): Pair<LinearLayout, () -> Unit> {
        val textos = LinearLayout(context).apply {
            orientation = VERTICAL
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            adicionar(context.texto(context.getString(tituloId), 16, R.color.gastro_texto,
                Typeface.DEFAULT_BOLD))
            adicionar(context.texto(context.getString(ajudaId), 13, R.color.gastro_texto_suave), 3)
        }
        val indicador = ImageView(context).apply {
            setImageResource(R.drawable.gastro_check)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val opcao = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = context.dp(72)
            isFocusable = true
            setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
            addView(textos, LayoutParams(0, -2, 1f).apply { marginEnd = context.dp(12) })
            addView(indicador, LayoutParams(context.dp(24), context.dp(24)))
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = Button::class.java.name
                    info.isCheckable = true
                    info.isChecked = selecionada()
                    info.isSelected = selecionada()
                }
            }
        }
        fun aplicarEstadoVisual() {
            val marcada = selecionada()
            opcao.isSelected = marcada
            opcao.background = context.acaoVisual(
                if (marcada) R.color.gastro_terracota_clara else R.color.gastro_papel,
                12,
                if (marcada) R.color.gastro_terracota else R.color.gastro_linha
            )
            indicador.visibility = if (marcada) View.VISIBLE else View.INVISIBLE
            val estado = context.getString(if (marcada) R.string.jornada_opcao_selecionada
                else R.string.jornada_opcao_nao_selecionada)
            opcao.contentDescription = context.getString(R.string.jornada_modalidade_descricao,
                context.getString(tituloId), context.getString(ajudaId), estado)
        }
        opcao.setOnClickListener {
            aoSelecionar()
            aplicarEstadoVisual()
        }
        aplicarEstadoVisual()
        return opcao to ::aplicarEstadoVisual
    }

    private fun renderizarJornadas() {
        listaJornadas.removeAllViews()
        jornadas.forEachIndexed { indice, jornada ->
            val linha = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = context.superficie(R.color.gastro_fundo, 12, R.color.gastro_linha)
                setPadding(context.dp(12), context.dp(10), context.dp(8), context.dp(10))
            }
            linha.addView(context.texto(
                context.getString(R.string.jornada_resumo, indice + 1, jornada.resumo()), 14,
                R.color.gastro_texto), LayoutParams(0, -2, 1f).apply { marginEnd = context.dp(8) })
            linha.addView(context.botaoCadastro(R.string.jornada_remover, true, false) {
                jornadas.removeAt(indice)
                renderizarJornadas()
                salvar()
                atualizarResumo()
            })
            listaJornadas.adicionar(linha, if (indice == 0) 0 else 8)
        }
        listaJornadas.contentDescription = context.getString(R.string.jornada_lista_descricao, jornadas.size)
        val noLimite = jornadas.size >= MAXIMO_JORNADAS
        botaoAdicionarJornada.isEnabled = !noLimite
        botaoAdicionarJornada.alpha = if (noLimite) 0.55f else 1f
        botaoAdicionarJornada.contentDescription = if (noLimite) {
            context.getString(R.string.jornada_limite_atingido)
        } else null
    }

    private fun abrirFormularioJornada() {
        if (jornadas.size >= MAXIMO_JORNADAS) return
        val hoje = LocalDate.now(ZONA_JORNADA)
        var modalidade = ModalidadeJornada.DATA_ESPECIFICA
        var dataInicio = hoje.plusDays(1)
        var dataFim = dataInicio
        var horaInicio = LocalTime.of(9, 0)
        var horaFim = LocalTime.of(17, 0)
        val formatoData = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        val formatoHora = DateTimeFormatter.ofPattern("HH:mm")

        lateinit var atualizarCampos: () -> Unit
        lateinit var atualizarOpcoesModalidade: () -> Unit
        val (opcaoData, atualizarOpcaoData) = opcaoModalidadeJornada(
            R.string.jornada_data_especifica,
            R.string.jornada_data_especifica_ajuda,
            selecionada = { modalidade == ModalidadeJornada.DATA_ESPECIFICA }
        ) {
            modalidade = ModalidadeJornada.DATA_ESPECIFICA
            atualizarCampos()
            atualizarOpcoesModalidade()
        }
        val (opcaoIntervalo, atualizarOpcaoIntervalo) = opcaoModalidadeJornada(
            R.string.jornada_intervalo_datas,
            R.string.jornada_intervalo_datas_ajuda,
            selecionada = { modalidade == ModalidadeJornada.INTERVALO_DATAS }
        ) {
            modalidade = ModalidadeJornada.INTERVALO_DATAS
            atualizarCampos()
            atualizarOpcoesModalidade()
        }
        val opcoesModalidade = LinearLayout(context).apply {
            orientation = VERTICAL
            adicionar(opcaoData)
            adicionar(opcaoIntervalo, 8)
        }

        fun horarioBotao(rotulo: String, atual: () -> LocalTime, mudou: (LocalTime) -> Unit) =
            context.botaoCadastro(R.string.jornada_escolher_horario, true, false) {}.apply {
                text = "$rotulo: ${atual().format(formatoHora)}"
                setOnClickListener {
                    val valor = atual()
                    TimePickerDialog(context, { _, hora, minuto ->
                        val escolhido = LocalTime.of(hora, minuto)
                        mudou(escolhido)
                        text = "$rotulo: ${escolhido.format(formatoHora)}"
                    }, valor.hour, valor.minute, true).show()
                }
            }

        lateinit var botaoDataFim: Button
        val botaoDataInicio = context.botaoCadastro(R.string.jornada_escolher_data, true, false) {}.apply {
            text = "${context.getString(R.string.jornada_data_inicio)}: ${dataInicio.format(formatoData)}"
            setOnClickListener {
                DatePickerDialog(context, { _, ano, mes, dia ->
                    dataInicio = LocalDate.of(ano, mes + 1, dia)
                    text = "${context.getString(R.string.jornada_data_inicio)}: ${dataInicio.format(formatoData)}"
                    if (dataFim.isBefore(dataInicio)) {
                        dataFim = dataInicio
                        botaoDataFim.text =
                            "${context.getString(R.string.jornada_data_fim)}: ${dataFim.format(formatoData)}"
                    }
                }, dataInicio.year, dataInicio.monthValue - 1, dataInicio.dayOfMonth).show()
            }
        }
        botaoDataFim = context.botaoCadastro(R.string.jornada_escolher_data, true, false) {}.apply {
            text = "${context.getString(R.string.jornada_data_fim)}: ${dataFim.format(formatoData)}"
            setOnClickListener {
                DatePickerDialog(context, { _, ano, mes, dia ->
                    dataFim = LocalDate.of(ano, mes + 1, dia)
                    text = "${context.getString(R.string.jornada_data_fim)}: ${dataFim.format(formatoData)}"
                }, dataFim.year, dataFim.monthValue - 1, dataFim.dayOfMonth).show()
            }
        }
        val botaoHoraInicio = horarioBotao(context.getString(R.string.jornada_hora_inicio), { horaInicio }) {
            horaInicio = it
        }
        val botaoHoraFim = horarioBotao(context.getString(R.string.jornada_hora_fim), { horaFim }) { horaFim = it }
        val informarHoraFim = Switch(context).apply {
            text = context.getString(R.string.jornada_informar_hora_fim)
            isChecked = false
            minHeight = context.dp(48)
            setPadding(context.dp(8), context.dp(4), context.dp(8), context.dp(4))
        }
        val ajudaHorario = context.texto(context.getString(R.string.jornada_horario_ajuda), 13,
            R.color.gastro_texto_suave)
        val mensagemErro = context.texto("", 13, R.color.gastro_erro).apply { visibility = View.GONE }
        val campos = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(context.dp(20), context.dp(8), context.dp(20), context.dp(12))
        }
        campos.adicionar(context.texto(context.getString(R.string.jornada_modal_instrucao), 14,
            R.color.gastro_texto_suave))
        campos.adicionar(opcoesModalidade, 10)
        campos.adicionar(botaoDataInicio, 12)
        campos.adicionar(botaoHoraInicio, 8)
        campos.adicionar(informarHoraFim, 4)
        campos.adicionar(botaoHoraFim, 8)
        campos.adicionar(botaoDataFim, 8)
        campos.adicionar(ajudaHorario, 8)
        campos.adicionar(mensagemErro, 10)
        atualizarCampos = {
            val intervalo = modalidade == ModalidadeJornada.INTERVALO_DATAS
            if (intervalo && dataFim.isBefore(dataInicio)) {
                dataFim = dataInicio
                botaoDataFim.text =
                    "${context.getString(R.string.jornada_data_fim)}: ${dataFim.format(formatoData)}"
            }
            mensagemErro.visibility = View.GONE
            botaoDataFim.visibility = if (intervalo) View.VISIBLE else View.GONE
            informarHoraFim.visibility = if (intervalo) View.GONE else View.VISIBLE
            botaoHoraFim.visibility = if (intervalo || informarHoraFim.isChecked) View.VISIBLE else View.GONE
            ajudaHorario.visibility = if (intervalo || informarHoraFim.isChecked) View.VISIBLE else View.GONE
        }
        atualizarOpcoesModalidade = {
            atualizarOpcaoData()
            atualizarOpcaoIntervalo()
        }
        informarHoraFim.setOnCheckedChangeListener { _, _ -> atualizarCampos() }
        atualizarCampos()
        atualizarOpcoesModalidade()

        val tituloModal = context.texto(context.getString(R.string.jornada_nova_titulo), 20,
            R.color.gastro_oliva, Typeface.DEFAULT_BOLD).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(context.dp(24), context.dp(20), context.dp(24), context.dp(12))
            isAccessibilityHeading = true
        }

        val dialogo = AlertDialog.Builder(context)
            .setCustomTitle(tituloModal)
            .setView(campos)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.jornada_salvar, null)
            .create()
        dialogo.setOnShowListener {
            dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val nova = JornadaTrabalho(
                    modalidade,
                    dataInicio,
                    if (modalidade == ModalidadeJornada.INTERVALO_DATAS) dataFim else null,
                    horaInicio,
                    if (modalidade == ModalidadeJornada.INTERVALO_DATAS || informarHoraFim.isChecked) horaFim else null
                )
                val erro = nova.validar() ?: if (jornadas.contains(nova)) {
                    context.getString(R.string.jornada_duplicada)
                } else null
                if (erro != null) {
                    mensagemErro.text = erro
                    mensagemErro.visibility = View.VISIBLE
                } else {
                    jornadas.add(nova)
                    renderizarJornadas()
                    salvar()
                    atualizarResumo()
                    dialogo.dismiss()
                }
            }
        }
        dialogo.show()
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

    private fun primeiroHorarioPush() = sugestaoHorario()

    private fun primeiroHorarioBanner() = sugestaoHorario()

    private fun formatar(data: LocalDateTime) = formatoDataHora.format(data)

    private fun escolherDataHora(inicial: LocalDateTime?, aoEscolher: (LocalDateTime) -> Unit) {
        val base = inicial ?: sugestaoHorario()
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
            val pixAguardandoExpiracao = formaPagamento == FormaPagamentoAnuncio.CARTAO_CREDITO &&
                pagamento.formaPagamento == FormaPagamentoAnuncio.PIX &&
                pagamento.status in setOf("PENDENTE", "PROCESSANDO", "INDETERMINADO")
            val situacao = when {
                pixAguardandoExpiracao -> context.getString(R.string.pix_expiracao_automatica_cartao)
                pagamento.status == "PAGO" && pagamento.formaPagamento == FormaPagamentoAnuncio.PIX -> {
                    context.getString(R.string.pagamento_sucesso_pix,
                        MascaraMoeda.formato(BigDecimal.valueOf(pagamento.totalCentavos, 2)))
                }
                pagamento.status == "PAGO" -> {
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
        atualizarTextoBotaoConfirmar()
    }

    private fun atualizarTextoBotaoConfirmar() {
        val rotulo = if (etapaAtual != 2) {
            R.string.anuncio_etapa_continuar
        } else {
            val pagamento = estado.pagamentoAnuncio
            val pagamentoAbertoMesmaForma = pagamento != null && pagamento.formaPagamento == formaPagamento &&
                pagamento.status in setOf("PENDENTE", "PROCESSANDO", "INDETERMINADO")
            when {
                pagamento?.status == "PAGO" -> R.string.pagamento_confirmado
                pagamentoAbertoMesmaForma && pagamento?.status == "INDETERMINADO" -> R.string.pagamento_verificar
                pagamentoAbertoMesmaForma -> R.string.pagamento_consultar
                pagamento?.status == "RECUSADO" || pagamento?.status == "ERRO" ->
                    if (formaPagamento == FormaPagamentoAnuncio.PIX) R.string.pix_gerar
                    else R.string.pagamento_tentar_novamente
                formaPagamento == FormaPagamentoAnuncio.PIX -> R.string.pix_gerar
                else -> R.string.anuncio_confirmar
            }
        }
        botaoConfirmar.setText(rotulo)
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
                if (formaPagamento == forma) {
                    if (forma == FormaPagamentoAnuncio.PIX) gerarPixSeValido()
                    return@linhaOpcao
                }
                if (pixAberto && forma == FormaPagamentoAnuncio.CARTAO_CREDITO) {
                    alterarFormaPagamento(forma)
                    return@linhaOpcao
                }
                if (pagamentoEmAberto) return@linhaOpcao
                formaPagamento = forma
                salvar()
                renderizarSeletorPagamento()
                atualizarPagamento()
                atualizarResumo()
                if (forma == FormaPagamentoAnuncio.PIX) gerarPixSeValido()
            }
            if (estado.carregando || pagamentoEmAberto &&
                !(pixAberto && forma == FormaPagamentoAnuncio.CARTAO_CREDITO)) {
                linha.isEnabled = false
                linha.alpha = if (formaPagamento == forma) 1f else 0.55f
            }
            seletorFormaPagamento.adicionar(linha, 6)
        }
    }

    private fun gerarPixSeValido() {
        if (etapaAtual != 2 || formaPagamento != FormaPagamentoAnuncio.PIX || estado.carregando ||
            estado.pagamentoAnuncio != null) return
        val rascunho = rascunhoAtual()
        if (rascunho.podeContinuar(estado.perfil?.documentoPagador) &&
            estado.perfil?.enderecoCobranca?.valido() == true) {
            salvar()
            pagarAnuncio(rascunho)
        }
    }

    private fun renderizarQrPix(pagamento: br.com.hubdeservicos.android.auth.PagamentoAnuncioResultado?) {
        secaoQrPix.removeAllViews()
        imagemQrPix.visibility = View.GONE
        imagemQrPix.tag = null
        val codigo = pagamento?.takeIf {
            formaPagamento == FormaPagamentoAnuncio.PIX &&
                it.formaPagamento == FormaPagamentoAnuncio.PIX &&
                it.status in setOf("PENDENTE", "PROCESSANDO", "INDETERMINADO")
        }?.qrCode?.takeIf(String::isNotBlank)
        val pixAberto = pagamento?.takeIf {
            formaPagamento == FormaPagamentoAnuncio.PIX &&
                it.formaPagamento == FormaPagamentoAnuncio.PIX &&
                it.status in setOf("PENDENTE", "PROCESSANDO", "INDETERMINADO")
        }
        if (pixAberto == null) {
            secaoQrPix.visibility = View.GONE
            return
        }
        secaoQrPix.visibility = View.VISIBLE
        secaoQrPix.adicionar(context.texto(context.getString(R.string.pix_qr_instrucao), 14,
            R.color.gastro_texto))
        val urlImagem = pixAberto.qrCodeUrl?.takeIf(String::isNotBlank)
        if (urlImagem != null || codigo != null) {
            imagemQrPix.setImageDrawable(null)
            secaoQrPix.addView(imagemQrPix, LayoutParams(context.dp(220), context.dp(220)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = context.dp(8)
            })
            val avisoImagem = context.texto("", 13, R.color.gastro_erro).apply {
                visibility = View.GONE
            }
            secaoQrPix.adicionar(avisoImagem, 6)
            carregarImagemQr(pixAberto.id) { carregada ->
                if (!carregada) {
                    avisoImagem.text = context.getString(R.string.pix_qr_imagem_indisponivel)
                    avisoImagem.visibility = View.VISIBLE
                }
            }
        }
        if (codigo == null && urlImagem == null) {
            secaoQrPix.adicionar(context.texto(context.getString(R.string.pix_qr_aguardando), 13,
                R.color.gastro_texto_suave), 8)
            return
        }
        if (codigo != null) {
            secaoQrPix.adicionar(context.texto(context.getString(R.string.pix_codigo_rotulo), 14,
                R.color.gastro_texto, Typeface.DEFAULT_BOLD), 8)
            secaoQrPix.adicionar(context.texto(codigo, 13, R.color.gastro_texto).apply {
                setTextIsSelectable(true)
                contentDescription = context.getString(R.string.pix_codigo_descricao)
            }, 4)
            secaoQrPix.adicionar(context.botaoCadastro(R.string.pix_codigo_copiar, true, false) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.pix_codigo_rotulo), codigo))
                Toast.makeText(context, R.string.pix_codigo_copiado, Toast.LENGTH_SHORT).show()
            }, 8)
        }
        pixAberto.expiraEm?.let { valor ->
            val expiracao = runCatching { Instant.parse(valor).atZone(java.time.ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR")))
            }.getOrNull()
            expiracao?.let {
                secaoQrPix.adicionar(context.texto(context.getString(R.string.pix_expira_em, it), 13,
                    R.color.gastro_texto_suave), 6)
            }
        }
    }

    private fun carregarImagemQr(idPagamento: String, aoCarregar: (Boolean) -> Unit) {
        imagemQrPix.tag = idPagamento
        carregarQrCodePix(idPagamento) { bytes ->
            imagemQrPix.post {
                if (imagemQrPix.tag == idPagamento) {
                    val bitmap = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    if (bitmap != null) {
                        imagemQrPix.setImageBitmap(bitmap)
                        imagemQrPix.visibility = View.VISIBLE
                    }
                    aoCarregar(bitmap != null)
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
            val botaoTrocar = context.botaoCadastro(R.string.cartao_trocar, true, false) {
                escolherCartao()
            }.apply { isEnabled = !estado.carregando }
            adicionar(botaoTrocar, 8)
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
        jornadas = jornadas.toList(),
        cartaoId = cartaoSelecionadoId,
        formaPagamento = formaPagamento,
        idempotenciaPagamento = estado.anuncio.idempotenciaPagamento,
        etapaAtual = etapaAtual
    )

    private fun continuarEtapa() {
        when (etapaAtual) {
            0 -> {
                val erro = erroJornada()
                if (erro != null) {
                    dica.text = erro
                    dica.visibility = View.VISIBLE
                    return
                }
                mudarEtapa(1, direcao = 1)
            }
            1 -> {
                if (!rascunhoAtual().podeAvancarDivulgacao()) {
                    dica.text = context.getString(when {
                        !pushSelecionado && !bannerSelecionado -> R.string.anuncio_dica_sem_divulgacao
                        pushSelecionado && datasPush.isEmpty() -> R.string.anuncio_dica_sem_data_push
                        else -> R.string.anuncio_dica_sem_inicio_banner
                    })
                    dica.visibility = View.VISIBLE
                    return
                }
                mudarEtapa(2, direcao = 1)
            }
            else -> confirmar()
        }
    }

    private fun voltarEtapa() {
        if (etapaAtual == 0) {
            voltar()
            return
        }
        mudarEtapa(etapaAtual - 1, direcao = -1)
    }

    private fun mudarEtapa(novaEtapa: Int, direcao: Int) {
        if (animandoEtapa || novaEtapa !in 0..2) return
        val etapaAnterior = etapaAtual
        etapaAtual = novaEtapa
        salvar()
        atualizarEtapa(etapaAnterior, direcao)
    }

    private fun etapa(indice: Int): LinearLayout = when (indice) {
        0 -> etapaTrabalho
        1 -> etapaDivulgacao
        else -> etapaPagamento
    }

    private fun atualizarEtapa(etapaAnterior: Int? = null, direcao: Int = 1) {
        val destino = etapa(etapaAtual)
        val anterior = etapaAnterior?.let(::etapa)
        if (anterior != null && anterior !== destino && conteinerEtapas.width > 0 &&
            ValueAnimator.areAnimatorsEnabled()) {
            anterior.animate().cancel()
            destino.animate().cancel()
            val distancia = conteinerEtapas.width.toFloat()
            animandoEtapa = true
            anterior.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            destino.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            destino.visibility = View.VISIBLE
            destino.alpha = 0f
            destino.translationX = distancia * direcao
            anterior.animate()
                .translationX(-distancia * direcao)
                .alpha(0f)
                .setDuration(DURACAO_TRANSICAO_ETAPA_MS)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    anterior.visibility = View.GONE
                    anterior.translationX = 0f
                    anterior.alpha = 1f
                    anterior.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                }
                .start()
            destino.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(DURACAO_TRANSICAO_ETAPA_MS)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    animandoEtapa = false
                    atualizarResumo()
                    botaoVoltarEtapa.isEnabled = !estado.carregando
                    progressoEtapa.requestFocus()
                }
                .start()
        } else {
            listOf(etapaTrabalho, etapaDivulgacao, etapaPagamento).forEach { secao ->
                secao.animate().cancel()
                secao.visibility = if (secao === destino) View.VISIBLE else View.GONE
                secao.translationX = 0f
                secao.alpha = 1f
                secao.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            }
            animandoEtapa = false
        }
        val titulo = context.getString(when (etapaAtual) {
            0 -> R.string.anuncio_etapa_trabalho
            1 -> R.string.anuncio_etapa_divulgacao
            else -> R.string.anuncio_etapa_pagamento
        })
        progressoEtapa.text = context.getString(R.string.anuncio_etapa_titulo, etapaAtual + 1, titulo)
        barraProgresso.progress = etapaAtual + 1
        barraProgresso.contentDescription = context.getString(R.string.anuncio_etapa_progresso, etapaAtual + 1)
        atualizarTextoBotaoConfirmar()
        botaoVoltarEtapa.text = context.getString(if (etapaAtual == 0) R.string.perfil_voltar
            else R.string.anuncio_etapa_voltar)
        botaoVoltarEtapa.isEnabled = !animandoEtapa && !estado.carregando
        atualizarResumo()
        if (!animandoEtapa) post { progressoEtapa.requestFocus() }
    }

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
        val rascunho = rascunhoAtual()
        val validoNaEtapa = when (etapaAtual) {
            0 -> rascunho.podeAvancarTrabalho()
            1 -> rascunho.podeAvancarDivulgacao()
            else -> rascunho.podeContinuar(estado.perfil?.documentoPagador) && enderecoCobrancaValido
        }
        val podeAvancar = validoNaEtapa && !animandoEtapa && !estado.carregando &&
            (etapaAtual != 2 || estado.pagamentoAnuncio?.status != "PAGO")
        botaoConfirmar.isEnabled = podeAvancar
        botaoConfirmar.alpha = if (podeAvancar) 1f else 0.55f
        dica.visibility = if (validoNaEtapa) View.GONE else View.VISIBLE
        dica.text = if (etapaAtual == 0) {
            erroJornada() ?: context.getString(R.string.jornada_dica_sem_jornada)
        } else context.getString(when (etapaAtual) {
            1 -> when {
                !pushSelecionado && !bannerSelecionado -> R.string.anuncio_dica_sem_divulgacao
                pushSelecionado && datasPush.isEmpty() -> R.string.anuncio_dica_sem_data_push
                else -> R.string.anuncio_dica_sem_inicio_banner
            }
            else -> when {
                formaPagamento == FormaPagamentoAnuncio.CARTAO_CREDITO &&
                    (!cartoesCarregados || cartoes.isEmpty() || cartaoSelecionadoId == null) -> R.string.anuncio_dica_sem_cartao
                formaPagamento == FormaPagamentoAnuncio.PIX && !documentoPagadorValido ->
                    R.string.pix_documento_cadastro_pendente
                !enderecoCobrancaValido -> R.string.anuncio_dica_endereco_cobranca
                else -> R.string.anuncio_dica_sem_cartao
            }
        })
    }

    private fun erroJornada(): String? {
        if (jornadas.size > MAXIMO_JORNADAS) return context.getString(R.string.jornada_limite_atingido)
        if (jornadas.isEmpty()) return context.getString(R.string.jornada_dica_sem_jornada)
        if (jornadas.distinct().size != jornadas.size) return context.getString(R.string.jornada_duplicada)
        return jornadas.firstNotNullOfOrNull { it.validar() }
    }

    private fun confirmar() {
        val pagamento = estado.pagamentoAnuncio
        val rascunho = rascunhoAtual()
        if (!rascunho.podeContinuar(estado.perfil?.documentoPagador)
            || estado.perfil?.enderecoCobranca?.valido() != true) return
        salvar()
        if (pagamento != null && pagamento.formaPagamento == formaPagamento && pagamento.status in
            setOf("PROCESSANDO", "PENDENTE", "INDETERMINADO")) {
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
