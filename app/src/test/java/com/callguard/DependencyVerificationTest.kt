package com.callguard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The checks that docs/reference/gradle-tasks.md names: verified artifacts, a wrapper checksum and offline
 * Robolectric.
 */
class DependencyVerificationTest {
    @Test
    fun everyArtifactIsCheckedAgainstAChecksumWithNoTrustRule() {
        val metadata = File("../gradle/verification-metadata.xml").readText()

        assertTrue(metadata.contains("<verify-metadata>true</verify-metadata>"))
        assertFalse(metadata.contains("<trust"))
    }

    @Test
    fun theWrapperDistributionHasAChecksum() {
        val properties = File("../gradle/wrapper/gradle-wrapper.properties").readText()

        assertTrue(Regex("distributionSha256Sum=[0-9a-f]{64}").containsMatchIn(properties))
    }

    @Test
    fun robolectricRunsOffline() {
        assertEquals("true", System.getProperty("robolectric.offline"))
    }
}
