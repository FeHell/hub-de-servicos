package br.com.hubdeservicos.android.ui

import android.content.Context
import android.graphics.Typeface
import android.widget.LinearLayout
import android.view.View
import java.time.YearMonth
import android.text.InputType
import br.com.hubdeservicos.android.ui.Estado
import br.com.hubdeservicos.android.R

internal data class ResumoCartaoTokenizado(val bandeira: String, val ultimosQuatro: String, val principal: Boolean) {
    init {
        require(ultimosQuatro.matches(Regex("[0-9]{4}")))
    }
}

internal class CartaoCreditoView(
    context: Context,
    estado: Estado,
    adicionarCartao: (String, String, String, String) -> Unit,
    voltar: () -> Unit
) : LinearLayout(context) {
    init {
        orientation = VERTICAL
        background = context.superficie(R.color.gastro_papel, 18, R.color.gastro_linha)
        setPadding(context.dp(18), context.dp(18), context.dp(18), context.dp(18))

        adicionar(context.texto(context.getString(R.string.cartao_credito_titulo), 27, R.color.gastro_oliva,
            Typeface.create("serif", Typeface.BOLD)).apply { isAccessibilityHeading = true })
        adicionar(context.texto(context.getString(R.string.cartao_credito_descricao), 16, R.color.gastro_texto), 10)

        if (estado.cartoes.isEmpty()) {
            adicionar(context.texto(context.getString(R.string.cartao_credito_em_breve), 14, R.color.gastro_texto_suave), 12)
        }
        for (cartao in estado.cartoes) {
            adicionar(LinearLayout(context).apply {
                orientation = VERTICAL
                background = context.superficie(R.color.gastro_fundo, 12, R.color.gastro_linha)
                setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
                adicionar(context.texto(context.getString(R.string.cartao_credito_final,
                    cartao.bandeira, cartao.ultimosQuatro), 16, R.color.gastro_texto))
            }, 12)
        }
        val numero = context.entrada(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
            context.getString(R.string.cartao_numero))
        val titular = context.entrada(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS,
            context.getString(R.string.cartao_titular))
        val validade = context.entrada(InputType.TYPE_CLASS_DATETIME, context.getString(R.string.cartao_validade))
        val cvv = context.entrada(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
            context.getString(R.string.cartao_cvv))
        val aviso = context.texto(context.getString(R.string.cartao_erro), 14, R.color.gastro_terracota).apply {
            visibility = View.GONE
        }
        adicionar(numero, 14)
        adicionar(titular, 8)
        adicionar(validade, 8)
        adicionar(cvv, 8)
        adicionar(aviso, 8)
        estado.mensagem?.let { adicionar(context.texto(context.getString(it), 14, R.color.gastro_oliva), 8) }
        estado.erro?.let { adicionar(context.texto(context.getString(it), 14, R.color.gastro_terracota), 8) }
        adicionar(context.botaoCadastro(R.string.cartao_credito_adicionar, !estado.carregando) {
            val pan = numero.text.toString()
            val nome = titular.text.toString()
            val exp = validade.text.toString()
            val codigo = cvv.text.toString()
            val numeroNormalizado = pan.filter(Char::isDigit)
            val partesValidade = exp.split('/')
            val validadeValida = if (partesValidade.size == 2) {
                val mes = partesValidade[0].toIntOrNull()
                val anoTexto = partesValidade[1].filter(Char::isDigit)
                val ano = anoTexto.toIntOrNull()?.let { if (anoTexto.length == 2) 2000 + it else it }
                mes in 1..12 && ano != null && ano in 2000..2099 && YearMonth.of(ano, mes!!).isAfter(YearMonth.now().minusMonths(1))
            } else false
            val dadosValidos = numeroNormalizado.length in 13..19 && luhnValido(numeroNormalizado) &&
                nome.isNotBlank() && validadeValida && codigo.length in 3..4 && codigo.all(Char::isDigit)
            if (!dadosValidos) {
                aviso.visibility = View.VISIBLE
                return@botaoCadastro
            }
            aviso.visibility = View.GONE
            numero.text.clear()
            titular.text.clear()
            validade.text.clear()
            cvv.text.clear()
            adicionarCartao(pan, nome, exp, codigo)
        }, 16)
        adicionar(context.botaoCadastro(R.string.perfil_voltar, true, false, voltar), 8)
    }

    private fun luhnValido(numero: String): Boolean {
        var soma = 0
        val invertido = numero.reversed()
        for (indice in invertido.indices) {
            var digito = invertido[indice].digitToInt()
            if (indice % 2 == 1) {
                digito *= 2
                if (digito > 9) digito -= 9
            }
            soma += digito
        }
        return soma % 10 == 0
    }
}
