package br.com.hubdeservicos.android.ui

import br.com.hubdeservicos.android.auth.CadastroUsuario
import br.com.hubdeservicos.android.auth.PapelUsuario
import br.com.hubdeservicos.android.auth.Remuneracao
import org.junit.Assert.assertEquals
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

    private fun estadoCom(papeis: Set<PapelUsuario>) = Estado(
        perfil = CadastroUsuario(null, null, emptyList(), papeis, Remuneracao(), null)
    )
}
