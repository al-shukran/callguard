package com.callguard.spam.classify

/** Finds an OTP made of letters and digits, such as G-482913 or A1B2C3, next to an OTP keyword. */
internal object AlphanumericCode {
    private val keywordRe = Regex("""\b(?:otp|code|password|passcode|pin)\b""", RegexOption.IGNORE_CASE)
    private val tokenRe = Regex("""[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*""")
    private const val WINDOW = 40
    private const val MIN_CHARS = 4
    private const val MAX_CHARS = 8

    /**
     * The first code within 40 characters of an OTP keyword, after the keyword first, then before it. A code has 4 to
     * 8 letters and digits (one or more dashes allowed), at least one digit, and no lowercase letter. A plain number
     * of OTP length ends the search, so the numeric rule keeps it. Null when there is none.
     */
    fun find(raw: String): String? =
        keywordRe.findAll(raw).firstNotNullOfOrNull { key ->
            val after = raw.substring(key.range.last + 1, minOf(raw.length, key.range.last + 1 + WINDOW))
            val before = raw.substring(maxOf(0, key.range.first - WINDOW), key.range.first)
            firstCode(tokens(after)) ?: firstCode(tokens(before).asReversed())
        }

    private fun tokens(text: String): List<String> = tokenRe.findAll(text).map { it.value }.toList()

    private fun firstCode(tokens: List<String>): String? = tokens.takeWhile { !isPlainNumber(it) }.firstOrNull(::isCode)

    private fun chars(token: String): String = token.filter { it != '-' }

    private fun isPlainNumber(token: String): Boolean {
        val chars = chars(token)
        return chars.length in MIN_CHARS..MAX_CHARS && chars.all { it.isDigit() }
    }

    private fun isCode(token: String): Boolean {
        val chars = chars(token)
        return chars.length in MIN_CHARS..MAX_CHARS && chars.any { it.isDigit() } && chars.none { it.isLowerCase() }
    }
}
