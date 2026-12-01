package br.com.hubdeservicos.android.ui

import android.test.InstrumentationTestCase
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import br.com.hubdeservicos.android.R

class MascarasCartaoInstrumentedTest : InstrumentationTestCase() {
    private lateinit var formulario: CartaoCreditoView
    private lateinit var numero: EditText
    private lateinit var documento: EditText
    private lateinit var validade: EditText
    private lateinit var titular: EditText
    private lateinit var cvv: EditText
    private lateinit var aviso: TextView
    private lateinit var adicionar: Button
    private var dadosEnviados: List<String>? = null

    override fun setUp() {
        super.setUp()
        runTestOnUiThread {
            val contexto = instrumentation.targetContext
            formulario = CartaoCreditoView(contexto, Estado(tela = Tela.CARTAO_CREDITO, cartoesCarregados = true),
                { pan, nome, doc, exp, codigo ->
                dadosEnviados = listOf(pan, nome, doc, exp, codigo)
            }, {}, {})
            val campos = (0 until formulario.childCount).map { formulario.getChildAt(it) }
            fun entrada(rotulo: Int) = campos.filterIsInstance<EditText>()
                .single { it.hint == contexto.getString(rotulo) }
            numero = entrada(R.string.cartao_numero)
            documento = entrada(R.string.cartao_documento_titular)
            validade = entrada(R.string.cartao_validade)
            titular = entrada(R.string.cartao_titular)
            cvv = entrada(R.string.cartao_cvv)
            aviso = campos.filterIsInstance<TextView>()
                .single { it.text == contexto.getString(R.string.cartao_erro) }
            adicionar = campos.filterIsInstance<Button>()
                .single { it.text == contexto.getString(R.string.cartao_credito_adicionar) }
        }
    }

    fun testMascarasDigitarColarEditarApagarLimitarEValidarEnvio() {
        runTestOnUiThread {
            assertEquals(View.VISIBLE, formulario.visibility)
            assertEquals(InputType.TYPE_CLASS_NUMBER, numero.inputType and InputType.TYPE_MASK_CLASS)
            assertEquals(0, numero.inputType and InputType.TYPE_NUMBER_VARIATION_PASSWORD)
            assertEquals(InputType.TYPE_CLASS_NUMBER, cvv.inputType and InputType.TYPE_MASK_CLASS)
            assertEquals(0, cvv.inputType and InputType.TYPE_MASK_VARIATION)
            assertEquals("1234 5678 1234 5678", mascaraNumero("1234567812345678"))
            assertEquals("1234 5678 1234 5678", mascaraNumero("1234 5678 1234 5678"))
            assertEquals("1234 5678 1234 5678", mascaraNumero("12a34b5678c1234d5678e"))
            assertEquals("1234 5678 1234 5678", mascaraNumero("123456781234567890"))
            assertEquals(16, numero.text.count(Char::isDigit))

            numero.setText("1234567812345678")
            numero.setSelection(5, 6)
            numero.text.delete(5, 6)
            assertEquals("1234 6781 2345 678", numero.text.toString())
            numero.setSelection(5)
            numero.text.insert(5, "9")
            assertEquals("1234 9678 1234 5678", numero.text.toString())

            assertEquals("123.456.789-00", mascaraDocumento("12345678900"))
            assertEquals("12.345.678/0001-90", mascaraDocumento("12.345.678/0001-90"))
            documento.setText("12345678900")
            documento.text.append("1")
            assertEquals("12.345.678/9001", documento.text.toString())
            documento.setText("12345678000190")
            assertEquals("12.345.678/0001-90", documento.text.toString())
            documento.text.delete(documento.length() - 4, documento.length())
            assertEquals("123.456.780-00", documento.text.toString())
            documento.setText("12a345b678c0001d90e12")
            assertEquals("12.345.678/0001-90", documento.text.toString())
            assertEquals(14, documento.text.count(Char::isDigit))

            assertEquals("12/28", mascaraValidade("1228"))
            assertEquals("12/28", mascaraValidade("12/28"))
            assertEquals("12/28", mascaraValidade("1a2b28"))
            assertEquals("12/34", mascaraValidade("123456"))
            assertEquals(4, validade.text.count(Char::isDigit))
            validade.setText("1228")
            validade.text.delete(2, 3)
            assertEquals("12/28", validade.text.toString())
            validade.text.delete(validade.length() - 1, validade.length())
            assertEquals("12/2", validade.text.toString())

            numero.setText("4111111111111111")
            titular.setText("Teste Titular")
            documento.setText("12345678900")
            validade.setText("1328")
            cvv.setText("123")
            dadosEnviados = null
            adicionar.performClick()
            assertNull("Mês 13 não pode disparar a tokenização", dadosEnviados)
            assertEquals(View.VISIBLE, aviso.visibility)

            validade.setText("1228")
            adicionar.performClick()
            assertEquals(listOf("4111111111111111", "Teste Titular", "12345678900", "12/28", "123"), dadosEnviados)
        }
    }

    fun testPreservaCamposDuranteEnvioEErroELimpaApenasAposSucesso() {
        runTestOnUiThread {
            numero.setText("4111111111111111")
            titular.setText("Teste Titular")
            documento.setText("12345678900")
            validade.setText("1228")
            cvv.setText("123")

            formulario.atualizar(Estado(tela = Tela.CARTAO_CREDITO, carregando = true))
            assertEquals("4111 1111 1111 1111", numero.text.toString())
            assertEquals("Teste Titular", titular.text.toString())
            assertEquals("123.456.789-00", documento.text.toString())
            assertEquals("12/28", validade.text.toString())
            assertEquals("123", cvv.text.toString())

            formulario.atualizar(Estado(tela = Tela.CARTAO_CREDITO, erroPerfil = "Acesso negado"))
            assertEquals("4111 1111 1111 1111", numero.text.toString())
            assertEquals("Teste Titular", titular.text.toString())
            assertEquals("123.456.789-00", documento.text.toString())
            assertEquals("12/28", validade.text.toString())
            assertEquals("123", cvv.text.toString())

            formulario.atualizar(Estado(tela = Tela.CARTAO_CREDITO, mensagem = R.string.cartao_sucesso))
            assertEquals("", numero.text.toString())
            assertEquals("", titular.text.toString())
            assertEquals("", documento.text.toString())
            assertEquals("", validade.text.toString())
            assertEquals("", cvv.text.toString())
        }
    }

    private fun mascaraNumero(valor: String): String {
        numero.setText(valor)
        return numero.text.toString()
    }

    private fun mascaraDocumento(valor: String): String {
        documento.setText(valor)
        return documento.text.toString()
    }

    private fun mascaraValidade(valor: String): String {
        validade.setText(valor)
        return validade.text.toString()
    }
}
