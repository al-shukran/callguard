package com.callguard.spam.classify

import com.callguard.bridge.BridgeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Long runs of repeated text must not overflow a small thread stack (#43). The SMS receiver classifies on its own
 * thread, and an overflow there used to lose the text.
 */
class LongTextStackTest {
    @Test
    fun longDottedTextIsNormalizedOnASmallStack() {
        val text = "a.".repeat(2_000) + " visit example.com"

        val hosts = onSmallStack { TextNormalizer.normalize(text).urlHosts }

        assertEquals(listOf("example.com"), hosts)
    }

    @Test
    fun longDottedTextIsClassifiedOnASmallStack() {
        val verdict = onSmallStack { SmsClassifier().classify("+919876501234", "a.".repeat(2_000)) }

        assertTrue(verdict.spamScore in 0.0..1.0)
    }

    @Test
    fun longTildeTitleIsParsedOnASmallStack() {
        val name = onSmallStack { BridgeParser.profileName("~" + "a ".repeat(20_000)) }

        assertNull(name)
    }

    /** Runs [work] on a thread with a 512 KiB stack and returns its result, or rethrows what it threw. */
    private fun <T> onSmallStack(work: () -> T): T {
        var result: Result<T>? = null
        val thread = Thread(null, { result = runCatching(work) }, "small-stack", SMALL_STACK_BYTES)
        thread.start()
        thread.join()
        return result!!.getOrThrow()
    }

    private companion object {
        const val SMALL_STACK_BYTES = 512L * 1024
    }
}
