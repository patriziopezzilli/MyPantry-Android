package com.patriziopezzilli.mypantry.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NicknameValidatorTest {
    @Test
    fun acceptsCleanFamilyNames() {
        assertNull(NicknameValidator.validate("Casa Rossi"))
        assertNull(NicknameValidator.validate("Family_2026"))
        assertNull(NicknameValidator.validate("L'orto di Anna"))
    }

    @Test
    fun rejectsInvalidLengthAndCharacters() {
        assertEquals(NicknameValidator.Problem.TOO_SHORT, NicknameValidator.validate("ab"))
        assertEquals(NicknameValidator.Problem.TOO_LONG, NicknameValidator.validate("a".repeat(21)))
        assertEquals(NicknameValidator.Problem.INVALID_CHARACTERS, NicknameValidator.validate("Rossi🏡"))
    }

    @Test
    fun rejectsPantryCodesAndBannedWords() {
        assertEquals(NicknameValidator.Problem.LOOKS_LIKE_CODE, NicknameValidator.validate("AB34CD"))
        assertEquals(NicknameValidator.Problem.LOOKS_LIKE_CODE, NicknameValidator.validate("Casa XY9Z2K", pantryCode = "XY9Z2K"))
        assertEquals(NicknameValidator.Problem.NOT_ALLOWED, NicknameValidator.validate("c4zz0"))
    }
}
