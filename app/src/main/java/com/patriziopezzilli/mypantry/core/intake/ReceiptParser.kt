package com.patriziopezzilli.mypantry.core.intake

import java.text.Normalizer
import java.util.UUID
import kotlin.math.abs

data class RecognizedLine(
    val text: String,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val midY: Float get() = top + height / 2f
}

data class ReceiptLine(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val quantity: String? = null,
    val count: Int = 1,
    val price: Double? = null
)

object ReceiptParser {
    private val totalWords = listOf("TOTALE", "SUBTOTALE", "TOTAL", "SUBTOTAL", "IMPORTO PAGATO", "DA PAGARE")
    private val noiseWords = listOf(
        "IVA", "CONTANTI", "RESTO", "CARTA", "BANCOMAT", "PAGAMENTO", "ELETTRONICO", "SCONTO", "SCONTI", "RESO",
        "ARROTONDAMENTO", "DOCUMENTO", "COMMERCIALE", "P.IVA", "PARTITA", "CASSA", "SCONTRINO", "NUMERO", "TEL", "VIA ",
        "PUNTI", "SALDO", "IMPORTO", "BUONO", "COUPON", "RISPARMIO", "OFFERTA", "CASSIERE", "OPERATORE", "TRANSAZIONE",
        "VISA", "MASTERCARD", "AMEX", "CHANGE", "CASH", "VAT", "TAX", "DISCOUNT", "SAVING", "GRAZIE", "ARRIVEDERCI", "S.P.A", "SPA ", "S.R.L", "SRL"
    )

    private const val CURRENCY_PATTERN =
        """(?:€|EUR|\$|USD|US\$|£|GBP|CHF|FR\.?|SFR|SEK|NOK|DKK|KR\.?|ZŁ|ZL|PLN|KČ|KC|CZK|FT|HUF|LEI|RON|CAD|CA\$|AUD|A\$|¥|JPY|R\$|BRL)"""

    private val dateNoiseRegex = Regex("""\d{2}[./-]\d{2}[./-]\d{2,4}""")
    private val timeNoiseRegex = Regex("""\d{1,2}:\d{2}""")
    private val quantityLineRegex = Regex("""^(\d{1,2})\s*(?:PZ|N\.?)?\s*[X*]\s*(\d{1,4}[,.]\d{2})""")
    private val weightLineRegex = Regex("""^(\d{1,3}[,.]\d{1,3})\s*KG\s*[X*]""")
    private val splitPriceRegex = Regex("""^(.*?)\s+$CURRENCY_PATTERN?\s?(-?\d{1,4}[,.]\d{2})\s*$CURRENCY_PATTERN?\s*[A-Z*]{0,2}\s*$""")
    private val leadingCodeRegex = Regex("""^\d{3,}\s+""")
    private val vatRegex = Regex("""\b\d{1,2}([,.]\d)?\s?%""")
    private val symbolsRegex = Regex("""[*#]+""")
    private val sizeRegex = Regex("""\b(\d+(?:[,.]\d+)?)\s?(KG|GR|G|ML|CL|LT|L)\b|\bX\s?(\d{1,2})\b""")
    private val keepUppercase = setOf("UHT", "BIO", "DOP", "IGP", "DOC", "DOCG", "EVO", "XL", "XXL")

    /**
     * Groups recognized text (top-down coordinates) into receipt rows.
     */
    fun rows(lines: List<RecognizedLine>): List<String> {
        if (lines.isEmpty()) return emptyList()
        val avgHeight = lines.map { it.height }.average().toFloat().coerceAtLeast(1f)
        val sorted = lines.sortedBy { it.midY }
        val grouped = mutableListOf<MutableList<RecognizedLine>>()
        for (line in sorted) {
            val last = grouped.lastOrNull()
            val anchor = last?.firstOrNull()
            if (anchor != null && abs(anchor.midY - line.midY) < avgHeight * 0.55f) {
                last.add(line)
            } else {
                grouped.add(mutableListOf(line))
            }
        }
        return grouped.map { row ->
            row.sortedBy { it.left }.joinToString("  ") { it.text }
        }
    }

    fun parse(lines: List<RecognizedLine>): List<ReceiptLine> = parseRows(rows(lines))

    fun parseRows(rows: List<String>): List<ReceiptLine> {
        val items = mutableListOf<ReceiptLine>()
        var pendingCount: Int? = null
        var pendingWeight: String? = null
        var reachedTotal = false

        for (raw in rows) {
            val row = normalize(raw)
            if (row.isEmpty() || reachedTotal) continue
            if (isTotal(row)) {
                reachedTotal = true
                continue
            }

            val multiple = quantityLine(row)
            if (multiple != null) {
                val last = items.lastOrNull()
                val unitPrice = multiple.second
                if (last?.price != null && unitPrice != null &&
                    abs(last.price - multiple.first * unitPrice) < 0.02
                ) {
                    items[items.lastIndex] = last.copy(count = multiple.first)
                } else {
                    pendingCount = multiple.first
                }
                continue
            }

            val weight = weightLine(row)
            if (weight != null) {
                val last = items.lastOrNull()
                if (last != null && last.quantity == null && pendingWeight == null && last.price != null && row.contains("/KG")) {
                    items[items.lastIndex] = last.copy(quantity = weight)
                } else {
                    pendingWeight = weight
                }
                continue
            }

            if (isNoise(row)) continue
            val (description, price) = splitPrice(row) ?: continue
            if (price < 0.0) continue
            var result = item(description, price) ?: continue
            pendingCount?.let {
                result = result.copy(count = it)
                pendingCount = null
            }
            pendingWeight?.let {
                if (result.quantity == null) result = result.copy(quantity = it)
                pendingWeight = null
            }
            items.add(result)
        }
        return merge(items)
    }

