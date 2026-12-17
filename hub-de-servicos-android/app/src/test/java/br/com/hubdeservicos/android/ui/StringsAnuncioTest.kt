package br.com.hubdeservicos.android.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StringsAnuncioTest {
    private fun strings(): Map<String, String> {
        val arquivo = listOf(
            File("src/main/res/values/strings.xml"),
            File("app/src/main/res/values/strings.xml")
        ).firstOrNull(File::isFile) ?: error("strings.xml não encontrado para o teste")
        val texto = arquivo.readText()
        return Regex("""<string name="([^"]+)">([^<]*)</string>""")
            .findAll(texto)
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    @Test fun botaoPrincipalExibeConcluirEManterRótulosDasEtapasEJornadas() {
        val mapa = strings()
        assertEquals("Concluir", mapa["anuncio_confirmar"])
        assertEquals("Trabalho", mapa["anuncio_etapa_trabalho"])
        assertEquals("Divulgação", mapa["anuncio_etapa_divulgacao"])
        assertEquals("Pagamento", mapa["anuncio_etapa_pagamento"])
        assertEquals("Jornada de trabalho", mapa["jornada_titulo"])
        assertEquals("Data específica", mapa["jornada_data_especifica"])
        assertEquals("Intervalo de datas", mapa["jornada_intervalo_datas"])
        assertTrue(mapa.keys.containsAll(listOf("jornada_limite_atingido", "jornada_horario_ajuda")))
    }

    @Test fun homeECadastroMantemRotulosDasAcoesReorganizadas() {
        val mapa = strings()
        assertEquals("Meu cadastro", mapa["perfil_titulo"])
        assertEquals("Encontrar trabalhador", mapa["encontrar_trabalhador_titulo"])
        assertTrue(mapa["encontrar_trabalhador_home_descricao"]!!.contains("Publique uma vaga"))
        assertEquals("Cartão de crédito", mapa["cartao_credito_titulo"])
        assertEquals("Anexar localização da vaga", mapa["localizacao_vaga_botao"])
        assertEquals("Como você quer participar?", mapa["papeis_titulo"])
        assertEquals("Voltar ao cadastro", mapa["voltar_cadastro"])
    }
}
