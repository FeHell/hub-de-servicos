package br.com.hubdeservicos.android.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Typeface
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import br.com.hubdeservicos.android.R
import java.time.YearMonth

internal data class ResumoCartaoTokenizado(val bandeira: String, val ultimosQuatro: String, val principal: Boolean) {
    init { require(ultimosQuatro.matches(Regex("[0-9]{4}"))) }
}

internal class CartaoCreditoView(
    context: Context,
    estado: Estado,
    private val adicionarCartao: (String, String, String, String, String) -> Unit,
    private val excluirCartao: (String) -> Unit,
    private val voltar: () -> Unit,
    rotuloVoltar: Int = R.string.perfil_voltar
) : LinearLayout(context) {
    private val listaCartoes = LinearLayout(context).apply { orientation = VERTICAL }
    private val mensagens = LinearLayout(context).apply { orientation = VERTICAL }
    private val formularioCampos = LinearLayout(context).apply { orientation = VERTICAL }
    private val numero = context.entrada(InputType.TYPE_CLASS_NUMBER, context.getString(R.string.cartao_numero))
        .apply { aplicarMascaraNumeroCartao() }
    private val titular = context.entrada(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS,
        context.getString(R.string.cartao_titular))
    private val documento = context.entrada(InputType.TYPE_CLASS_NUMBER,
        context.getString(R.string.cartao_documento_titular)).apply { aplicarMascaraDocumentoCartao() }
    private val validade = context.entrada(InputType.TYPE_CLASS_NUMBER,
        context.getString(R.string.cartao_validade)).apply { aplicarMascaraValidadeCartao() }
    private val cvv = context.entrada(InputType.TYPE_CLASS_NUMBER, context.getString(R.string.cartao_cvv))
    private val avisoValidacao = context.texto(context.getString(R.string.cartao_erro), 14,
        R.color.gastro_terracota).apply { visibility = View.GONE }
    private val botaoAdicionar: Button = context.botaoCadastro(R.string.cartao_credito_adicionar, true) {
        enviar()
    }
    private val botaoAdicionarOutro: Button = context.botaoCadastro(R.string.cartao_adicionar_outro, true) {
        formularioAbertoManualmente = true
        formularioAberto = true
        aplicarVisibilidadeFormulario()
    }.apply { visibility = View.GONE }
    private var estadoAtualizado = estado
    private var formularioAberto = false
    private var formularioAbertoManualmente = false
    private var estadoSucessoAnterior = false

    init {
        orientation = VERTICAL
        background = context.superficie(R.color.gastro_papel, 18, R.color.gastro_linha)
        setPadding(context.dp(18), context.dp(18), context.dp(18), context.dp(18))

        adicionar(context.texto(context.getString(R.string.cartao_credito_titulo), 27, R.color.gastro_oliva,
            Typeface.create("serif", Typeface.BOLD)).apply { isAccessibilityHeading = true })
        adicionar(context.texto(context.getString(R.string.cartao_credito_descricao), 16, R.color.gastro_texto), 10)
        adicionar(listaCartoes, 12)
        adicionar(botaoAdicionarOutro, 12)
        formularioCampos.adicionar(numero, 14)
        formularioCampos.adicionar(titular, 8)
        formularioCampos.adicionar(documento, 8)
        formularioCampos.adicionar(validade, 8)
        formularioCampos.adicionar(cvv, 8)
        formularioCampos.adicionar(avisoValidacao, 8)
        formularioCampos.adicionar(botaoAdicionar, 16)
        adicionar(formularioCampos)
        adicionar(mensagens, 8)
        adicionar(context.botaoCadastro(rotuloVoltar, true, false, voltar), 8)
        atualizar(estado)
    }

    fun atualizar(estado: Estado) {
        estadoAtualizado = estado
        renderizarCartoes(estado)
        renderizarMensagens(estado)
        botaoAdicionar.isEnabled = !estado.carregando
        botaoAdicionar.alpha = if (estado.carregando) 0.55f else 1f

        val sucesso = estado.mensagem == R.string.cartao_sucesso
        if (sucesso && !estadoSucessoAnterior) {
            limparCampos()
            formularioAbertoManualmente = false
            formularioAberto = false
        } else if (!estado.cartoesCarregados) {
            formularioAberto = false
        } else if (estado.cartoes.isEmpty()) {
            formularioAbertoManualmente = false
            formularioAberto = true
        } else if (!formularioAbertoManualmente) {
            formularioAberto = false
        }
        estadoSucessoAnterior = sucesso
        aplicarVisibilidadeFormulario()
    }

    private fun aplicarVisibilidadeFormulario() {
        formularioCampos.visibility = if (formularioAberto) View.VISIBLE else View.GONE
        botaoAdicionarOutro.visibility = if (estadoAtualizado.cartoesCarregados &&
            estadoAtualizado.cartoes.isNotEmpty() && !formularioAberto) View.VISIBLE else View.GONE
    }

    private fun renderizarCartoes(estado: Estado) {
        listaCartoes.removeAllViews()
        if (estado.cartoes.isEmpty()) {
            val mensagem = if (estado.cartoesCarregados) R.string.cartao_sem_cartoes
                else R.string.cartao_carregando
            listaCartoes.adicionar(context.texto(context.getString(mensagem), 14, R.color.gastro_texto_suave))
        }
        for (cartao in estado.cartoes) {
            listaCartoes.adicionar(LinearLayout(context).apply {
                orientation = VERTICAL
                background = context.superficie(R.color.gastro_fundo, 12, R.color.gastro_linha)
                setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
                adicionar(context.texto(context.getString(R.string.cartao_credito_final,
                    cartao.bandeira, cartao.ultimosQuatro), 16, R.color.gastro_texto))
                adicionar(context.botaoCadastro(R.string.cartao_remover, !estado.carregando, false) {
                    AlertDialog.Builder(context)
                        .setTitle(R.string.cartao_remover_titulo)
                        .setMessage(context.getString(R.string.cartao_remover_confirmacao,
                            cartao.bandeira, cartao.ultimosQuatro))
                        .setNegativeButton(R.string.cancelar, null)
                        .setPositiveButton(R.string.cartao_remover) { _, _ -> excluirCartao(cartao.id) }
                        .show()
                }, 8)
            }, 12)
        }
    }

    private fun renderizarMensagens(estado: Estado) {
        mensagens.removeAllViews()
        estado.mensagem?.let { mensagens.adicionar(context.texto(context.getString(it), 14, R.color.gastro_oliva), 8) }
        estado.erro?.let { mensagens.adicionar(context.texto(context.getString(it), 14, R.color.gastro_terracota), 8) }
        estado.erroPerfil?.let { mensagens.adicionar(context.texto(it, 14, R.color.gastro_terracota), 8) }
    }

    private fun enviar() {
        val pan = numero.text.toString().filter(Char::isDigit)
        val nome = titular.text.toString().trim()
        val documentoNormalizado = documento.text.toString().filter(Char::isDigit)
        val exp = validade.text.toString()
        val codigo = cvv.text.toString().filter(Char::isDigit)
        val partesValidade = exp.split('/')
        val validadeValida = if (partesValidade.size == 2) {
            val mes = partesValidade[0].toIntOrNull()
            val anoTexto = partesValidade[1].filter(Char::isDigit)
            val ano = anoTexto.toIntOrNull()?.let { if (anoTexto.length == 2) 2000 + it else it }
            mes in 1..12 && ano != null && ano in 2000..2099 &&
                YearMonth.of(ano, mes!!).isAfter(YearMonth.now().minusMonths(1))
        } else false
        val dadosValidos = pan.length in 13..16 && luhnValido(pan) && nome.isNotBlank() &&
            documentoNormalizado.length in setOf(11, 14) && validadeValida && codigo.length in 3..4
        if (!dadosValidos) {
            avisoValidacao.visibility = View.VISIBLE
            return
        }

        avisoValidacao.visibility = View.GONE
        adicionarCartao(pan, nome, documentoNormalizado, exp, codigo)
    }

    private fun limparCampos() {
        numero.text.clear()
        titular.text.clear()
        documento.text.clear()
        validade.text.clear()
        cvv.text.clear()
        avisoValidacao.visibility = View.GONE
    }

    private fun luhnValido(numero: String): Boolean {
        var soma = 0
        for ((indice, caractere) in numero.reversed().withIndex()) {
            var digito = caractere.digitToInt()
            if (indice % 2 == 1) {
                digito *= 2
                if (digito > 9) digito -= 9
            }
            soma += digito
        }
        return soma % 10 == 0
    }
}
