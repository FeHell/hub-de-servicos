package br.com.hubdeservicos.android.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import br.com.hubdeservicos.android.R
import java.math.BigDecimal
import kotlin.math.min
import kotlin.random.Random

// Código PIX e QR Code de demonstração: seguem o formato visual do EMV/PIX,
// mas nenhum pagamento é processado por eles.
internal object PixFake {
    const val CHAVE = "pagamentos@conectacheff.com.br"
    private const val MAX_DIGITOS_CENTAVOS = 12

    fun codigo(total: BigDecimal): String {
        require(total.setScale(2).unscaledValue().abs().toString().length <= MAX_DIGITOS_CENTAVOS)
        val valor = total.setScale(2).toPlainString()
        val semCrc = buildString {
            append(campo("00", "01"))
            append(campo("26", campo("00", "BR.GOV.BCB.PIX") + campo("01", CHAVE)))
            append(campo("52", "0000"))
            append(campo("53", "986"))
            append(campo("54", valor))
            append(campo("58", "BR"))
            append(campo("59", "CONECTA CHEFF"))
            append(campo("60", "SAO PAULO"))
            append(campo("62", campo("05", "***")))
            append("6304")
        }
        return semCrc + crc16(semCrc)
    }

    private fun campo(id: String, valor: String) = id + valor.length.toString().padStart(2, '0') + valor

    internal fun crc16(texto: String): String {
        var crc = 0xFFFF
        for (byte in texto.toByteArray(Charsets.UTF_8)) {
            crc = crc xor ((byte.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1
                crc = crc and 0xFFFF
            }
        }
        return crc.toString(16).uppercase().padStart(4, '0')
    }
}

internal class QrCodeFakeView(context: Context) : View(context) {
    private val ladoModulos = 29
    private val margem = 2
    private val pincel = Paint().apply { isAntiAlias = false }
    private var matriz: Array<BooleanArray>? = null

    var semente: String = ""
        set(valor) {
            if (valor == field) return
            field = valor
            matriz = gerar(valor)
            invalidate()
        }

    init {
        contentDescription = context.getString(R.string.pix_qrcode_acessivel)
    }

    override fun onDraw(canvas: Canvas) {
        pincel.color = Color.WHITE
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), pincel)
        val matriz = matriz ?: return
        val tamanho = min(width, height) / ladoModulos.toFloat()
        pincel.color = Color.BLACK
        for (linha in matriz.indices) {
            val topo = linha * tamanho
            for (coluna in matriz[linha].indices) {
                if (!matriz[linha][coluna]) continue
                val esquerda = coluna * tamanho
                canvas.drawRect(esquerda, topo, esquerda + tamanho, topo + tamanho, pincel)
            }
        }
    }

    private fun gerar(semente: String): Array<BooleanArray> {
        val grade = Array(ladoModulos) { BooleanArray(ladoModulos) }
        val aleatorio = Random((semente.hashCode().toLong() * 31L) + 17L)
        for (linha in margem until ladoModulos - margem) {
            for (coluna in margem until ladoModulos - margem) {
                grade[linha][coluna] = aleatorio.nextBoolean()
            }
        }
        localizador(grade, margem, margem)
        localizador(grade, margem, ladoModulos - margem - 7)
        localizador(grade, ladoModulos - margem - 7, margem)
        return grade
    }

    private fun localizador(grade: Array<BooleanArray>, linhaInicial: Int, colunaInicial: Int) {
        for (i in -1..7) {
            for (j in -1..7) {
                val linha = linhaInicial + i
                val coluna = colunaInicial + j
                if (linha !in grade.indices || coluna !in grade.indices) continue
                val dentroDoLocalizador = i in 0..6 && j in 0..6
                grade[linha][coluna] = if (dentroDoLocalizador) {
                    val borda = i == 0 || i == 6 || j == 0 || j == 6
                    val centro = i in 2..4 && j in 2..4
                    borda || centro
                } else false
            }
        }
    }
}