    private fun isTotal(row: String): Boolean =
        totalWords.any { row.startsWith(it) || row.contains(" $it ") }

    private fun isNoise(row: String): Boolean {
        val matchesWord = noiseWords.any { word ->
            if (word.all { it.isLetter() }) {
                Regex("""(^|[^A-Z])$word([^A-Z]|$)""").containsMatchIn(row)
            } else {
                row.contains(word)
            }
        }
        return matchesWord || dateNoiseRegex.containsMatchIn(row) || timeNoiseRegex.containsMatchIn(row)
    }

    private fun quantityLine(row: String): Pair<Int, Double?>? {
        val match = quantityLineRegex.find(row) ?: return null
        val count = match.groupValues[1].toIntOrNull() ?: return null
        if (count <= 1) return null
        val unitPrice = match.groupValues[2].replace(',', '.').toDoubleOrNull()
        return count to unitPrice
    }

    private fun weightLine(row: String): String? {
        val match = weightLineRegex.find(row) ?: return null
        return "${match.groupValues[1].replace('.', ',')} kg"
    }

    private fun splitPrice(row: String): Pair<String, Double>? {
        val match = splitPriceRegex.find(row) ?: return null
        val price = match.groupValues[2].replace(',', '.').toDoubleOrNull() ?: return null
        return match.groupValues[1] to price
    }

    private fun item(description: String, price: Double): ReceiptLine? {
        var text = description
        text = leadingCodeRegex.replace(text, "")
        text = vatRegex.replace(text, "")
        text = symbolsRegex.replace(text, " ")

        var quantity: String? = null
        sizeRegex.find(text)?.let { match ->
            quantity = if (match.groupValues[1].isNotEmpty()) {
                formatSize(match.groupValues[1], match.groupValues[2])
            } else {
                "x${match.groupValues[3]}"
            }
            text = sizeRegex.replace(text, " ")
        }

        val words = text.split(' ', '.', ',').filter { it.isNotEmpty() }
        val expanded = words.flatMap { word ->
            ReceiptAbbreviations.expand(word).split(' ').filter { it.isNotEmpty() }
        }
        val name = expanded.joinToString(" ") { titleCaseWord(it) }.trim()
        if (name.count { it.isLetter() } < 3) return null
        return ReceiptLine(
            name = capitalizeFirst(name),
            quantity = quantity,
            count = 1,
            price = price
        )
    }

    private fun merge(items: List<ReceiptLine>): List<ReceiptLine> {
        val merged = mutableListOf<ReceiptLine>()
        for (item in items) {
            val idx = merged.indexOfFirst { it.name == item.name && it.quantity == item.quantity }
            if (idx >= 0) {
                merged[idx] = merged[idx].copy(count = merged[idx].count + item.count)
            } else {
                merged.add(item)
            }
        }
        return merged
    }

    fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .uppercase()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun titleCaseWord(word: String): String =
        if (word.uppercase() in keepUppercase) word.uppercase() else word.lowercase()

    private fun capitalizeFirst(text: String): String =
        text.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

    private fun formatSize(amount: String, unit: String): String {
        val value = amount.replace('.', ',')
        return when (unit) {
            "KG" -> "$value kg"
            "GR", "G" -> "$value g"
            "ML" -> "$value ml"
            "CL" -> "$value cl"
            else -> "$value L"
        }
    }
}

object ReceiptAbbreviations {
    val table = mapOf(
        "PS" to "parzialmente scremato", "P.S" to "parzialmente scremato", "PSCR" to "parzialmente scremato",
        "INT" to "intero", "SCR" to "scremato", "FRES" to "fresco", "FRESC" to "fresco", "FR" to "fresco",
        "MOZZ" to "mozzarella", "MOZZAR" to "mozzarella", "PROSC" to "prosciutto", "PROSCIUT" to "prosciutto", "CRU" to "crudo",
        "COT" to "cotto", "FORM" to "formaggio", "FORMAG" to "formaggio", "YOG" to "yogurt", "YOGH" to "yogurt",
        "BISC" to "biscotti", "BISCOT" to "biscotti", "POM" to "pomodori", "POMOD" to "pomodori", "SURG" to "surgelati",
        "ACQ" to "acqua", "NAT" to "naturale", "FRIZ" to "frizzante", "FRIZZ" to "frizzante", "EXTRAV" to "extravergine",
        "ZUCCH" to "zucchine", "ZUCC" to "zucchine", "INS" to "insalata", "INSAL" to "insalata", "BAN" to "banane",
        "PARM" to "parmigiano", "REGG" to "reggiano", "PROV" to "provola", "MORT" to "mortadella", "SALS" to "salsiccia",
        "PETT" to "petto", "POLL" to "pollo", "MACIN" to "macinato", "BOV" to "bovino", "SUIN" to "suino",
        "CARC" to "carciofi", "MELANZ" to "melanzane", "PEPER" to "peperoni", "PATAT" to "patate", "CIPOL" to "cipolle",
        "ARAN" to "arance", "LIMON" to "limoni", "FRAG" to "fragole", "MARMEL" to "marmellata", "CIOCC" to "cioccolato",
        "PAN" to "pane", "PANCAR" to "pancarrè", "FARIN" to "farina", "ZUCCHER" to "zucchero", "SPAGH" to "spaghetti",
        "CONF" to "", "PZ" to "", "CF" to "", "NR" to ""
    )

    fun expand(word: String): String = table[word.uppercase()] ?: word
}
