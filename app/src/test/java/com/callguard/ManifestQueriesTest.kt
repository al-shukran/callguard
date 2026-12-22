package com.callguard

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The App Bridge reads the bridged apps only when the manifest lists them in queries (#64). */
class ManifestQueriesTest {
    private val androidNs = "http://schemas.android.com/apk/res/android"

    @Test
    fun queriesListBothBridgedPackages() {
        val manifest =
            DocumentBuilderFactory
                .newInstance()
                .apply { isNamespaceAware = true }
                .newDocumentBuilder()
                .parse(File("src/main/AndroidManifest.xml"))
        val packages = (manifest.getElementsByTagName("queries").item(0) as Element).getElementsByTagName("package")

        assertEquals(
            listOf("com.whatsapp", "com.whatsapp.w4b"),
            (0 until packages.length).map { (packages.item(it) as Element).getAttributeNS(androidNs, "name") },
        )
    }
}
