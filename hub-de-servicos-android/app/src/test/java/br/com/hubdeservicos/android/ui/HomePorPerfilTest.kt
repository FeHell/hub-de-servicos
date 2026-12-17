package br.com.hubdeservicos.android.ui

import br.com.hubdeservicos.android.auth.CadastroUsuario
import br.com.hubdeservicos.android.auth.PapelUsuario
import br.com.hubdeservicos.android.auth.Remuneracao
import br.com.hubdeservicos.android.auth.Usuario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePorPerfilTest {
    @Test fun resolveOModoHomeAPartirDosPapeisEfetivos() {
        val casos = listOf(
            setOf(PapelUsuario.EMPRESA) to ModoHome.EMPRESA,
            setOf(PapelUsuario.TRABALHADOR) to ModoHome.TRABALHADOR,
            setOf(PapelUsuario.EMPRESA, PapelUsuario.TRABALHADOR) to ModoHome.AMBOS,
            emptySet<PapelUsuario>() to ModoHome.NENHUM,
            null to ModoHome.INDISPONIVEL
        )
        for ((papeis, esperado) in casos) {
            assertEquals(esperado, modoHome(papeis))
        }
    }

    @Test fun estadoUsaOsPapeisDoPerfilCarregado() {
        assertEquals(ModoHome.INDISPONIVEL, Estado().modoHome())
        assertEquals(ModoHome.EMPRESA, estadoCom(setOf(PapelUsuario.EMPRESA)).modoHome())
        assertEquals(ModoHome.TRABALHADOR, estadoCom(setOf(PapelUsuario.TRABALHADOR)).modoHome())
        assertEquals(
            ModoHome.AMBOS,
            estadoCom(setOf(PapelUsuario.EMPRESA, PapelUsuario.TRABALHADOR)).modoHome()
        )
        assertEquals(ModoHome.NENHUM, estadoCom(emptySet()).modoHome())
    }

    @Test fun restringeEncontrarTrabalhadorAoPerfilEmpresa() {
        assertTrue(estadoCom(setOf(PapelUsuario.EMPRESA)).podeAcessar(Tela.ENCONTRAR_TRABALHADOR))
        assertTrue(estadoCom(setOf(PapelUsuario.EMPRESA, PapelUsuario.TRABALHADOR))
            .podeAcessar(Tela.ENCONTRAR_TRABALHADOR))
        assertFalse(estadoCom(setOf(PapelUsuario.TRABALHADOR)).podeAcessar(Tela.ENCONTRAR_TRABALHADOR))
        assertFalse(estadoCom(emptySet()).podeAcessar(Tela.ENCONTRAR_TRABALHADOR))
        assertFalse(Estado().podeAcessar(Tela.ENCONTRAR_TRABALHADOR))
    }

    @Test fun mantemAcessoAsAcoesDaEmpresaNoCadastro() {
        val empresa = estadoCom(setOf(PapelUsuario.EMPRESA))
        assertTrue(empresa.podeAcessar(Tela.CARTAO_CREDITO))
        assertTrue(empresa.podeAcessar(Tela.LOCALIZACAO_VAGA))
        val trabalhador = estadoCom(setOf(PapelUsuario.TRABALHADOR))
        assertFalse(trabalhador.podeAcessar(Tela.CARTAO_CREDITO))
        assertFalse(trabalhador.podeAcessar(Tela.LOCALIZACAO_VAGA))
    }

    private fun estadoCom(papeis: Set<PapelUsuario>) = Estado(
        usuario = Usuario("usuario-test", "teste@example.test"),
        perfil = CadastroUsuario(null, null, emptyList(), papeis, Remuneracao(), null)
    )
}
