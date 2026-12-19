package com.callguard.spam.classify

import org.junit.Assert.assertEquals
import org.junit.Test

/** An ellipsis in ordinary text is not a link (#43). */
class EllipsisUrlTest {
    @Test
    fun ellipsisTextHasNoUrl() {
        listOf("Call me...in 10", "Paid Rs 500...in cash", "Going home…to sleep", "abc..com").forEach {
            assertEquals(it, emptyList<String>(), TextNormalizer.normalize(it).urlHosts)
        }
    }

    @Test
    fun dottedHostsAreStillUrls() {
        val hosts = TextNormalizer.normalize("see a.b.example.co.in/x and bit.ly/y").urlHosts

        assertEquals(listOf("a.b.example.co.in", "bit.ly"), hosts)
    }
}
