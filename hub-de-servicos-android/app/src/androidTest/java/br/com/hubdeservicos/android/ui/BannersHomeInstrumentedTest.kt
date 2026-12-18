package br.com.hubdeservicos.android.ui

import android.graphics.Bitmap
import android.os.SystemClock
import android.test.InstrumentationTestCase
import br.com.hubdeservicos.android.auth.BannerHome
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executor

class BannersHomeInstrumentedTest : InstrumentationTestCase() {
    fun testRetornoConservaImagemAteRevalidarELimpaAoTrocarConta() {
        val tarefas = mutableListOf<Runnable>()
        val png = ByteArrayOutputStream().apply {
            Bitmap.createBitmap(352, 188, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, this)
        }.toByteArray()
        val banner = BannerHome("a", "imagem", SystemClock.elapsedRealtime() + 60_000, "", emptyList(), emptyList())
        var resposta = listOf(banner)
        val fluxo = BannersHome(Executor { tarefas.add(it) }, Executor { it.run() }, { png }) { resposta }
        var itens = emptyList<BannerPronto>()
        runTestOnUiThread {
            fluxo.observador = { itens = it }
            fluxo.entrar("conta")
        }
        tarefas.removeAt(0).run()
        instrumentation.waitForIdleSync()
        val imagem = itens.single().imagem
        runTestOnUiThread {
            fluxo.suspender()
            repeat(3) { fluxo.entrar("conta") }
            assertSame(imagem, itens.single().imagem)
            assertEquals(1, tarefas.size)
        }
        tarefas.removeAt(0).run()
        instrumentation.waitForIdleSync()
        assertSame(imagem, itens.single().imagem)
        resposta = emptyList()
        runTestOnUiThread { fluxo.suspender(); fluxo.entrar("conta") }
        tarefas.removeAt(0).run()
        instrumentation.waitForIdleSync()
        assertTrue(itens.isEmpty())
        resposta = listOf(banner)
        runTestOnUiThread { fluxo.suspender(); fluxo.entrar("conta") }
        tarefas.removeAt(0).run()
        instrumentation.waitForIdleSync()
        assertEquals(1, itens.size)
        runTestOnUiThread { fluxo.suspender(); fluxo.entrar("outra"); assertTrue(itens.isEmpty()) }
    }

    fun testPreCargaNaoRegistraVisualizacaoENaoDuplicaNaRotacao() {
        val executor = Executor { it.run() }
        val png = ByteArrayOutputStream().apply {
            Bitmap.createBitmap(352, 188, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, this)
        }.toByteArray()
        val vistos = mutableListOf<String>()
        val lista = listOf("primeiro", "segundo", "anterior").map { id ->
            BannerHome(id, id, SystemClock.elapsedRealtime() + 60_000, "", emptyList(), emptyList(), id == "anterior")
        }
        val fluxo = BannersHome(executor, executor, { png }, { vistos.add(it) }) { lista }
        var prontos = emptyList<BannerPronto>()
        runTestOnUiThread {
            fluxo.observador = { prontos = it }
            fluxo.entrar("a")
        }
        instrumentation.waitForIdleSync()
        assertTrue(vistos.isEmpty())
        runTestOnUiThread {
            repeat(3) { fluxo.visualizar(prontos.first()) }
            fluxo.visualizar(prontos.last())
            assertEquals(listOf("primeiro"), vistos)
            fluxo.visualizar(prontos[1])
            assertEquals(listOf("primeiro", "segundo"), vistos)
        }
    }

    fun testReentradaSemDuplicacaoMesmoComImagemInvalida() {
        val executor = Executor { it.run() }
        var consultas = 0
        var downloads = 0
        val png = ByteArrayOutputStream().apply {
            Bitmap.createBitmap(352, 188, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, this)
        }.toByteArray()
        val lista = listOf("erro", "ok").map { BannerHome(it, it,
            SystemClock.elapsedRealtime() + 60_000, "", emptyList(), emptyList()) }
        val fluxo = BannersHome(executor, executor, { url ->
            downloads++
            if (url == "erro") byteArrayOf(0) else png
        }) { consultas++; lista }
        var prontos = emptyList<String>()
        runTestOnUiThread {
            fluxo.observador = { prontos = it.map { banner -> banner.dados.id } }
            repeat(5) { fluxo.entrar("a") }
        }
        instrumentation.waitForIdleSync()
        assertEquals(1, consultas)
        assertEquals(listOf("ok"), prontos)
        runTestOnUiThread {
            fluxo.sair()
            assertTrue(prontos.isEmpty())
            fluxo.entrar("a")
        }
        instrumentation.waitForIdleSync()
        assertEquals(2, consultas)
        assertEquals(3, downloads)
    }

    fun testSaidaAntesDaRespostaEFalhaMantemPadrao() {
        val tarefas = mutableListOf<Runnable>()
        var carregados = 0
        val fluxo = BannersHome(Executor { tarefas.add(it) }) { error("indisponível") }
        runTestOnUiThread {
            fluxo.observador = { carregados += it.size }
            fluxo.entrar("a")
            fluxo.sair()
            fluxo.entrar("b")
            tarefas.forEach { it.run() }
        }
        instrumentation.waitForIdleSync()
        assertEquals(0, carregados)
    }
}
