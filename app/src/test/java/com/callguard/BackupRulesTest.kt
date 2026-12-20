package com.callguard

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class BackupRulesTest {
    private val androidNs = "http://schemas.android.com/apk/res/android"

    private fun parse(path: String): Document =
        DocumentBuilderFactory
            .newInstance()
            .apply {
                isNamespaceAware = true
            }.newDocumentBuilder()
            .parse(File(path))

    @Test
    fun applicationPointsToExtractionRulesAndDisablesFullBackup() {
        val app = parse("src/main/AndroidManifest.xml").getElementsByTagName("application").item(0) as Element

        assertEquals("false", app.getAttributeNS(androidNs, "allowBackup"))
        assertEquals("@xml/data_extraction_rules", app.getAttributeNS(androidNs, "dataExtractionRules"))
        assertEquals("false", app.getAttributeNS(androidNs, "fullBackupContent"))
    }

    @Test
    fun cloudBackupExcludesEveryStandardDomain() {
        val rules = parse("src/main/res/xml/data_extraction_rules.xml")

        assertEquals(
            listOf("root", "file", "database", "sharedpref", "external"),
            excludedDomains(rules, "cloud-backup"),
        )
    }

    @Test
    fun deviceTransferExcludesEveryDomainIncludingDeviceProtected() {
        val rules = parse("src/main/res/xml/data_extraction_rules.xml")

        assertEquals(
            listOf(
                "root",
                "file",
                "database",
                "sharedpref",
                "external",
                "device_root",
                "device_file",
                "device_database",
                "device_sharedpref",
            ),
            excludedDomains(rules, "device-transfer"),
        )
    }

    private fun excludedDomains(
        rules: Document,
        section: String,
    ): List<String> {
        val block = rules.getElementsByTagName(section).item(0) as Element
        val excludes = block.getElementsByTagName("exclude")
        return (0 until excludes.length).map { (excludes.item(it) as Element).getAttribute("domain") }
    }
}
