package br.com.hubdeservicos.android.rede

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NominatimTest {
    @Test fun interpretaResultadosDaBusca() {
        val json = """
            [
              {"lat":"-23.550520","lon":"-46.633308","display_name":"Praça da Sé, Sé, São Paulo - SP, Brasil"},
              {"lat":"-22.906847","lon":"-43.172896","display_name":"Rio de Janeiro - RJ, Brasil"}
            ]
        """.trimIndent()
        val enderecos = Nominatim.interpretarBusca(json)
        assertEquals(2, enderecos.size)
        assertEquals(-23.550520, enderecos[0].latitude, 0.000001)
        assertEquals(-46.633308, enderecos[0].longitude, 0.000001)
        assertTrue(enderecos[0].rotulo.startsWith("Praça da Sé"))
        assertEquals("Rio de Janeiro - RJ, Brasil", enderecos[1].rotulo)
    }

    @Test fun ignoraItensSemCoordenadasOuComRespostaDeErro() {
        assertTrue(Nominatim.interpretarBusca("""{"error":"Unable to geocode"}""").isEmpty())
        assertTrue(Nominatim.interpretarBusca("""[{"display_name":"Sem coordenadas"}]""").isEmpty())
        assertTrue(Nominatim.interpretarBusca("resposta inválida").isEmpty())
    }

    @Test fun interpretaEnderecoReverso() {
        assertEquals("Praça da Sé, São Paulo - SP, Brasil",
            Nominatim.interpretarReverso("""{"display_name":"Praça da Sé, São Paulo - SP, Brasil"}"""))
        assertNull(Nominatim.interpretarReverso("""{"error":"Unable to geocode"}"""))
        assertNull(Nominatim.interpretarReverso("resposta inválida"))
    }

    @Test fun removeRegioesDoRotuloExibido() {
        assertEquals(
            "Rua Augusta, Consolação, São Paulo, 01307-012, Brasil",
            Nominatim.limparRotulo(
                "Rua Augusta, Consolação, São Paulo, Região Sudeste, 01307-012, Brasil"
            )
        )
        assertEquals(
            "Rua X, Bairro, Cidade - SP, Brasil",
            Nominatim.limparRotulo(
                "Rua X, Bairro, Região Imediata de Cidade, Cidade - SP, " +
                    "Região Metropolitana de Cidade, Brasil"
            )
        )
        assertEquals(
            "Rua Y, Bairro, Cidade - MG, Brasil",
            Nominatim.limparRotulo(
                "Rua Y, Mesorregião do Triângulo Mineiro, Bairro, Cidade - MG, Brasil"
            )
        )
    }

    @Test fun interpretacaoRemoveRegioesDaBuscaEDoReverso() {
        val json = """
            [{"lat":"-23.5","lon":"-46.6","display_name":"Rua Augusta, Consolação, São Paulo, Região Sudeste, 01307-012, Brasil"}]
        """.trimIndent()
        assertEquals(
            "Rua Augusta, Consolação, São Paulo, 01307-012, Brasil",
            Nominatim.interpretarBusca(json).single().rotulo
        )
        assertEquals(
            "Rua Augusta, Consolação, São Paulo, 01307-012, Brasil",
            Nominatim.interpretarReverso(
                """{"display_name":"Rua Augusta, Consolação, São Paulo, Região Sudeste, 01307-012, Brasil"}"""
            )
        )
    }

    @Test fun urlDeBuscaCodificaOTermoEMantemOFiltroDoBrasil() {
        val url = Nominatim.urlBusca("Rua São João, 10")
        assertTrue(url.startsWith("https://nominatim.openstreetmap.org/search?"))
        assertTrue(url.contains("countrycodes=br"))
        assertTrue(url.contains("q=Rua+S%C3%A3o+Jo%C3%A3o%2C+10"))
    }
}
