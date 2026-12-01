package br.com.hubdeservicos.android.ui

import android.text.Editable
import android.text.TextWatcher
import android.text.method.DigitsKeyListener
import android.widget.EditText

internal object MascaraCartao {
    fun numero(valor: CharSequence): String {
        val digitos = valor.filter { it in '0'..'9' }.take(16)
        return buildString {
            digitos.forEachIndexed { indice, digito ->
                if (indice > 0 && indice % 4 == 0) append(' ')
                append(digito)
            }
        }
    }

    fun documento(valor: CharSequence): String {
        val digitos = valor.filter { it in '0'..'9' }.take(14)
        val cnpj = digitos.length > 11
        val separadores = if (cnpj) mapOf(2 to '.', 5 to '.', 8 to '/', 12 to '-')
            else mapOf(3 to '.', 6 to '.', 9 to '-')
        return buildString {
            digitos.forEachIndexed { indice, digito ->
                separadores[indice]?.let { append(it) }
                append(digito)
            }
        }
    }

    fun validade(valor: CharSequence): String {
        val digitos = valor.filter { it in '0'..'9' }.take(4)
        return if (digitos.length >= 2) "${digitos.take(2)}/${digitos.drop(2)}" else digitos.toString()
    }
}

internal fun EditText.aplicarMascaraNumeroCartao() = aplicarMascaraCartao("0123456789 ", MascaraCartao::numero)

internal fun EditText.aplicarMascaraDocumentoCartao() = aplicarMascaraCartao("0123456789./-", MascaraCartao::documento)

internal fun EditText.aplicarMascaraValidadeCartao() = aplicarMascaraCartao("0123456789/", MascaraCartao::validade)

private fun EditText.aplicarMascaraCartao(caracteresPermitidos: String, formatar: (CharSequence) -> String) {
    keyListener = DigitsKeyListener.getInstance(caracteresPermitidos)
    addTextChangedListener(object : TextWatcher {
        private var formatando = false

        override fun beforeTextChanged(texto: CharSequence, inicio: Int, removidos: Int, inseridos: Int) = Unit

        override fun onTextChanged(texto: CharSequence, inicio: Int, antes: Int, quantidade: Int) = Unit

        override fun afterTextChanged(texto: Editable) {
            if (formatando) return

            val cursor = selectionStart.coerceIn(0, texto.length)
            val digitosAntesDoCursor = texto.subSequence(0, cursor).count { it in '0'..'9' }
            val formatado = formatar(texto)
            if (formatado == texto.toString()) return

            val novoCursor = if (digitosAntesDoCursor == 0) 0 else {
                var vistos = 0
                formatado.indexOfFirst { caractere ->
                    caractere in '0'..'9' && ++vistos == digitosAntesDoCursor
                }.let { if (it < 0) formatado.length else it + 1 }
            }

            formatando = true
            try {
                texto.replace(0, texto.length, formatado)
                setSelection(novoCursor.coerceAtMost(texto.length))
            } finally {
                formatando = false
            }
        }
    })
}
