package br.com.hubdeservicos.android.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

private val formatoDataBrasileira = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.forLanguageTag("pt-BR"))
    .withResolverStyle(ResolverStyle.STRICT)

internal fun dataDigitadaParaIso(texto: String, hoje: LocalDate = LocalDate.now()): String? = try {
    LocalDate.parse(texto, formatoDataBrasileira).takeUnless { it.isAfter(hoje) }?.toString()
} catch (_: Exception) {
    null
}

internal fun dataIsoParaBrasileira(texto: String): String? = try {
    LocalDate.parse(texto).format(formatoDataBrasileira)
} catch (_: Exception) {
    null
}
