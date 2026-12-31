package com.callguard.ui.screens

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.core.PhoneNumber
import com.callguard.ui.AppNav
import com.callguard.ui.OpenRequest
import com.callguard.ui.call.assertReachableInList
import com.callguard.ui.theme.CallGuardTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the Lists screen on the JVM against the real application graph, as [HomeScreenTest] does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class ListsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val store
        get() = CallGuardApp.graph(ApplicationProvider.getApplicationContext<Context>()).settingsStore

    private fun show(onBack: () -> Unit = {}) {
        compose.setContent {
            CallGuardTheme {
                ListsScreen(onBack)
            }
        }
    }

    private fun add(number: String) {
        compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement(number)
        compose.onNodeWithText("Add").performClick()
    }

    @Test
    fun emptyListShowsTheHeaderTheTotalAndNothingHere() {
        var back = false
        show { back = true }

        listOf("Lists", "Allow · 0", "Block · 0", "ALWAYS RING & TEXT THROUGH", "Total 0", "Nothing here").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithText("Allow · 0").assertIsSelected()
        compose.onNodeWithText("Block · 0").performClick()
        compose.onNodeWithText("NEVER RING, NEVER TEXT").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        assertTrue(back)
    }

    @Test
    fun theRoundButtonAtTheBottomRightOpensAddNumber() {
        show()

        val screen = compose.onRoot().getBoundsInRoot()
        val button = compose.onNodeWithContentDescription("Add number")
        button.assertWidthIsAtLeast(56.dp).assertHeightIsAtLeast(56.dp)
        val bounds = button.getBoundsInRoot()
        assertEquals((screen.right - 20.dp).value, bounds.right.value, 1f)
        assertEquals((screen.bottom - 16.dp).value, bounds.bottom.value, 1f)

        button.performClick()

        compose.onNodeWithText("Add Number").assertIsDisplayed()
        compose.onNodeWithText("Number or Sender ID").assertIsDisplayed()
    }

    @Test
    fun addErrorsNameTheProblem() {
        store.allow(PhoneNumber("+919876500001"))
        store.block(PhoneNumber("+919876500002"))
        show()
        compose.onNodeWithContentDescription("Add number").performClick()

        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText("Enter a phone number or sender ID").assertIsDisplayed()

        add("+91 98765 00001")
        compose.onNodeWithText("Already in Allow").assertIsDisplayed()

        compose.onNodeWithText("Block").performClick()
        add("+91 98765 00002")
        compose.onNodeWithText("Already in Block").assertIsDisplayed()
    }

    @Test
    fun addingMovingAndRemovingChangeTheListsAndSayWhatMoved() {
        show()

        compose.onNodeWithContentDescription("Add number").performClick()
        compose.onNodeWithText("Block").performClick()
        add("98765 00003")

        compose.onNodeWithText("Added +91 98765 00003 to Block").assertIsDisplayed()
        compose.onNodeWithText("Block · 1").assertIsSelected()
        compose.onNodeWithText("Total 1").assertIsDisplayed()
        compose.onNodeWithText("Not in contacts").assertIsDisplayed()
        assertEquals(setOf("+919876500003"), store.settings.value.blockList)

        compose.onNodeWithContentDescription("Add number").performClick()
        compose.onNodeWithText("Allow").performClick()
        add("+91 98765 00003")

        compose.onNodeWithText("Moved +91 98765 00003 from Block to Allow").assertIsDisplayed()
        assertEquals(setOf("+919876500003"), store.settings.value.allowList)
        assertTrue(
            store.settings.value.blockList
                .isEmpty(),
        )

        compose.onNodeWithContentDescription("Remove").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        compose.onNodeWithContentDescription("Remove").performClick()

        compose.onNodeWithText("Nothing here").assertIsDisplayed()
        assertTrue(
            store.settings.value.allowList
                .isEmpty(),
        )
    }

    @Test
    fun theTabBarStaysWithGuardSelected() {
        compose.setContent {
            CallGuardTheme {
                AppNav(OpenRequest("lists"))
            }
        }

        compose.onNodeWithText("Lists").assertIsDisplayed()
        compose.onNodeWithText("Guard").assertIsSelected()
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun atTwiceTheTextSizeTheHeaderScrollsAndANumberShowsInFull() {
        RuntimeEnvironment.setFontScale(2f)
        store.allow(PhoneNumber("+919876500004"))
        show()

        val number = hasText("+91 98765 00004")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(number)
        compose.onNode(number).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(number).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse(layouts.single().hasVisualOverflow)
    }

    @Test
    @Config(qualifiers = SHORT)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun onAShortScreenTheHeaderScrollsAndTheFirstAndLastRowShowInFull() = assertShortScreenRows()

    @Test
    @Config(qualifiers = SHORT)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun onAShortScreenAtTwiceTheTextSizeTheFirstAndLastRowShowInFull() {
        RuntimeEnvironment.setFontScale(2f)
        assertShortScreenRows()
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp")
    fun onATallerScreenTheHeaderStaysWhileTheRowsScroll() {
        addTwelve()
        show()
        val total = compose.onNodeWithText("Total 12")
        val top = total.getBoundsInRoot().top

        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("+91 98765 00112"))

        total.assertIsDisplayed()
        assertEquals(top, total.getBoundsInRoot().top)
    }

    private fun addTwelve() {
        (101..112).forEach { store.allow(PhoneNumber("+919876500$it")) }
    }

    private fun assertShortScreenRows() {
        addTwelve()
        compose.setContent {
            CallGuardTheme {
                AppNav(OpenRequest("lists"))
            }
        }

        compose.assertReachableInList(hasText("+91 98765 00112"))
        compose.onNodeWithText("Total 12").assertDoesNotExist()
        compose.assertReachableInList(hasText("+91 98765 00101"))
    }

    private companion object {
        const val SHORT = "w740dp-h360dp-xhdpi"
    }
}
