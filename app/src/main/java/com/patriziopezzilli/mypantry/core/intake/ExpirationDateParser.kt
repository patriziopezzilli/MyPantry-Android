package com.patriziopezzilli.mypantry.core.intake

import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class DateCandidate(
    val dateMillis: Long,
    val score: Int,
    val text: String
)

object ExpirationDateParser {
    val keywords = listOf(
        "DA CONSUMARSI ENTRO", "DA CONSUMARE ENTRO", "CONSUMARSI", "PREFERIBILMENTE", "SCADENZA", "SCAD", "TMC",
        "BEST BEFORE", "BEST BY", "USE BY", "EXPIRY", "EXPIRES", "EXP", "BB", "BBE", "MHD", "CONSUMIR", "A CONSOMMER", "DLC", "DLUO"
    )
    val negativeKeywords = listOf("PROD", "CONF", "PACKED", "LOTTO", "LOT", "IMBALL", "FABBR", "MFG", "MFD")

    private val months: List<Pair<List<String>, Int>> = listOf(
        listOf("GENNAIO", "GENN", "GEN", "JANUARY", "JAN") to 1,
        listOf("FEBBRAIO", "FEBBR", "FEB", "FEBRUARY") to 2,
        listOf("MARZO", "MAR", "MARCH") to 3,
        listOf("APRILE", "APR", "APRIL") to 4,
        listOf("MAGGIO", "MAG", "MAY") to 5,
        listOf("GIUGNO", "GIU", "JUNE", "JUN") to 6,
        listOf("LUGLIO", "LUG", "JULY", "JUL") to 7,
        listOf("AGOSTO", "AGO", "AUGUST", "AUG") to 8,
        listOf("SETTEMBRE", "SETT", "SET", "SEPTEMBER", "SEPT", "SEP") to 9,
        listOf("OTTOBRE", "OTT", "OCTOBER", "OCT") to 10,
        listOf("NOVEMBRE", "NOV", "NOVEMBER") to 11,
        listOf("DICEMBRE", "DIC", "DECEMBER", "DEC") to 12
    )

    private val monthPattern: String = months.flatMap { it.first }
        .sortedByDescending { it.length }
        .joinToString("|")

    private val numericDateRegex = Regex("""(?<![\d])(\d{1,2})\s?[./\-]\s?(\d{1,2})\s?[./\-]\s?(\d{4}|\d{2})(?![\d])""")
    private val dayMonthNameYearRegex = Regex("""(?<![\d])(\d{1,2})\s?[ ./\-]?\s?($monthPattern)\.?\s?[ ./\-]?\s?(\d{4}|\d{2})(?![\d])""")
    private val monthNameYearRegex = Regex("""(?<![A-Z])($monthPattern)\.?\s?[ ./\-]?\s?(\d{4}|\d{2})(?![\d])""")
    private val monthYear4Regex = Regex("""(?<![\d./\-])(\d{1,2})\s?[./\-]\s?(\d{4})(?![\d])""")
    private val monthYear2Regex = Regex("""(?<![\d./\-])(\d{1,2})\s?[./\-]\s?(\d{2})(?![\d./\-])""")

    fun candidates(
        lines: List<String>,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<DateCandidate> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val earliest = today.minusDays(30)
        val latest = today.plusYears(10)

        val best = mutableMapOf<LocalDate, Pair<DateCandidate, Int>>()
        val normalized = lines.map { normalize(it) }

        normalized.forEachIndexed { index, line ->
            val keywordHere = keywords.any { line.contains(it) }
            val keywordAbove = index > 0 && keywords.any { normalized[index - 1].contains(it) }
            val negative = negativeKeywords.any { line.contains(it) }

            for (found in datesInLine(line, allowShortMonthYear = keywordHere || keywordAbove)) {
                if (found.date < earliest || found.date > latest) continue
                var score = found.baseScore
                if (keywordHere) score += 5 else if (keywordAbove) score += 3
                if (negative && !keywordHere) score -= 4
                if (!found.date.isBefore(today)) score += 1
                val millis = found.date.atStartOfDay(zone).toInstant().toEpochMilli()
                val candidate = DateCandidate(millis, score, lines[index])
                val existing = best[found.date]
                if (existing == null || score > existing.second) {
                    best[found.date] = candidate to score
                }
            }
        }

        return best.entries
            .sortedWith(compareByDescending<Map.Entry<LocalDate, Pair<DateCandidate, Int>>> { it.value.second }.thenBy { it.key })
            .map { it.value.first }
    }

