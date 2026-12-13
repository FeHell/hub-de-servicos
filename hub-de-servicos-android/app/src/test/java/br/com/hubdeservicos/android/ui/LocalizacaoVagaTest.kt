package br.com.hubdeservicos.android.ui

import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.CadastroUsuario
import br.com.hubdeservicos.android.auth.PapelUsuario
import br.com.hubdeservicos.android.auth.Remuneracao
import br.com.hubdeservicos.android.auth.Usuario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalizacaoVagaTest {
    @Test fun telaDeLocalizacaoExigePerfilEmpresa() {
        assertEquals(PapelUsuario.EMPRESA, Tela.LOCALIZACAO_VAGA.papelNecessario)
        assertTrue(estadoCom(setOf(PapelUsuario.EMPRESA)).podeAcessar(Tela.LOCALIZACAO_VAGA))
        assertFalse(estadoCom(setOf(PapelUsuario.TRABALHADOR)).podeAcessar(Tela.LOCALIZACAO_VAGA))
        assertFalse(estadoCom(emptySet()).podeAcessar(Tela.LOCALIZACAO_VAGA))
    }

    @Test fun resumeEnderecoLongoParaExibirNaHome() {
        assertEquals("Rua das Flores, 10", resumirEndereco("  Rua   das Flores,   10  "))
        val longo = "Avenida ".repeat(40)
        val resumo = resumirEndereco(longo)
        assertTrue(resumo.length <= 160)
        assertTrue(resumo.endsWith("…"))
    }

    @Test fun estadoGuardaOLocalEscolhidoApenasNaMemoria() {
        val local = LocalizacaoVaga(-23.550520, -46.633308, "Praça da Sé, São Paulo")
        assertEquals(local, Estado(localizacaoVaga = local).localizacaoVaga)
        assertEquals(null, Estado().localizacaoVaga)
    }

    @Test fun extraiONumeroDigitadoSemConfundirComCep() {
        assertEquals("2000", numeroDoEndereco("Rua Augusta, 2000 - São Paulo"))
        assertEquals("1578", numeroDoEndereco("Avenida Paulista 1578"))
        assertEquals(null, numeroDoEndereco("Rua Augusta, São Paulo"))
        assertEquals(null, numeroDoEndereco("Rua Augusta, 01307-012"))
    }

    @Test fun preservaONumeroDigitadoNoRotuloSelecionado() {
        assertEquals(
            "Rua Augusta, 2000, Consolação, São Paulo, 01307-012, Brasil",
            preservarNumero("Rua Augusta, Consolação, São Paulo, 01307-012, Brasil", "2000")
        )
        // Quando o rótulo já traz o número, não duplica.
        assertEquals(
            "Avenida Paulista, 1578, Bela Vista, São Paulo, Brasil",
            preservarNumero("Avenida Paulista, 1578, Bela Vista, São Paulo, Brasil", "1578")
        )
        assertEquals("Rua Augusta, São Paulo", preservarNumero("Rua Augusta, São Paulo", null))
    }

    private fun estadoCom(papeis: Set<PapelUsuario>) = Estado(
        tela = Tela.HOME, usuario = Usuario("usuario-test", "teste@example.test"),
        perfil = CadastroUsuario(null, null, emptyList(), papeis, Remuneracao(), null)
    )
}
