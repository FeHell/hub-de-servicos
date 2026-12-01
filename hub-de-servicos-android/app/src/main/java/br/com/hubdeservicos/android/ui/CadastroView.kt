package br.com.hubdeservicos.android.ui

import android.content.Context
import android.graphics.Typeface
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.PapelUsuario
import br.com.hubdeservicos.android.auth.Remuneracao

internal class CadastroView(context: Context, private val estado: Estado, private val model: AutenticacaoModel) :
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
        perfil()
        if (estado.carregando) adicionar(ProgressBar(context), 10)
    }

    private fun perfil() {
        val nome = campo(R.string.perfil_nome,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS, estado.nome, 150)
        val telefone = campo(R.string.perfil_telefone, InputType.TYPE_CLASS_PHONE,
            estado.telefone, 32).apply { aplicarMascaraTelefone(estado.telefone) }
        adicionar(context.texto(context.getString(R.string.telefone_orientacao), 13,
            R.color.gastro_texto_suave), 4)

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
            val remuneracao = if (hora != null && diaria != null) {
                Remuneracao(MascaraMoeda.valor(hora.text), MascaraMoeda.valor(diaria.text))
            } else null
            model.editarPerfil(nome.text.toString(), MascaraTelefone.nacional(telefone.text), remuneracao)
            esconderTeclado()
            model.salvarPerfil()
        }, 18)
        adicionar(context.botaoCadastro(R.string.perfil_voltar, habilitado, false, model::voltarHome), 8)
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
