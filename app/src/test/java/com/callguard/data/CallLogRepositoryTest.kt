package com.callguard.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.callguard.core.PhoneNumber
import com.callguard.identity.SourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CallLogRepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val repo = CallLogRepository(CallGuardDb(context))
    private val caller = PhoneNumber("+919876501234")
    private val other = PhoneNumber("+919876501235")

    private fun log(
        number: PhoneNumber,
        direction: Direction,
        timestamp: Long,
    ) {
        repo.add(
            CallLogEntry(
                number = number.e164,
                name = null,
                source = SourceKind.NONE,
                direction = direction,
                outcome = "ALLOWED",
                timestamp = timestamp,
            ),
        )
    }

    @Test
    fun lastIncomingAtIsNullWithNoCalls() {
        assertNull(repo.lastIncomingAt(caller))
    }

    @Test
    fun lastIncomingAtReturnsTheLatestIncomingCallOfThatNumberOnly() {
        log(caller, Direction.INCOMING, 1_000L)
        log(caller, Direction.INCOMING, 2_000L)
        log(caller, Direction.OUTGOING, 3_000L)
        log(other, Direction.INCOMING, 4_000L)

        assertEquals(2_000L, repo.lastIncomingAt(caller))
    }
}
