package com.callguard.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

private val EXTERNAL_STORAGE_CALLS = listOf("getExternalFilesDir", "getExternalStorage", "Environment.getExternal")

class ExportLocationTest {
    @Test
    fun noSourceFileWritesToExternalAppStorage() {
        val sources = File("src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val offenders = sources.filter { callsExternalStorage(it.readText()) }.map { it.path }
        assertEquals(emptyList<String>(), offenders)
    }

    private fun callsExternalStorage(source: String): Boolean = EXTERNAL_STORAGE_CALLS.any { source.contains(it) }
}
