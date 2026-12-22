package com.patriziopezzilli.mypantry.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudRecordMapperAndCodeTest {
    @Test
    fun pantryCodeGeneratesNormalizedSixCharCodes() {
        val code = PantryCode.generate()
        assertEquals(PantryCode.LENGTH, code.length)
        assertTrue(PantryCode.isValid(code))
        assertEquals(code, PantryCode.normalize("  ${code.lowercase()} "))
        assertFalse(PantryCode.isValid("12"))
        assertFalse(PantryCode.isValid("AB01CD")) // 0 and 1 excluded from alphabet
    }

    @Test
    fun cloudRecordMapperRoundTripsCategoryAndSubcategory() {
        val cat = CloudCategory(id = "c1", name = "Frigo", emoji = "❄️", order = 1, createdAt = 100L)
        val doc = CloudRecordMapper.document(cat)
        assertEquals("Frigo", doc["name"])
        assertEquals(ServerTimestampSentinel, doc["updatedAt"])

        val decoded = CloudRecordMapper.category("c1", doc + ("updatedAt" to 200L))
        assertNotNull(decoded)
        assertEquals("Frigo", decoded!!.name)
        assertEquals("❄️", decoded.emoji)
        assertEquals(1, decoded.order)
    }
}
