package com.callguard.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.callguard.core.PhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Version 1 learned app names from message text, so an upgrade drops them (#46). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CallGuardDbUpgradeTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun appNamesFromVersionOneAreDropped() {
        context.deleteDatabase("callguard.db") // the app may have created the current schema already
        val file = context.getDatabasePath("callguard.db").apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use {
            it.execSQL(
                "CREATE TABLE cache (number TEXT PRIMARY KEY, name TEXT NOT NULL, " +
                    "origin TEXT NOT NULL, last_seen INTEGER NOT NULL)",
            )
            it.execSQL("INSERT INTO cache VALUES ('+919876501234', 'Bank Support', 'app:com.whatsapp', 1)")
            it.execSQL("INSERT INTO cache VALUES ('+919876500001', 'Asha Verma', 'sms', 1)")
            it.version = 1
        }

        val cache = CacheRepository(CallGuardDb(context))

        assertNull(cache.get(PhoneNumber("+919876501234")))
        assertEquals("Asha Verma", cache.get(PhoneNumber("+919876500001"))?.name)
    }
}
