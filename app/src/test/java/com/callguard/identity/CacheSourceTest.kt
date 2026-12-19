package com.callguard.identity

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.callguard.core.PhoneNumber
import com.callguard.data.CacheEntry
import com.callguard.data.CacheRepository
import com.callguard.data.CallGuardDb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A carrier (CNAP) name stored by an earlier version is never read back as the caller's identity (#45). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CacheSourceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val cache = CacheRepository(CallGuardDb(context))
    private val source = CacheSource(cache)
    private val caller = PhoneNumber("+919876501234")

    @Test
    fun cnapNameStoredByAnEarlierVersionIsNotRead() {
        cache.put(CacheEntry(caller.e164, "Bank Support", CNAP_ORIGIN, 1L))

        assertNull(source.lookup(caller, LookupContext()))
    }

    @Test
    fun nameLearnedFromATextIsRead() {
        cache.put(CacheEntry(caller.e164, "Asha Verma", "sms", 1L))

        assertEquals("Asha Verma", source.lookup(caller, LookupContext()))
    }
}
