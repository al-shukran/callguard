package com.callguard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// A +91 number outside the synthetic pattern "+91 98765 0xxxx" (AGENTS.md, Privacy and security).
private val NON_SYNTHETIC_INDIAN_NUMBER = Regex("""\+91[ -]?(?!98765[ -]?0)[6-9][0-9]{4}[ -]?[0-9]{5}""")

class SyntheticNumbersTest {
    @Test
    fun noSourceFileHasAnIndianNumberOutsideTheSyntheticPattern() {
        val sources = File("src/main/java").walkTopDown().filter { it.isFile }.toList()
        assertTrue("no source files found under src/main/java", sources.isNotEmpty())

        val offenders = sources.flatMap { offendingLines(it) }

        assertEquals(emptyList<String>(), offenders)
    }

    private fun offendingLines(source: File): List<String> =
        source.readLines().mapIndexedNotNull { index, line ->
            if (NON_SYNTHETIC_INDIAN_NUMBER.containsMatchIn(line)) "${source.path}:${index + 1}" else null
        }
}
