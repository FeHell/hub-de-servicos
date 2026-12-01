package br.com.hubdeservicos.android.ui

internal object EstadoTelefone {
    private val brasileiro = Regex("[1-9][0-9]([2-5][0-9]{7}|9[0-9]{8})")

    fun valido(entrada: CharSequence) = MascaraTelefone.nacional(entrada).matches(brasileiro)

}
