package com.callguard.bridge

import com.callguard.FuzzInputs
import com.callguard.core.PhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeParserTest {
    @Test
    fun callLineSaysVoiceOrVideo() {
        assertFalse(BridgeParser.isVideoCall(listOf("Incoming voice call")))
        assertTrue(BridgeParser.isVideoCall(listOf("Incoming video call")))
    }

    @Test
    fun callCategoryIsACall() {
        assertTrue(BridgeParser.isCall(BridgeParser.CATEGORY_CALL, null, emptyList()))
    }

    @Test
    fun callStyleTemplateIsACallInAnyLanguage() {
        assertTrue(BridgeParser.isCall(null, "android.app.Notification\$CallStyle", listOf("Ablehnen", "Annehmen")))
        assertTrue(BridgeParser.isCall(null, "androidx.core.app.NotificationCompat\$CallStyle", emptyList()))
        assertFalse(BridgeParser.isCall(null, "android.app.Notification\$MessagingStyle", listOf("Antworten")))
    }

    @Test
    fun callStyleActionsMarkACall() {
        assertTrue(BridgeParser.isCall(null, null, listOf("Decline", "Answer")))
    }

    @Test
    fun messageActionsAreNotACall() {
        assertFalse(BridgeParser.isCall("msg", null, listOf("Reply", "Mark as read")))
        assertFalse(BridgeParser.isCall(null, null, listOf("Call back", "Message")))
    }

    @Test
    fun groupCallLineIsAGroupCall() {
        assertTrue(BridgeParser.isGroupCall(listOf(null, "Incoming group voice call")))
        assertTrue(BridgeParser.isGroupCall(listOf("Incoming group video call")))
        assertFalse(BridgeParser.isGroupCall(listOf("Incoming voice call", null)))
    }

    @Test
    fun numberTitleIsNormalizedToE164() {
        assertEquals(PhoneNumber("+919820011223"), BridgeParser.numberIn("+91 98200 11223"))
        assertEquals(PhoneNumber("+919820011223"), BridgeParser.numberIn("98200 11223"))
    }

    @Test
    fun savedContactNameHasNoNumber() {
        assertNull(BridgeParser.numberIn("Priya Sharma"))
        assertNull(BridgeParser.numberIn("Incoming voice call"))
        assertNull(BridgeParser.numberIn(null))
    }

    @Test
    fun numberIsFoundInsideTheTildeTitle() {
        assertEquals(PhoneNumber("+919820011223"), BridgeParser.numberIn("+91 98200 11223 ~ Ramesh"))
    }

    @Test
    fun tildeProfileNameIsExtracted() {
        assertEquals("Ramesh", BridgeParser.profileName("~ Ramesh: Are you free?"))
        assertEquals("Ramesh", BridgeParser.profileName("+91 98200 11223 ~Ramesh"))
        assertEquals("Ramesh", BridgeParser.profileName("~ Ramesh · Incoming voice call"))
    }

    @Test
    fun devanagariProfileNameIsKept() {
        assertEquals("सुनिता", BridgeParser.profileName("~ सुनिता: नमस्ते"))
    }

    @Test
    fun tildeInsideAMessageIsNotAProfileName() {
        assertNull(BridgeParser.profileName("Hi ~ there"))
        assertNull(BridgeParser.profileName("~ 98200 11223"))
        assertNull(BridgeParser.profileName("Priya Sharma"))
        assertNull(BridgeParser.profileName(null))
    }

    @Test(timeout = 10_000)
    fun parsersNeverThrowOnMalformedInput() {
        for (raw in FuzzInputs.random() + FuzzInputs.adversarial) {
            BridgeParser.numberIn(raw)
            BridgeParser.isCall(raw, raw, listOf(raw))
            BridgeParser.isGroupCall(listOf(raw, null))
            BridgeParser.isVideoCall(listOf(raw, null))
            BridgeParser.profileName(raw)?.let { name ->
                assertTrue(name.length <= 40)
                assertTrue(name.any { it.isLetter() })
            }
        }
    }
}
