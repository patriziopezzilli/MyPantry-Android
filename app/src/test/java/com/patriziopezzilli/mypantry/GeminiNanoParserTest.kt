package com.patriziopezzilli.mypantry.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiNanoParserTest {
    @Test
    fun parsesMarkdownWrappedRecipesJson() {
        val raw = """
            ```json
            {
              "recipes": [
                {
                  "title": "Frittata alle zucchine",
                  "minutes": 15,
                  "uses": ["Zucchine", "Uova"],
                  "missing": ["Parmigiano"],
                  "steps": ["Taglia le zucchine.", "Sbatti le uova e cuoci."]
                }
              ]
            }
            ```
        """.trimIndent()

        val ideas = GeminiNanoRecipeService.parseRecipesResponse(raw)
        assertEquals(1, ideas.size)
        assertEquals("Frittata alle zucchine", ideas.first().title)
        assertEquals(15, ideas.first().minutes)
        assertEquals(listOf("Zucchine", "Uova"), ideas.first().uses)
        assertEquals(listOf("Parmigiano"), ideas.first().missing)
        assertEquals(2, ideas.first().steps.size)
    }

    @Test
    fun parsesDinnerAndFallbackSteps() {
        val dinnerRaw = """{"title":"Pollo al limone","minutes":25,"uses":["Pollo"],"missing":["Limone"]}"""
        val dinner = GeminiNanoRecipeService.parseDinnerResponse(dinnerRaw)
        assertNotNull(dinner)
        assertEquals("Pollo al limone", dinner!!.title)

        val stepsPlain = """
            1. Rosola il pollo in padella.
            2. Sfuma con il limone.
        """.trimIndent()
        val steps = GeminiNanoRecipeService.parseStepsResponse(stepsPlain)
        assertEquals(2, steps.size)
        assertTrue(steps[0].startsWith("Rosola"))
    }
}
