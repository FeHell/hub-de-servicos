package br.com.hubdeservicos.android.ui

import android.content.Context
import android.graphics.Typeface
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.text.method.DigitsKeyListener
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.EnderecoCobranca
import br.com.hubdeservicos.android.auth.PapelUsuario
import br.com.hubdeservicos.android.auth.Remuneracao
import br.com.hubdeservicos.android.rede.ResultadoCep
import br.com.hubdeservicos.android.rede.cepParaConsulta

internal class CadastroView(context: Context, private val estado: Estado, private val model: AutenticacaoModel,
                            private val consultarCep: (String, (ResultadoCep) -> Unit) -> Unit,
                            private val sair: () -> Unit) :
    LinearLayout(context) {
    private val habilitado = !estado.carregando

    init {
        orientation = VERTICAL
        background = context.superficie(R.color.gastro_papel, 18, R.color.gastro_linha)
        setPadding(context.dp(18), context.dp(18), context.dp(18), context.dp(18))
        adicionar(context.texto(context.getString(R.string.perfil_titulo), 27, R.color.gastro_oliva,
            Typeface.create("serif", Typeface.BOLD)).apply { isAccessibilityHeading = true })
        estado.mensagem?.let { mensagem(context.getString(it), R.color.gastro_oliva) }
        (estado.erroPerfil ?: estado.erro?.let(context::getString))?.let { mensagem(it, R.color.gastro_erro) }
        if (estado.perfil == null || estado.perfil?.pendencias.orEmpty().isNotEmpty()) {
            adicionar(PendenciasCadastroView(context, estado.perfil, !estado.carregando, abrir = {},
                mostrarAcao = false), 12)
        }
        adicionar(PreferenciasHomeView(context, estado, model::selecionarPapel), 22)
        perfil()
        if (estado.podeAcessar(Tela.CARTAO_CREDITO) || estado.podeAcessar(Tela.LOCALIZACAO_VAGA)) {
            adicionar(context.texto(context.getString(R.string.perfil_empresa_secao), 19,
                R.color.gastro_oliva, Typeface.DEFAULT_BOLD).apply { isAccessibilityHeading = true }, 24)
            if (estado.podeAcessar(Tela.CARTAO_CREDITO)) {
                adicionar(context.botaoCadastro(R.string.cartao_credito_titulo, habilitado, false) {
                    model.abrirCartaoCredito(Tela.PERFIL)
                }, 12)
            }
            if (estado.podeAcessar(Tela.LOCALIZACAO_VAGA)) {
                adicionar(context.botaoCadastro(R.string.localizacao_vaga_botao, habilitado, false) {
                    model.abrirLocalizacaoVaga(Tela.PERFIL)
                }, 12)
                estado.localizacaoVaga?.let { local ->
                    adicionar(context.texto(
                        context.getString(R.string.localizacao_vaga_resumo, resumirEndereco(local.rotulo)),
                        14, R.color.gastro_texto_suave
                    ).apply { maxLines = 2 }, 6)
                }
            }
        }
        if (estado.carregando) adicionar(ProgressBar(context), 10)
        adicionar(context.botaoCadastro(
            if (estado.retornoPerfil == Tela.ENCONTRAR_TRABALHADOR) R.string.voltar_anuncio
            else R.string.perfil_voltar, habilitado, false, model::voltarHome), 8)
        adicionar(Button(context).apply {
            setText(R.string.sair)
            minimumHeight = context.dp(48)
            isAllCaps = false
            setTextColor(context.getColor(R.color.gastro_oliva))
            background = context.acaoVisual(R.color.gastro_terracota_clara, 12)
            isEnabled = habilitado
            alpha = if (isEnabled) 1f else 0.55f
            setOnClickListener { sair() }
        }, 20)
    }

    private fun perfil() {
        val nome = campo(R.string.perfil_nome,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS, estado.nome, 150)
        val telefone = campo(R.string.perfil_telefone, InputType.TYPE_CLASS_PHONE,
            estado.telefone, 32).apply { aplicarMascaraTelefone(estado.telefone) }
        adicionar(context.texto(context.getString(R.string.telefone_orientacao), 13,
            R.color.gastro_texto_suave), 4)

        val documentoPagador = campo(R.string.perfil_documento_pagador,
            InputType.TYPE_CLASS_NUMBER, MascaraCartao.documento(estado.perfil?.documentoPagador.orEmpty()), 18).apply {
            aplicarMascaraDocumentoCartao()
        }
        adicionar(context.texto(context.getString(R.string.perfil_documento_pagador_ajuda), 13,
            R.color.gastro_texto_suave), 4)

        adicionar(context.texto(context.getString(R.string.perfil_endereco_titulo), 18,
            R.color.gastro_oliva, Typeface.DEFAULT_BOLD).apply { isAccessibilityHeading = true }, 22)
        adicionar(context.texto(context.getString(R.string.perfil_endereco_ajuda), 14,
            R.color.gastro_texto_suave), 4)
        val endereco = estado.enderecoCobranca
        val cep = campo(R.string.anuncio_endereco_cep, InputType.TYPE_CLASS_NUMBER,
            formatarCep(endereco.cep), 9)
        val statusCep = context.texto("", 13, R.color.gastro_texto_suave).apply {
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        adicionar(statusCep, 2)
        val logradouro = campo(R.string.anuncio_endereco_logradouro, InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_CAP_WORDS, endereco.logradouro, 100)
        val numero = campo(R.string.anuncio_endereco_numero, InputType.TYPE_CLASS_TEXT, endereco.numero, 20)
        val complemento = campo(R.string.anuncio_endereco_complemento, InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_CAP_WORDS, endereco.complemento, 128)
        val bairro = campo(R.string.anuncio_endereco_bairro, InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_CAP_WORDS, endereco.bairro, 80)
        val cidade = campo(R.string.anuncio_endereco_cidade, InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_CAP_WORDS, endereco.cidade, 64)
        val uf = campo(R.string.anuncio_endereco_uf, InputType.TYPE_CLASS_TEXT,
            endereco.uf, 2).apply { filters = arrayOf(InputFilter.LengthFilter(2), InputFilter.AllCaps()) }
        aplicarMascaraCep(cep)
        configurarBuscaCep(cep, statusCep, logradouro, bairro, cidade, uf)

        val temRemuneracao = estado.perfil?.papeis?.contains(PapelUsuario.TRABALHADOR) == true
        val hora = if (temRemuneracao) {
            adicionar(context.texto(context.getString(R.string.remuneracao_titulo), 18, R.color.gastro_oliva,
                Typeface.DEFAULT_BOLD).apply { isAccessibilityHeading = true }, 20)
            campo(R.string.remuneracao_hora, InputType.TYPE_CLASS_NUMBER, "", 40).apply {
                aplicarMascaraMoeda(estado.remuneracao?.valorHora)
            }
        } else null
        val diaria = if (temRemuneracao) campo(R.string.remuneracao_diaria, InputType.TYPE_CLASS_NUMBER, "", 40).apply {
            aplicarMascaraMoeda(estado.remuneracao?.valorDiaria)
        } else null

        adicionar(context.botaoCadastro(R.string.perfil_salvar, habilitado) {
            if (telefone.text.isNotBlank() && !EstadoTelefone.valido(telefone.text)) {
                telefone.error = context.getString(R.string.telefone_invalido)
                telefone.requestFocus()
                return@botaoCadastro
            }
            val documento = documentoPagador.text.toString().filter(Char::isDigit)
            if (documento.isNotEmpty() && !documentoCredenciamentoValido(documento)) {
                documentoPagador.error = context.getString(R.string.perfil_documento_pagador_invalido)
                documentoPagador.requestFocus()
                return@botaoCadastro
            }
            val remuneracao = if (hora != null && diaria != null) {
                Remuneracao(MascaraMoeda.valor(hora.text), MascaraMoeda.valor(diaria.text))
            } else null
            val enderecoCobranca = EnderecoCobranca(
                cep = cep.text.toString().filter(Char::isDigit),
                logradouro = logradouro.text.toString().trim(),
                numero = numero.text.toString().trim(),
                complemento = complemento.text.toString().trim(),
                bairro = bairro.text.toString().trim(),
                cidade = cidade.text.toString().trim(),
                uf = uf.text.toString().trim().uppercase()
            )
            val exigeEnderecoCompleto = estado.retornoPerfil == Tela.ENCONTRAR_TRABALHADOR ||
                enderecoCobranca.possuiAlgumDado()
            if (exigeEnderecoCompleto && !enderecoCobranca.valido()) {
                val campoPendente = when {
                    enderecoCobranca.cep.filter(Char::isDigit).length != 8 -> cep
                    enderecoCobranca.logradouro.isBlank() -> logradouro
                    enderecoCobranca.numero.isBlank() -> numero
                    enderecoCobranca.bairro.isBlank() -> bairro
                    enderecoCobranca.cidade.isBlank() -> cidade
                    else -> uf
                }
                campoPendente.error = context.getString(R.string.perfil_endereco_invalido)
                campoPendente.requestFocus()
                return@botaoCadastro
            }
            model.editarPerfil(nome.text.toString(), MascaraTelefone.nacional(telefone.text), remuneracao,
                enderecoCobranca, documento)
            esconderTeclado()
            model.salvarPerfil()
        }, 18)
    }

    private fun campo(rotulo: Int, tipo: Int, valor: String, limite: Int): EditText {
        val campo = context.entrada(tipo).apply {
            background = context.superficie(R.color.gastro_papel, 12, R.color.gastro_campo_borda)
            setText(valor)
            filters = arrayOf(InputFilter.LengthFilter(limite))
            isEnabled = habilitado
        }
        adicionar(context.texto(context.getString(rotulo), 14, R.color.gastro_texto, Typeface.DEFAULT_BOLD)
            .apply { labelFor = campo.id }, 14)
        adicionar(campo, 6)
        return campo
    }

    private fun mensagem(conteudo: String, cor: Int) {
        adicionar(context.texto(conteudo, 15, cor).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }, 10)
    }

    private fun esconderTeclado() {
        context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(windowToken, 0)
    }

    private fun aplicarMascaraCep(campo: EditText) {
        campo.keyListener = DigitsKeyListener.getInstance("0123456789-")
        campo.addTextChangedListener(object : TextWatcher {
            private var formatando = false
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable) {
                if (formatando) return
                val cursor = campo.selectionStart.coerceIn(0, s.length)
                val digitosAntes = s.substring(0, cursor).count(Char::isDigit)
                val formatado = formatarCep(s.toString())
                if (formatado == s.toString()) return
                var vistos = 0
                val novoCursor = if (digitosAntes == 0) 0 else
                    formatado.indexOfFirst { it.isDigit() && ++vistos == digitosAntes }
                        .let { if (it < 0) formatado.length else it + 1 }
                formatando = true
                try {
                    s.replace(0, s.length, formatado)
                    campo.setSelection(novoCursor.coerceAtMost(s.length))
                } finally {
                    formatando = false
                }
            }
        })
    }

    private fun configurarBuscaCep(cep: EditText, status: android.widget.TextView, logradouro: EditText,
                                   bairro: EditText, cidade: EditText, uf: EditText) {
        var emConsulta: String? = null
        var ultimoCep = cepParaConsulta(cep.text.toString()).takeIf {
            logradouro.text.isNotBlank() && cidade.text.isNotBlank()
        }
        cep.setOnFocusChangeListener { _, temFoco ->
            if (temFoco || !isAttachedToWindow || cep.text.isBlank()) return@setOnFocusChangeListener
            val consultado = cepParaConsulta(cep.text.toString())
            if (consultado == null) {
                status.setText(R.string.anuncio_cep_invalido)
                status.visibility = View.VISIBLE
                return@setOnFocusChangeListener
            }
            if (consultado == emConsulta || consultado == ultimoCep) return@setOnFocusChangeListener
            emConsulta = consultado
            status.setText(R.string.anuncio_cep_buscando)
            status.visibility = View.VISIBLE
            val originais = listOf(logradouro.text.toString(), bairro.text.toString(),
                cidade.text.toString(), uf.text.toString())
            consultarCep(consultado) { resultado ->
                if (!isAttachedToWindow || emConsulta != consultado ||
                    cepParaConsulta(cep.text.toString()) != consultado) return@consultarCep
                emConsulta = null
                when (resultado) {
                    is ResultadoCep.Encontrado -> {
                        ultimoCep = consultado
                        fun preencher(campo: EditText, original: String, valor: String) {
                            if (campo.text.toString() == original && valor.isNotBlank()) campo.setText(valor)
                        }
                        preencher(logradouro, originais[0], resultado.logradouro)
                        preencher(bairro, originais[1], resultado.bairro)
                        resultado.municipio?.let {
                            preencher(cidade, originais[2], it.nome)
                            preencher(uf, originais[3], it.uf)
                        }
                        status.visibility = View.GONE
                    }
                    ResultadoCep.NaoEncontrado -> {
                        ultimoCep = consultado
                        status.setText(R.string.anuncio_cep_nao_encontrado)
                    }
                    ResultadoCep.Indisponivel -> status.setText(R.string.anuncio_cep_indisponivel)
                    ResultadoCep.Invalido -> status.setText(R.string.anuncio_cep_invalido)
                }
            }
        }
    }

    private fun formatarCep(valor: String): String {
        val digitos = valor.filter(Char::isDigit).take(8)
        return if (digitos.length > 5) digitos.take(5) + "-" + digitos.drop(5) else digitos
    }
}

internal fun Context.botaoCadastro(rotulo: Int, habilitado: Boolean, principal: Boolean = true, acao: () -> Unit) =
    Button(this).apply {
        setText(rotulo)
        isAllCaps = false
        minimumHeight = dp(48)
        setTextColor(getColor(if (principal) R.color.gastro_papel else R.color.gastro_oliva))
        background = acaoVisual(if (principal) R.color.gastro_oliva else R.color.gastro_terracota_clara, 12)
        isEnabled = habilitado
        alpha = if (habilitado) 1f else 0.55f
        setOnClickListener { acao() }
    }
