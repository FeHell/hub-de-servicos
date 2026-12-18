package br.com.hubdeservicos.android.auth

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BannerHomeTest {
    private val item = """{"id":"a","inicio":"2026-12-17T12:00:00Z","fim":"2026-12-17T13:00:00Z",
        "url":"https://hcti.io/v1/image/teste.png","empresa":null,"vagas":["Garçom","Cozinheira"],
        "jornadas":[{"datas":"20/12/2026","horario":"18:00 às 01:00 (+1 dia)"}]}"""
    private fun ler(agora: String, itens: String = item) =
        BannerHome.ler(JSONObject("""{"agora":"2026-12-17T${agora}Z","banners":[$itens]}"""), 700L)

    @Test fun usaTempoDecorridoEServidorComFimExclusivo() {
        assertTrue(ler("11:59:59").isEmpty())
        assertEquals(3600700L, ler("12:00:00").single().expiraEmMs)
        assertEquals(1700L, ler("12:59:59").single().expiraEmMs)
        assertTrue(ler("13:00:00").isEmpty())
        assertTrue(ler("12:30:00", "").isEmpty())
    }

    @Test fun dezHorasDeExibicaoNaoDependemDeLeituraDaNotificacao() {
        val dezHoras = item.replace("12:00:00", "11:09:00").replace("13:00:00", "21:09:00")
            .replace("\"empresa\":null", "\"empresa\":null,\"visualizado\":true")
        val banner = ler("11:09:00", dezHoras).single()
        assertTrue(banner.visualizado)
        assertEquals(36_000_700L, banner.expiraEmMs)
        assertEquals(1, ler("21:08:59", dezHoras).size)
        assertTrue(ler("21:09:00", dezHoras).isEmpty())
        val aviso = NotificacaoPush.de(JSONObject("""{"id":"n","idDisparo":null,"titulo":"Vagas em destaque",
            "conteudo":"Garçom","criadaEm":"2026-12-17T11:09:00Z","lidaEm":null}"""))
        assertNull(aviso.idDisparo)
        assertNull(aviso.lidaEm)
    }

    @Test fun descartaDuplicadosEUrlsEstranhasPreservandoDetalhesLocais() {
        val itens = listOf(item, item, item.replace("\"a\"", "\"b\""),
            item.replace("\"a\"", "\"c\"").replace("hcti.io", "hcti.io.example"), "{}")
        val banners = ler("12:01:00", itens.joinToString())
        assertEquals(listOf("a", "b"), banners.map { it.id })
        assertEquals(listOf("Garçom", "Cozinheira"), banners.first().vagas)
        assertEquals("", banners.first().empresa)
        assertEquals("20/12/2026 · 18:00 às 01:00 (+1 dia)", banners.first().jornadas.single())
    }
}
