package br.com.hubdeservicos.android.ui

import android.test.InstrumentationTestCase
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.CadastroUsuario
import br.com.hubdeservicos.android.auth.ConfiguracaoAnuncio
import br.com.hubdeservicos.android.auth.EnderecoCobranca
import br.com.hubdeservicos.android.auth.FormaPagamentoAnuncio
import br.com.hubdeservicos.android.auth.PagamentoAnuncioResultado
import br.com.hubdeservicos.android.auth.PapelUsuario
import br.com.hubdeservicos.android.auth.Remuneracao
import br.com.hubdeservicos.android.auth.Usuario
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class PagamentoPixInstrumentedTest : InstrumentationTestCase() {
    fun testEmpresaSemCartaoEscolhePixUsandoDocumentoSalvoNoCadastro() {
        var pagamentoEnviado: RascunhoAnuncio? = null
        lateinit var tela: EncontrarTrabalhadorView
        runTestOnUiThread {
            val contexto = instrumentation.targetContext
            tela = novaTela { pagamentoEnviado = it }

            assertEquals("Etapa 1 de 3 · Trabalho", localizar(tela, TextView::class.java) {
                it.text == contexto.getString(R.string.anuncio_etapa_titulo, 1,
                    contexto.getString(R.string.anuncio_etapa_trabalho))
            }.text.toString())
            assertEquals(1, localizar(tela, ProgressBar::class.java) {
                it.contentDescription == contexto.getString(R.string.anuncio_etapa_progresso, 1)
            }.progress)

            val continuar = localizar(tela, Button::class.java) {
                it.text == contexto.getString(R.string.anuncio_etapa_continuar)
            }
            continuar.performClick()
            assertEquals("Etapa 2 de 3 · Divulgação", localizar(tela, TextView::class.java) {
                it.text == contexto.getString(R.string.anuncio_etapa_titulo, 2,
                    contexto.getString(R.string.anuncio_etapa_divulgacao))
            }.text.toString())
            continuar.performClick()
            assertEquals("Etapa 3 de 3 · Pagamento", localizar(tela, TextView::class.java) {
                it.text == contexto.getString(R.string.anuncio_etapa_titulo, 3,
                    contexto.getString(R.string.anuncio_etapa_pagamento))
            }.text.toString())
            assertEquals("Concluir", localizar(tela, Button::class.java) {
                it.text == contexto.getString(R.string.anuncio_confirmar)
            }.text.toString())

            localizar(tela, View::class.java) { it.contentDescription == "PIX" }.performClick()

            assertTrue(localizar(tela, TextView::class.java) {
                it.text == "529.982.247-25"
            }.visibility == View.VISIBLE)

            localizar(tela, Button::class.java) {
                it.text == contexto.getString(R.string.pix_gerar)
            }.performClick()
        }

        assertEquals(FormaPagamentoAnuncio.PIX, pagamentoEnviado?.formaPagamento)
        assertTrue(pagamentoEnviado?.cartaoId == null)
        assertEquals(1, pagamentoEnviado?.jornadas?.size)
    }

    fun testRespostaPixExibeCodigoCopiaEColaEAcaoDeCopia() {
        lateinit var tela: EncontrarTrabalhadorView
        runTestOnUiThread {
            val estado = estadoPix().copy(
                anuncio = RascunhoAnuncio(push = true,
                    datasPush = listOf(LocalDateTime.now().plusDays(2)),
                    jornadas = listOf(jornadaValida()),
                    formaPagamento = FormaPagamentoAnuncio.PIX,
                    etapaAtual = 2),
                pagamentoAnuncio = PagamentoAnuncioResultado(
                    "11111111-1111-4111-8111-111111111111", "PENDENTE", 1500,
                    "BRL", "PIX", "", "PIX gerado",
                    FormaPagamentoAnuncio.PIX, "000201BR.GOV.BCB.PIX", null,
                    "2026-12-16T18:00:00Z")
            )
            tela = EncontrarTrabalhadorView(instrumentation.targetContext, estado,
                {}, {}, {}, {}, {}, {}, {})
        }
        val textoQr = localizar(tela, TextView::class.java) { it.text == "000201BR.GOV.BCB.PIX" }
        assertEquals("000201BR.GOV.BCB.PIX", textoQr.text.toString())
        localizar(tela, Button::class.java) {
            it.text == instrumentation.targetContext.getString(R.string.pix_codigo_copiar)
        }
    }

    private fun novaTela(aoPagar: (RascunhoAnuncio) -> Unit) = EncontrarTrabalhadorView(
        instrumentation.targetContext,
        estadoPix(),
        {},
        {},
        {},
        {},
        aoPagar,
        {},
        {}
    )

    private fun estadoPix() = Estado(
        tela = Tela.ENCONTRAR_TRABALHADOR,
        usuario = Usuario("empresa-teste", "empresa@example.test"),
        perfil = CadastroUsuario("Empresa Teste", "+5534999999999", emptyList(),
            setOf(PapelUsuario.EMPRESA), Remuneracao(), null,
            enderecoCobranca = EnderecoCobranca("01001000", "Rua Teste", "123", "", "Centro", "São Paulo", "SP"),
            documentoPagador = "52998224725"),
        anuncio = RascunhoAnuncio(push = true, datasPush = listOf(LocalDateTime.now().plusDays(2)),
            jornadas = listOf(jornadaValida())),
        configuracaoAnuncio = ConfiguracaoAnuncio(BigDecimal("10.00"), BigDecimal("5.00"), 10, 48),
        cartoesCarregados = true
    )

    private fun jornadaValida(): JornadaTrabalho {
        val hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"))
        return JornadaTrabalho(ModalidadeJornada.DATA_ESPECIFICA, hoje.plusDays(10), null,
            LocalTime.of(9, 0), LocalTime.of(17, 0))
    }

    private fun <T : View> localizar(raiz: View, tipo: Class<T>, semCondicao: (T) -> Boolean): T {
        val encontrados = mutableListOf<T>()
        fun percorrer(view: View) {
            if (tipo.isInstance(view)) {
                val candidata = tipo.cast(view) ?: return
                if (semCondicao(candidata)) encontrados += candidata
            }
            if (view is ViewGroup) {
                for (indice in 0 until view.childCount) percorrer(view.getChildAt(indice))
            }
        }
        percorrer(raiz)
        assertEquals("Esperava exatamente uma view do tipo ${tipo.simpleName}", 1, encontrados.size)
        return requireNotNull(encontrados.getOrNull(0))
    }
}
