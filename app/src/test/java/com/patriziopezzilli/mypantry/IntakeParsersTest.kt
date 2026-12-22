package com.patriziopezzilli.mypantry.core.intake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime

class IntakeParsersTest {
    private val zone = ZoneOffset.UTC
    private val now = ZonedDateTime.of(2026, 5, 1, 10, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun receiptParserExtractsItemsAndFiltersTotals() {
        val lines = listOf(
            RecognizedLine("LATTE INTERO 1L", 10f, 100f, 200f, 20f),
            RecognizedLine("1,49", 300f, 100f, 50f, 20f),
            RecognizedLine("PROSCIUTTO COTTO", 10f, 140f, 200f, 20f),
            RecognizedLine("2,80", 300f, 140f, 50f, 20f),
            RecognizedLine("TOTALE EURO", 10f, 200f, 200f, 20f),
            RecognizedLine("4,29", 300f, 200f, 50f, 20f)
        )
        val parsed = ReceiptParser.parse(lines)
        assertEquals(2, parsed.size)
        assertTrue(parsed[0].name.contains("Latte", ignoreCase = true))
        assertEquals(1.49, parsed[0].price!!, 0.01)
    }

    @Test
    fun expirationDateParserScoresKeywordDatesHighest() {
        val lines = listOf(
            "PROD 01/05/2026",
            "DA CONSUMARSI ENTRO 25/06/2026"
        )
        val candidates = ExpirationDateParser.candidates(lines, nowMillis = now, zone = zone)
        assertTrue(candidates.isNotEmpty())
        val topDate = Instant.ofEpochMilli(candidates.first().dateMillis).atZone(zone).toLocalDate()
        assertEquals(2026, topDate.year)
        assertEquals(6, topDate.monthValue)
        assertEquals(25, topDate.dayOfMonth)
    }
}
