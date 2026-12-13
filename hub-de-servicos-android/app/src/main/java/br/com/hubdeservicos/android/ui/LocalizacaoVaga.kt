package br.com.hubdeservicos.android.ui

// Local escolhido no mapa para a vaga. O modelo do perfil fica em auth porque é
// enviado e recebido pela API; aqui mantemos apenas o alias e helpers de exibição.
typealias LocalizacaoVaga = br.com.hubdeservicos.android.auth.LocalizacaoVaga

// Os endereços do Nominatim podem vir bem longos (rua, bairro, cidade, estado, país).
// Mantemos um resumo legível para exibir na Home e no rascunho.
internal fun resumirEndereco(endereco: String, maximo: Int = 160): String {
    val limpo = endereco.trim().replace(Regex("\\s+"), " ")
    if (limpo.length <= maximo) return limpo
    return limpo.take(maximo - 1).trimEnd() + "…"
}

// Extrai o número que o usuário digitou no endereço (ex.: "Rua Augusta, 2000"),
// ignorando CEP e outros números grudados em hífen.
private val NUMERO_ENDERECO = Regex("""(?<![\d-])(\d{1,6}[A-Za-z]?)(?![\d-])""")

internal fun numeroDoEndereco(texto: String): String? =
    NUMERO_ENDERECO.find(texto)?.groupValues?.get(1)

// O geocodificador às vezes devolve só a rua, sem o número digitado. Preservamos o
// número logo depois do nome da rua para que o ponto selecionado não perca a informação.
internal fun preservarNumero(rotulo: String, numero: String?): String {
    if (numero.isNullOrBlank()) return rotulo
    val jaContem = Regex("""(?<![\d-])${Regex.escape(numero)}(?![\d-])""")
        .containsMatchIn(rotulo)
    if (jaContem) return rotulo
    val partes = rotulo.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    if (partes.isEmpty()) return rotulo
    return (listOf(partes.first(), numero) + partes.drop(1)).joinToString(", ")
}
