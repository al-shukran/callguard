package com.callguard.call

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DialerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun placeCallIsRefusedWithoutCallPhone() {
        assertFalse(Dialer.placeCall(context, "+919876501234"))
    }
}
