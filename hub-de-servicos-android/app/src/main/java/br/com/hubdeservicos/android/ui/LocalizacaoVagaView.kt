package br.com.hubdeservicos.android.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.rede.EnderecoGeocodificado
import br.com.hubdeservicos.android.rede.Nominatim
import java.util.Locale
import java.util.concurrent.Executors
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

// Tela de mapa para marcar onde fica a vaga. Usa osmdroid com os tiles gratuitos
// do OpenStreetMap e o Nominatim para buscar/reverter endereços, sem chave de API.
// O ponto confirmado é enviado ao backend pelo model e reabre na próxima sessão.
internal class LocalizacaoVagaView(
    context: Context,
    estado: Estado,
    private val voltar: () -> Unit,
    private val salvar: (LocalizacaoVaga) -> Unit,
    private val rotuloVoltar: Int = R.string.perfil_voltar
) : LinearLayout(context) {
    private val mapa: MapView by lazy {
        Configuration.getInstance().apply {
            load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            userAgentValue = context.packageName
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            setTilesScaledToDpi(true)
            minZoomLevel = 3.0
            maxZoomLevel = 19.0
            contentDescription = context.getString(R.string.localizacao_vaga_mapa)
        }
    }

    private var marcador: Marker? = null
    private var selecionada: LocalizacaoVaga? = estado.localizacaoVaga
    private var consulta = 0
    private var ativo = false
    private var atualizandoCampo = false

    private val fila = Executors.newSingleThreadExecutor()
    private val principal = Handler(Looper.getMainLooper())
    private val buscaPendente = Runnable { iniciarBusca() }

    private val campoBusca = context.entrada(
        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS,
        context.getString(R.string.localizacao_vaga_busca_hint)
    ).apply {
        filters = arrayOf(InputFilter.LengthFilter(120))
        imeOptions = EditorInfo.IME_ACTION_DONE
        // Espaço à direita para o texto não ficar embaixo do botão de limpar.
        setPaddingRelative(context.dp(14), context.dp(8), context.dp(48), context.dp(8))
    }
    private val botaoLimpar = ImageButton(context).apply {
        setImageResource(R.drawable.ic_limpar)
        background = context.acaoVisual(android.R.color.transparent, 22)
        contentDescription = context.getString(R.string.localizacao_vaga_limpar)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setPadding(context.dp(11), context.dp(11), context.dp(11), context.dp(11))
        visibility = View.GONE
        setOnClickListener { limparBusca() }
    }
    private val areaBusca = FrameLayout(context).apply {
        background = context.superficie(R.color.gastro_fundo, 12, R.color.gastro_campo_borda)
        addView(campoBusca, FrameLayout.LayoutParams(-1, -2))
        addView(botaoLimpar, FrameLayout.LayoutParams(context.dp(44), context.dp(44),
            Gravity.END or Gravity.CENTER_VERTICAL).apply { marginEnd = context.dp(2) })
    }
    private val listaResultados = LinearLayout(context).apply {
        orientation = VERTICAL
        background = context.superficie(R.color.gastro_papel, 12, R.color.gastro_linha)
        elevation = context.dp(3).toFloat()
        visibility = View.GONE
    }
    private val status = context.texto("", 14, R.color.gastro_texto_suave).apply {
        visibility = View.GONE
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private val endereco = context.texto("", 16, R.color.gastro_texto, Typeface.DEFAULT_BOLD).apply {
        setTextIsSelectable(true)
    }
    private val botaoConfirmar =
        context.botaoCadastro(R.string.localizacao_vaga_confirmar, false) { confirmar() }

    init {
        orientation = VERTICAL
        background = context.superficie(R.color.gastro_papel, 18, R.color.gastro_linha)
        setPadding(context.dp(18), context.dp(18), context.dp(18), context.dp(18))

        adicionar(context.texto(context.getString(R.string.localizacao_vaga_titulo), 27,
            R.color.gastro_oliva, Typeface.create("serif", Typeface.BOLD))
            .apply { isAccessibilityHeading = true })
        adicionar(context.texto(context.getString(R.string.localizacao_vaga_descricao), 16,
            R.color.gastro_texto), 10)

        adicionar(context.texto(context.getString(R.string.localizacao_vaga_busca_titulo), 18,
            R.color.gastro_oliva, Typeface.DEFAULT_BOLD)
            .apply { isAccessibilityHeading = true }, 18)
        // Autocomplete: enquanto o usuário digita, as sugestões aparecem logo abaixo do
        // campo. A consulta só vai para a rede após uma pausa curta na digitação.
        campoBusca.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(s: Editable?) {
                botaoLimpar.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
                if (atualizandoCampo) return
                principal.removeCallbacks(buscaPendente)
                // Descarta respostas de consultas anteriores e fecha a lista atual.
                consulta++
                campoBusca.error = null
                fecharSugestoes()
                val termo = s?.toString()?.trim().orEmpty()
                if (termo.length >= TAMANHO_MINIMO_BUSCA) {
                    principal.postDelayed(buscaPendente, ESPERA_DIGITACAO_MS)
                }
            }
        })
        campoBusca.setOnEditorActionListener { _, acao, _ ->
            if (acao != EditorInfo.IME_ACTION_DONE) return@setOnEditorActionListener false
            principal.removeCallbacks(buscaPendente)
            esconderTeclado()
            if (campoBusca.text.toString().trim().length >= TAMANHO_MINIMO_BUSCA) {
                iniciarBusca()
            } else {
                mostrarStatus(R.string.localizacao_vaga_busca_curta)
            }
            true
        }
        adicionar(areaBusca, 8)
        adicionar(listaResultados, 8)
        adicionar(status, 8)

        configurarMapa()
        val moldura = FrameLayout(context).apply {
            background = context.superficie(R.color.gastro_fundo, 14, R.color.gastro_linha)
            addView(mapa, FrameLayout.LayoutParams(-1, -1))
        }
        addView(moldura, LayoutParams(-1, context.dp(340)).apply { topMargin = context.dp(14) })
        adicionar(context.texto(context.getString(R.string.localizacao_vaga_instrucao), 13,
            R.color.gastro_texto_suave), 6)
        adicionar(context.texto(context.getString(R.string.localizacao_vaga_atribuicao), 11,
            R.color.gastro_texto_suave), 2)

        adicionar(LinearLayout(context).apply {
            orientation = VERTICAL
            background = context.superficie(R.color.gastro_fundo, 12, R.color.gastro_linha)
            setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
            adicionar(context.texto(context.getString(R.string.localizacao_vaga_selecionada_titulo),
                15, R.color.gastro_texto, Typeface.DEFAULT_BOLD))
            adicionar(endereco, 6)
        }, 16)
        adicionar(botaoConfirmar, 14)
        adicionar(context.botaoCadastro(rotuloVoltar, true, false, voltar), 8)

        centralizarMapa()
        mostrarSelecao()
        atualizarConfirmar()
    }

    private fun configurarMapa() {
        mapa.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(ponto: GeoPoint?): Boolean {
                ponto?.let { selecionarPonto(it) }
                return true
            }

            override fun longPressHelper(ponto: GeoPoint?): Boolean = false
        }))
        // O mapa fica dentro de um ScrollView: enquanto o dedo está nele, a rolagem da
        // página não pode roubar o gesto de arrastar o mapa.
        mapa.setOnTouchListener { visao, evento ->
            when (evento.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                    visao.parent?.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    visao.parent?.requestDisallowInterceptTouchEvent(false)
            }
            false
        }
    }

    private fun centralizarMapa() {
        val (ponto, zoom) = selecionada?.let {
            GeoPoint(it.latitude, it.longitude) to 16.0
        } ?: ultimaLocalizacao()?.let {
            GeoPoint(it.latitude, it.longitude) to 15.0
        } ?: (GeoPoint(BRASIL_LATITUDE, BRASIL_LONGITUDE) to 4.0)
        mapa.controller.setZoom(zoom)
        mapa.controller.setCenter(ponto)
        selecionada?.let { posicionarMarcador(GeoPoint(it.latitude, it.longitude)) }
    }

    @SuppressLint("MissingPermission")
    private fun ultimaLocalizacao(): Location? {
        if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED) return null
        val gerente = context.getSystemService(LocationManager::class.java) ?: return null
        return runCatching {
            listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                .filter(gerente::isProviderEnabled)
                .mapNotNull(gerente::getLastKnownLocation)
                .maxByOrNull { it.time }
        }.getOrNull()
    }

    private fun iniciarBusca() {
        val termo = campoBusca.text.toString().trim().replace(Regex("\\s+"), " ")
        if (termo.length < TAMANHO_MINIMO_BUSCA) {
            fecharSugestoes()
            return
        }
        campoBusca.error = null
        mostrarStatus(R.string.localizacao_vaga_buscando)
        val id = ++consulta
        fila.execute {
            val resultado = runCatching { Nominatim.buscar(termo) }
            principal.post {
                if (id != consulta) return@post
                resultado.fold(
                    onSuccess = { enderecos ->
                        if (enderecos.isEmpty()) {
                            fecharSugestoes(manterStatus = true)
                            mostrarStatus(R.string.localizacao_vaga_nenhum_resultado)
                        } else {
                            mostrarStatus(null)
                            mostrarResultados(enderecos)
                        }
                    },
                    onFailure = {
                        fecharSugestoes(manterStatus = true)
                        mostrarStatus(R.string.localizacao_vaga_busca_indisponivel)
                    }
                )
            }
        }
    }

    private fun fecharSugestoes(manterStatus: Boolean = false) {
        listaResultados.removeAllViews()
        listaResultados.visibility = View.GONE
        if (!manterStatus) mostrarStatus(null)
    }

    private fun selecionarSugestao(sugestao: EnderecoGeocodificado) {
        // Preserva o número digitado pelo usuário mesmo quando o Nominatim devolve
        // apenas o nome da rua.
        val rotulo = preservarNumero(sugestao.rotulo, numeroDoEndereco(campoBusca.text.toString()))
        atualizandoCampo = true
        campoBusca.setText(rotulo)
        campoBusca.setSelection(campoBusca.text.length)
        atualizandoCampo = false
        campoBusca.error = null
        fecharSugestoes()
        esconderTeclado()
        selecionarPonto(
            GeoPoint(sugestao.latitude, sugestao.longitude),
            rotulo,
            aproximar = true
        )
    }

    private fun limparBusca() {
        principal.removeCallbacks(buscaPendente)
        consulta++
        atualizandoCampo = true
        campoBusca.setText("")
        atualizandoCampo = false
        campoBusca.error = null
        fecharSugestoes()
        campoBusca.requestFocus()
        context.getSystemService(InputMethodManager::class.java)
            ?.showSoftInput(campoBusca, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun mostrarResultados(enderecos: List<EnderecoGeocodificado>) {
        listaResultados.removeAllViews()
        enderecos.forEachIndexed { indice, sugestao ->
            if (indice > 0) {
                listaResultados.addView(View(context).apply {
                    setBackgroundColor(context.getColor(R.color.gastro_linha))
                }, LayoutParams(-1, context.dp(1)).apply {
                    marginStart = context.dp(12)
                    marginEnd = context.dp(12)
                })
            }
            val item = LinearLayout(context).apply {
                orientation = VERTICAL
                background = context.acaoVisual(android.R.color.transparent, 0)
                setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
                isFocusable = true
                contentDescription = sugestao.rotulo
                adicionar(context.texto(sugestao.rotulo, 14, R.color.gastro_texto)
                    .apply { maxLines = 3 }, 0)
                setOnClickListener { selecionarSugestao(sugestao) }
            }
            listaResultados.addView(item, LayoutParams(-1, -2))
        }
        listaResultados.visibility = View.VISIBLE
    }

    private fun selecionarPonto(ponto: GeoPoint, rotulo: String? = null, aproximar: Boolean = false) {
        principal.removeCallbacks(buscaPendente)
        fecharSugestoes()
        posicionarMarcador(ponto)
        mapa.controller.animateTo(ponto)
        if (aproximar) mapa.controller.setZoom(16.0)
        val resumo = rotulo?.trim()?.takeIf { it.isNotEmpty() } ?: coordenadas(ponto)
        selecionada = LocalizacaoVaga(ponto.latitude, ponto.longitude, resumirEndereco(resumo))
        mostrarSelecao()
        atualizarConfirmar()
        if (rotulo.isNullOrBlank()) {
            // Ao tocar direto no mapa, limpa a busca antiga e tenta obter o endereço do ponto.
            esconderTeclado()
            atualizandoCampo = true
            campoBusca.setText("")
            atualizandoCampo = false
            buscarEnderecoReverso(ponto)
        }
    }

    private fun posicionarMarcador(ponto: GeoPoint) {
        marcador?.let { mapa.overlays.remove(it) }
        val icone = context.getDrawable(R.drawable.gastro_pin)?.mutate()?.apply {
            setBounds(0, 0, context.dp(34), context.dp(44))
        }
        val novo = Marker(mapa).apply {
            position = ponto
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            icon = icone
            title = context.getString(R.string.localizacao_vaga_marcador)
        }
        mapa.overlays.add(novo)
        marcador = novo
        mapa.invalidate()
    }

    // Depois de tocar no mapa, tenta transformar as coordenadas em um endereço legível.
    private fun buscarEnderecoReverso(ponto: GeoPoint) {
        val id = ++consulta
        mostrarStatus(R.string.localizacao_vaga_obtendo_endereco)
        fila.execute {
            val nome = runCatching { Nominatim.reverso(ponto.latitude, ponto.longitude) }.getOrNull()
            principal.post {
                if (id != consulta) return@post
                val atual = selecionada ?: return@post
                if (atual.latitude != ponto.latitude || atual.longitude != ponto.longitude) return@post
                if (nome.isNullOrBlank()) {
                    mostrarStatus(R.string.localizacao_vaga_endereco_indisponivel)
                } else {
                    selecionada = atual.copy(rotulo = resumirEndereco(nome))
                    atualizandoCampo = true
                    campoBusca.setText(selecionada?.rotulo.orEmpty())
                    atualizandoCampo = false
                    mostrarSelecao()
                    mostrarStatus(null)
                }
                atualizarConfirmar()
            }
        }
    }

    private fun mostrarSelecao() {
        val local = selecionada
        if (local == null) {
            endereco.text = context.getString(R.string.localizacao_vaga_sem_selecao)
            endereco.setTextColor(context.getColor(R.color.gastro_texto_suave))
        } else {
            endereco.text = local.rotulo.ifBlank {
                coordenadas(GeoPoint(local.latitude, local.longitude))
            }
            endereco.setTextColor(context.getColor(R.color.gastro_texto))
        }
    }

    private fun atualizarConfirmar() {
        val habilitado = selecionada != null
        botaoConfirmar.isEnabled = habilitado
        botaoConfirmar.alpha = if (habilitado) 1f else 0.55f
    }

    private fun confirmar() {
        val local = selecionada ?: return
        val rotulo = local.rotulo.ifBlank {
            coordenadas(GeoPoint(local.latitude, local.longitude))
        }
        Toast.makeText(context, R.string.localizacao_vaga_anexada, Toast.LENGTH_SHORT).show()
        salvar(local.copy(rotulo = resumirEndereco(rotulo)))
    }

    private fun mostrarStatus(mensagem: Int?) {
        if (mensagem == null) {
            status.visibility = View.GONE
        } else {
            status.text = context.getString(mensagem)
            status.visibility = View.VISIBLE
        }
    }

    private fun esconderTeclado() {
        context.getSystemService(InputMethodManager::class.java)
            ?.hideSoftInputFromWindow(campoBusca.windowToken, 0)
        campoBusca.clearFocus()
    }

    private fun coordenadas(ponto: GeoPoint) = context.getString(
        R.string.localizacao_vaga_coordenadas,
        String.format(Locale.forLanguageTag("pt-BR"), "%.5f", ponto.latitude),
        String.format(Locale.forLanguageTag("pt-BR"), "%.5f", ponto.longitude)
    )

    fun aoRetomar() {
        if (ativo) return
        ativo = true
        mapa.onResume()
    }

    fun aoPausar() {
        if (!ativo) return
        ativo = false
        mapa.onPause()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        aoRetomar()
    }

    override fun onDetachedFromWindow() {
        aoPausar()
        principal.removeCallbacks(buscaPendente)
        principal.removeCallbacksAndMessages(null)
        fila.shutdownNow()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val TAMANHO_MINIMO_BUSCA = 3
        const val ESPERA_DIGITACAO_MS = 400L
        const val BRASIL_LATITUDE = -15.793889
        const val BRASIL_LONGITUDE = -47.882778
    }
}
