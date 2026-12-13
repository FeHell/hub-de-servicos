package br.com.hubdeservicos.android.ui

import br.com.hubdeservicos.android.auth.PapelUsuario

// Os papéis são independentes: uma conta pode ser empresa, trabalhador ou ambos.
internal enum class ModoHome { EMPRESA, TRABALHADOR, AMBOS, NENHUM, INDISPONIVEL }

internal fun modoHome(papeis: Set<PapelUsuario>?): ModoHome = when {
    papeis == null -> ModoHome.INDISPONIVEL
    PapelUsuario.EMPRESA in papeis && PapelUsuario.TRABALHADOR in papeis -> ModoHome.AMBOS
    PapelUsuario.EMPRESA in papeis -> ModoHome.EMPRESA
    PapelUsuario.TRABALHADOR in papeis -> ModoHome.TRABALHADOR
    else -> ModoHome.NENHUM
}

internal fun Estado.modoHome(): ModoHome = modoHome(perfil?.papeis)