    fun bestDateMillis(
        lines: List<String>,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? = candidates(lines, nowMillis, zone).firstOrNull()?.dateMillis

    private data class Found(val date: LocalDate, val baseScore: Int)

    private fun datesInLine(line: String, allowShortMonthYear: Boolean): List<Found> {
        val results = mutableListOf<Found>()
        val consumed = mutableListOf<IntRange>()
        fun overlaps(range: IntRange): Boolean = consumed.any { it.first <= range.last && range.first <= it.last }

        for (m in numericDateRegex.findAll(line)) {
            makeDate(m.groupValues[1], m.groupValues[2], m.groupValues[3])?.let { date ->
                results.add(Found(date, 3))
                consumed.add(m.range)
            }
        }
        for (m in dayMonthNameYearRegex.findAll(line)) {
            if (overlaps(m.range)) continue
            val month = monthNumber(m.groupValues[2]) ?: continue
            makeDate(m.groupValues[1], month.toString(), m.groupValues[3])?.let { date ->
                results.add(Found(date, 3))
                consumed.add(m.range)
            }
        }
        for (m in monthNameYearRegex.findAll(line)) {
            if (overlaps(m.range)) continue
            val month = monthNumber(m.groupValues[1]) ?: continue
            endOfMonth(month, m.groupValues[2])?.let { date ->
                results.add(Found(date, 2))
                consumed.add(m.range)
            }
        }
        for (m in monthYear4Regex.findAll(line)) {
            if (overlaps(m.range)) continue
            val month = m.groupValues[1].toIntOrNull() ?: continue
            endOfMonth(month, m.groupValues[2])?.let { date ->
                results.add(Found(date, 2))
                consumed.add(m.range)
            }
        }
        if (allowShortMonthYear) {
            for (m in monthYear2Regex.findAll(line)) {
                if (overlaps(m.range)) continue
                val month = m.groupValues[1].toIntOrNull() ?: continue
                endOfMonth(month, m.groupValues[2])?.let { date ->
                    results.add(Found(date, 1))
                }
            }
        }
        return results
    }

    fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        val upper = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").uppercase()
        val chars = upper.toCharArray()
        for (i in chars.indices) {
            val prev = if (i > 0) chars[i - 1] else ' '
            val next = if (i + 1 < chars.size) chars[i + 1] else ' '
            val betweenDigits = (prev.isDigit() || prev == '/' || prev == '.') && (next.isDigit() || next == '/' || next == '.')
            if (!betweenDigits || (!prev.isDigit() && !next.isDigit())) continue
            when (chars[i]) {
                'O' -> chars[i] = '0'
                'I', 'L' -> chars[i] = '1'
            }
        }
        return String(chars)
    }

    private fun monthNumber(name: String): Int? = months.firstOrNull { name in it.first }?.second

    private fun fullYear(text: String): Int? {
        val v = text.toIntOrNull() ?: return null
        return if (text.length == 2) 2000 + v else v
    }

    private fun makeDate(dayStr: String, monthStr: String, yearStr: String): LocalDate? {
        val d = dayStr.toIntOrNull() ?: return null
        val m = monthStr.toIntOrNull() ?: return null
        val y = fullYear(yearStr) ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return try {
            LocalDate.of(y, m, d)
        } catch (_: Exception) {
            null
        }
    }

    private fun endOfMonth(month: Int, yearStr: String): LocalDate? {
        if (month !in 1..12) return null
        val y = fullYear(yearStr) ?: return null
        return try {
            YearMonth.of(y, month).atEndOfMonth()
        } catch (_: Exception) {
            null
        }
    }
}
