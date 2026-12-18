package br.com.hubdeservicos.android.ui

import android.test.InstrumentationTestCase
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.AnuncioApi
import br.com.hubdeservicos.android.auth.ApiAutenticacao
import br.com.hubdeservicos.android.auth.ArmazenamentoSessao
import br.com.hubdeservicos.android.auth.AutenticacaoApi
import br.com.hubdeservicos.android.auth.CadastroUsuario
import br.com.hubdeservicos.android.auth.CartaoSeguro
import br.com.hubdeservicos.android.auth.ConfiguracaoAnuncio
import br.com.hubdeservicos.android.auth.CredenciamentoApi
import br.com.hubdeservicos.android.auth.EnderecoCobranca
import br.com.hubdeservicos.android.auth.FalhaApi
import br.com.hubdeservicos.android.auth.FormaPagamentoAnuncio
import br.com.hubdeservicos.android.auth.PagamentoAnuncioResultado
import br.com.hubdeservicos.android.auth.PapelUsuario
import br.com.hubdeservicos.android.auth.PedidoPagamentoPix
import br.com.hubdeservicos.android.auth.PerfilApi
import br.com.hubdeservicos.android.auth.Remuneracao
import br.com.hubdeservicos.android.auth.SessaoApp
import br.com.hubdeservicos.android.auth.Tokens
import br.com.hubdeservicos.android.auth.Usuario
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class PagamentoPixInstrumentedTest : InstrumentationTestCase() {
    fun testEmpresaSemCartaoEscolhePixUsandoDocumentoSalvoNoCadastro() {
        var pagamentoEnviado: RascunhoAnuncio? = null
        runTestOnUiThread {
            val contexto = instrumentation.targetContext
            var estado = estadoPix()
            fun novaTela() = EncontrarTrabalhadorView(contexto, estado, {},
                { estado = estado.copy(anuncio = it) }, {}, {}, { pagamentoEnviado = it }, {},
                { estado = estado.selecionarPagamento(it) })
            var tela = novaTela()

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
            assertEquals(FormaPagamentoAnuncio.PIX, estado.anuncio.formaPagamento)
            tela = novaTela()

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

    fun testEscolhaDoPixEmGeracaoExibeIndicativoVisual() {
        val contexto = instrumentation.targetContext
        val estado = estadoPix().copy(
            carregando = true,
            anuncio = RascunhoAnuncio(push = true,
                datasPush = listOf(LocalDateTime.now().plusDays(2)),
                jornadas = listOf(jornadaValida()),
                formaPagamento = FormaPagamentoAnuncio.PIX,
                etapaAtual = 2),
            pagamentoAnuncio = null
        )
        lateinit var tela: EncontrarTrabalhadorView
        runTestOnUiThread {
            tela = EncontrarTrabalhadorView(contexto, estado, {}, {}, {}, {}, {}, {}, {})
        }
        val rotulo = contexto.getString(R.string.pix_gerando)
        val texto = localizar(tela, TextView::class.java) { it.text.toString() == rotulo && it !is Button }
        assertEquals(View.VISIBLE, texto.visibility)
        val progresso = localizar(tela, ProgressBar::class.java) {
            it.contentDescription == rotulo
        }
        assertEquals(View.VISIBLE, progresso.visibility)
        assertTrue(progresso.isIndeterminate)
        assertEquals(rotulo, localizar(tela, Button::class.java) {
            it.text.toString() == rotulo
        }.text.toString())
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
        val textoQr = localizar(tela, TextView::class.java) { it.text.toString() == "000201BR.GOV.BCB.PIX" }
        assertEquals("000201BR.GOV.BCB.PIX", textoQr.text.toString())
        localizar(tela, Button::class.java) {
            it.text == instrumentation.targetContext.getString(R.string.pix_codigo_copiar)
        }
    }

    fun testAlternaEntrePixECartaoERenovaPixSemConfundirComConsulta() {
        val contexto = instrumentation.targetContext
        val dados = estadoPix()
        val semRede = ApiAutenticacao("")
        val envios = mutableListOf<String>()
        val consultas = mutableListOf<String>()
        fun pix(id: String) = PagamentoAnuncioResultado(id, "PENDENTE", 1000, "BRL",
            "PIX", "", "PIX gerado", FormaPagamentoAnuncio.PIX, "codigo-$id")
        val api = object : AutenticacaoApi by semRede, PerfilApi by semRede,
            CredenciamentoApi by semRede, AnuncioApi by semRede {
            override fun renovar(atualizacao: String) = Tokens("teste", "sessao")
            override fun consultar(acesso: String) = requireNotNull(dados.usuario)
            override fun consultarCadastro(acesso: String) = requireNotNull(dados.perfil)
            override fun consultarConfiguracaoAnuncio(acesso: String) = requireNotNull(dados.configuracaoAnuncio)
            override fun listarCartoes(acesso: String) = listOf(CartaoSeguro("cartao", "Visa", "1111"))
            override fun pagarAnuncioPix(acesso: String, pedido: PedidoPagamentoPix): PagamentoAnuncioResultado {
                envios.add(pedido.idempotencia)
                if (envios.size == 1) throw FalhaApi(401) // Renovação da sessão repete a mesma intenção.
                return pix(pedido.idempotencia)
            }
            override fun consultarPagamentoPix(acesso: String, id: String): PagamentoAnuncioResultado {
                consultas.add(id)
                return pix(id)
            }
        }
        val armazenamento = object : ArmazenamentoSessao {
            override fun ler() = "sessao"
            override fun gravar(atualizacao: String) {}
            override fun apagar() {}
        }
        val model = AutenticacaoModel(SessaoApp(api, armazenamento), api, api, semRede, api)
        val estados = LinkedBlockingQueue<Estado>()
        fun aguardar() = requireNotNull(estados.poll(10, TimeUnit.SECONDS)) { "Sem retorno do modelo" }
        runTestOnUiThread {
            model.observar {
                if (!it.carregando && (it.tela != Tela.ENCONTRAR_TRABALHADOR || it.configuracaoAnuncio != null))
                    estados.add(it)
            }
        }
        assertEquals(Tela.HOME, aguardar().tela)
        runTestOnUiThread { model.abrirEncontrarTrabalhador() }
        var estado = aguardar().copy(anuncio = dados.anuncio.copy(etapaAtual = 2))
        fun clicar(rotulo: Int) {
            runTestOnUiThread {
                val tela = EncontrarTrabalhadorView(contexto, estado, {}, model::guardarRascunhoAnuncio,
                    {}, {}, model::pagarAnuncio, model::consultarPagamentoAnuncio, model::alterarFormaPagamentoAnuncio)
                val acao = if (rotulo == R.string.pagamento_consultar) {
                    localizar(tela, TextView::class.java) { it.text.toString() == "codigo-${envios.last()}" }
                    localizar(tela, Button::class.java) { it.text == contexto.getString(rotulo) }
                } else localizar(tela, View::class.java) { it.contentDescription == contexto.getString(rotulo) }
                assertTrue(acao.isEnabled)
                assertTrue(acao.performClick())
            }
            estado = aguardar()
        }
        repeat(4) { indice ->
            clicar(R.string.pagamento_forma_pix)
            assertEquals(indice + 1, envios.distinct().size)
            assertEquals(envios.last(), estado.pagamentoAnuncio?.id)
            clicar(R.string.pagamento_consultar)
            assertEquals(envios.last(), consultas.last())
            assertEquals(indice + 2, envios.size)
            if (indice % 2 == 0) {
                clicar(R.string.pagamento_forma_cartao)
                assertEquals(FormaPagamentoAnuncio.CARTAO_CREDITO, estado.anuncio.formaPagamento)
                assertNull(estado.pagamentoAnuncio)
                assertNull(estado.anuncio.idempotenciaPagamento)
            }
        }
        assertEquals(envios[0], envios[1])
        assertEquals(envios.distinct(), consultas)
    }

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
