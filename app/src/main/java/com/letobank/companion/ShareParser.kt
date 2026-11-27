package com.letobank.companion

import java.util.Locale

/** What we could recover from text shared into the app. */
data class SharedDraft(
    val amount: String = "",
    val payee: String = "",
    val memo: String = "",
    val expense: Boolean = true,
)

/**
 * Best-effort extraction from a shared bank SMS or notification.
 *
 * This is deliberately heuristic: the full text always goes to the memo and
 * the user reviews the form before saving. Nothing is submitted automatically.
 */
object ShareParser {

    private val INCOME_WORDS = Regex(
        """(?i)\b(abono|dep[oó]sito|recibiste|ingreso|n[oó]mina|reembolso|salario)\b""",
    )

    private val CURRENCY = Regex(
        """(?i)(?:MX\$|MXN|USD|\$)\s*(\d[\d.,]*)""",
    )

    private val KEYWORD = Regex(
        """(?i)(?:por|importe|cargo|monto|total|compra\s+de|pago\s+de)\s+(?:de\s+)?""" +
            """(?:MX\$|MXN|USD|\$)?\s*(\d[\d.,]*)""",
    )

    private val BARE = Regex(
        """(?<![\d.])(\d{1,3}(?:[.,]\d{3})*(?:[.,]\d{2}))(?![\d])""",
    )

    /** Clauses that end a merchant name. */
    private val PAYEE_STOPS = listOf(
        " con ", " usando ", " el ", " tu ", " por ", " desde ", ",", ".", ";",
    )

    fun parse(raw: String): SharedDraft {
        val text = raw.replace(Regex("""\s+"""), " ").trim()
        if (text.isEmpty()) return SharedDraft()

        val match = CURRENCY.find(text) ?: KEYWORD.find(text) ?: BARE.find(text)
        val amount = match?.groupValues?.get(1)?.let(::normaliseAmount).orEmpty()

        // Remove the amount so it cannot leak into the guessed payee.
        val searchable = if (match != null) text.removeRange(match.range) else text

        return SharedDraft(
            amount = amount,
            payee = guessPayee(searchable),
            memo = text.take(500),
            expense = !INCOME_WORDS.containsMatchIn(text),
        )
    }

    /** "1,250.40" and "1.234,56" both become "1250.40". */
    internal fun normaliseAmount(raw: String): String {
        var value = raw.trim().trimEnd('.', ',')
        if (value.isEmpty()) return ""
        val hasDot = '.' in value
        val hasComma = ',' in value
        value = when {
            hasDot && hasComma -> {
                if (value.lastIndexOf(',') > value.lastIndexOf('.')) {
                    value.replace(".", "").replace(',', '.')
                } else {
                    value.replace(",", "")
                }
            }
            hasComma -> {
                val parts = value.split(',')
                if (parts.size == 2 && parts[1].length == 2) {
                    parts[0].replace(".", "") + "." + parts[1]
                } else {
                    value.replace(",", "")
                }
            }
            hasDot -> {
                val parts = value.split('.')
                if (parts.size == 2 && parts[1].length <= 2) value else value.replace(".", "")
            }
            else -> value
        }
        return value.toDoubleOrNull()
            ?.let { String.format(Locale.US, "%.2f", it) }
            .orEmpty()
    }

    private fun guessPayee(text: String): String {
        for (marker in listOf(" en ", " at ")) {
            val index = text.lastIndexOf(marker, ignoreCase = true)
            if (index >= 0) {
                return cleanPayee(text.substring(index + marker.length))
            }
        }
        val index = text.lastIndexOf(" de ", ignoreCase = true)
        if (index >= 0) {
            return cleanPayee(text.substring(index + 4))
        }
        return ""
    }

    private fun cleanPayee(raw: String): String {
        var value = raw.trim()
        val cut = PAYEE_STOPS
            .map { value.indexOf(it, ignoreCase = true) }
            .filter { it > 0 }
            .minOrNull()
        if (cut != null) value = value.substring(0, cut)
        return value.trim(' ', '.', ',', ';', ':', '-', '"', '\'').take(60)
    }
}
