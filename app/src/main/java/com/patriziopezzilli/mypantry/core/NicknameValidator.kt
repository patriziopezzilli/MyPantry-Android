package com.patriziopezzilli.mypantry.core

import java.text.Normalizer

object NicknameValidator {
    enum class Problem {
        TOO_SHORT,
        TOO_LONG,
        INVALID_CHARACTERS,
        NOT_ALLOWED,
        LOOKS_LIKE_CODE
    }

    const val MIN_LENGTH = 3
    const val MAX_LENGTH = 20
    private val allowedPunctuation = setOf(' ', '-', '_', '.', '\'')

    fun clean(input: String): String =
        input.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")

    fun validate(input: String, pantryCode: String? = null): Problem? {
        val name = clean(input)
        if (name.length < MIN_LENGTH) return Problem.TOO_SHORT
        if (name.length > MAX_LENGTH) return Problem.TOO_LONG
        if (!isAllowedChars(name)) return Problem.INVALID_CHARACTERS
        if (looksLikeCode(name, pantryCode)) return Problem.LOOKS_LIKE_CODE
        if (containsBannedWord(name)) return Problem.NOT_ALLOWED
        return null
    }

    fun isValid(input: String, pantryCode: String? = null): Boolean =
        validate(input, pantryCode) == null

    private fun isAllowedChars(name: String): Boolean {
        var i = 0
        while (i < name.length) {
            val cp = name.codePointAt(i)
            val charCount = Character.charCount(cp)
            if (charCount > 1) return false // Reject surrogate pairs / emojis
            val ch = name[i]
            val ok = ch.isLetterOrDigit() || ch in allowedPunctuation
            if (!ok) return false
            i += charCount
        }
        return true
    }

    fun looksLikeCode(name: String, pantryCode: String?): Boolean {
        val compact = name.uppercase().filter { !it.isWhitespace() }
        if (!pantryCode.isNullOrEmpty() && compact.contains(pantryCode.uppercase())) return true
        return name.uppercase().split(' ').any { token ->
            PantryCode.isValid(token) && token.any { it.isDigit() }
        }
    }

    fun normalizedForFilter(name: String): String {
        val leet = mapOf(
            '0' to 'o', '1' to 'i', '3' to 'e', '4' to 'a',
            '5' to 's', '7' to 't', '@' to 'a', '$' to 's', '!' to 'i'
        )
        val decomposed = Normalizer.normalize(name, Normalizer.Form.NFD)
        val noDiacritics = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase()
        val mapped = noDiacritics.map { leet[it] ?: it }.filter { it.isLetter() }
        val result = StringBuilder()
        for (ch in mapped) {
            if (result.isEmpty() || result.last() != ch) {
                result.append(ch)
            }
        }
        return result.toString()
    }

    fun containsBannedWord(name: String): Boolean {
        var normalized = normalizedForFilter(name)
        for (word in ProfanityList.allowed) {
            normalized = normalized.replace(word, "")
        }
        return ProfanityList.stems.any { normalized.contains(it) } ||
            ProfanityList.reserved.any { normalized.contains(it) }
    }
}

object ProfanityList {
    val stems = listOf(
        // Italian
        "cazo", "minchi", "stronz", "vafancul", "fancul", "merda", "putan", "troia", "zocol", "coglion",
        "bastard", "porcodi", "porcamadon", "diocan", "diopor", "frocio", "richion", "terone",
        // English
        "fuck", "shit", "bitch", "cunt", "whore", "slut", "niga", "niger", "hitler", "ashole"
    )
    val allowed = listOf("nigeria")
    val reserved = listOf("admin", "mypantry", "moderator", "suport", "oficial")
}
