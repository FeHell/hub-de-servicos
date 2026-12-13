package br.com.hubdeservicos.android.ui

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixFakeTest {
    @Test fun codigoSegueTamanhoEFormatoEmvComCrc() {
        val codigo = PixFake.codigo(BigDecimal("15.00"))
        assertTrue(codigo.startsWith("000201"))
        assertTrue(codigo.contains("BR.GOV.BCB.PIX"))
        assertTrue(codigo.contains("540515.00"))
        assertTrue(codigo.contains("5303986"))
        assertEquals("6304", codigo.substring(codigo.length - 8, codigo.length - 4))
        assertEquals(PixFake.crc16(codigo.dropLast(4)), codigo.takeLast(4))
    }

    @Test fun codigoEDeterministicoParaOMesmoValor() {
        assertEquals(PixFake.codigo(BigDecimal("20.00")), PixFake.codigo(BigDecimal("20.00")))
    }

    @Test fun valorAlteraOCodigoGerado() {
        assertTrue(PixFake.codigo(BigDecimal("10.00")) != PixFake.codigo(BigDecimal("5.00")))
        assertTrue(PixFake.codigo(BigDecimal("10.00")).contains("540510.00"))
        assertTrue(PixFake.codigo(BigDecimal("5.00")).contains("54045.00"))
    }

    @Test fun crcConfereComVetorConhecidoDoSistemaPix() {
        // CRC-16/CCITT-FALSE (init 0xFFFF, polinômio 0x1021), usado no BR Code.
        assertEquals("29B1", PixFake.crc16("123456789"))
    }
}
