package com.callguard.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The labels must match the app: CACHE reads no text names in a release build, and the export file holds texts. */
class SettingsSectionsTest {
    private val source = File("src/main/java/com/callguard/ui/screens/SettingsSections.kt").readText()

    @Test
    fun cacheRowDoesNotSayNamesAreLearnedFromCallsAndTexts() {
        val row = source.lines().single { it.contains("title = \"CACHE\"") }

        assertFalse("CACHE row: $row", row.contains("LEARNED FROM CALLS"))
    }

    @Test
    fun exportLabelNamesTexts() {
        val label =
            Regex("label = \"(EXPORT [^\"]*)\"")
                .find(source)
                ?.groupValues
                ?.get(1)
                .orEmpty()

        assertTrue("export label must name texts: $label", label.contains("TEXTS"))
    }

    @Test
    fun guardFooterShowsBuildVersionName() {
        val footer = source.lines().single { it.contains("INDIA") }

        assertTrue(
            "footer must show BuildConfig.VERSION_NAME: $footer",
            footer.contains("CALLGUARD \${BuildConfig.VERSION_NAME}"),
        )
    }
}
