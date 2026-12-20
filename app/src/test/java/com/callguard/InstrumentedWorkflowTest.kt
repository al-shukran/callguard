package com.callguard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class InstrumentedWorkflowTest {
    private val job: String =
        File("../.github/workflows/instrumented-comment.yml")
            .readText()
            .substringAfter("\n  instrumented:\n")
            .substringBefore("\n  report:\n")

    @Test
    fun instrumentedJobWaitsForAcknowledgeSoItTestsTheSha() {
        assertTrue(job.contains("\n    needs: acknowledge\n"))
    }

    @Test
    fun instrumentedJobChecksOutTheShaThatAcknowledgeReported() {
        assertTrue(job.contains("ref: \${{ needs.acknowledge.outputs.sha }}"))
        assertFalse(job.contains("refs/pull/"))
    }
}
