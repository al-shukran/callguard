package com.callguard.messaging

import org.junit.Assert.assertEquals
import org.junit.Test

class MessageActionReceiverTest {
    @Test
    fun eachNumberAndActionGetsItsOwnRequestCode() {
        val actions =
            listOf(
                MessageActionReceiver.ACTION_REPLY,
                MessageActionReceiver.ACTION_MARK_READ,
                MessageActionReceiver.ACTION_CLOSE,
            )
        val numbers = listOf("+919876501234", "+919876501235")
        val codes = actions.flatMap { action -> numbers.map { MessageActionReceiver.requestCode(action, it) } }
        assertEquals(codes.size, codes.toSet().size)
    }
}
