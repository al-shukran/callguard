package com.callguard

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.callguard.screening.EXTRA_INCOMING_NUMBER
import com.callguard.ui.Routes
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Jetpack Navigation reads explicit deep-link extras from the launch intent of the activity that hosts the
 * NavController. MainActivity is exported, so another app must not open a screen through them, least of all the
 * incoming-call screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class MainActivityDeepLinkTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val number = "+919876501299"
    private val incomingId = navId("${Routes.INCOMING}?number={number}")

    private fun navId(route: String): Int = "android-app://androidx.navigation/$route".hashCode()

    private fun mainIntent(): Intent = Intent().setClassName(app, MainActivity::class.java.name)

    private fun deepLinkIntent(): Intent =
        mainIntent()
            .putExtra(KEY_IDS, intArrayOf(0, incomingId))
            .putExtra(KEY_EXTRAS, Bundle().apply { putString("number", number) })

    private fun assertNoIncomingScreen() {
        compose.waitForIdle()

        compose.onNodeWithText("is calling", substring = true).assertDoesNotExist()
        compose.onNodeWithText("01299", substring = true).assertDoesNotExist()
    }

    private fun assertIncomingScreenNotShown(intent: Intent) {
        ActivityScenario.launch<MainActivity>(intent).use { assertNoIncomingScreen() }
    }

    @Test
    fun deepLinkIdsAndExtrasFromAnotherAppDoNotOpenTheIncomingScreen() {
        val intent =
            mainIntent()
                .putExtra(KEY_IDS, intArrayOf(0, incomingId))
                .putExtra(KEY_EXTRAS, Bundle().apply { putString("number", number) })

        assertIncomingScreenNotShown(intent)
    }

    @Test
    fun deepLinkArgsFromAnotherAppDoNotOpenTheIncomingScreen() {
        val args = arrayListOf(Bundle(), Bundle().apply { putString("number", number) })
        val intent =
            mainIntent()
                .putExtra(KEY_IDS, intArrayOf(0, incomingId))
                .putParcelableArrayListExtra(KEY_ARGS, args)

        assertIncomingScreenNotShown(intent)
    }

    @Test
    fun recreatedActivityDropsTheDeepLinkExtrasToo() {
        // After process death the system hands the new instance its first launch intent again, with a saved state.
        Robolectric.buildActivity(MainActivity::class.java, deepLinkIntent()).setup(Bundle()).use {
            assertNoIncomingScreen()
        }
    }

    @Test
    fun newIntentToTheOpenActivityLosesTheDeepLinkExtras() {
        val newIntent = deepLinkIntent()

        Robolectric.buildActivity(MainActivity::class.java, mainIntent()).setup().use {
            it.newIntent(newIntent)

            assertNoIncomingScreen()
            assertEquals(emptySet<String>(), newIntent.extras?.keySet().orEmpty())
        }
    }

    @Test
    fun navigationRouteUriFromAnotherAppDoesNotOpenTheIncomingScreen() {
        val uri = Uri.parse("android-app://androidx.navigation/${Routes.INCOMING}?number=${Uri.encode(number)}")
        val intent = mainIntent().setAction(Intent.ACTION_VIEW).setData(uri)

        assertIncomingScreenNotShown(intent)
    }

    @Test
    fun plainLaunchDoesNotOpenTheIncomingScreen() {
        assertIncomingScreenNotShown(mainIntent())
    }

    @Test
    fun callerIdCardLaunchThroughTheAliasOpensTheIncomingScreen() {
        val intent = Intent().setClassName(app, MainActivity.INCOMING_ALIAS).putExtra(EXTRA_INCOMING_NUMBER, number)

        ActivityScenario.launch<MainActivity>(intent).use {
            compose.waitForIdle()

            compose.onNodeWithText("is calling", substring = true).assertExists()
            compose.onNodeWithText("01299", substring = true).assertExists()
        }
    }

    @Test
    fun dropNavDeepLinkKeepsTheOtherExtras() {
        val intent =
            Intent()
                .putExtra(KEY_IDS, intArrayOf(0, incomingId))
                .putExtra(KEY_ARGS, arrayListOf(Bundle()))
                .putExtra(KEY_EXTRAS, Bundle())
                .putExtra("android-support-nav:controller:deepLinkIntent", Intent())
                .putExtra(EXTRA_INCOMING_NUMBER, number)

        MainActivity.dropNavDeepLink(intent)

        assertEquals(setOf(EXTRA_INCOMING_NUMBER), intent.extras?.keySet())
    }

    private companion object {
        const val KEY_IDS = "android-support-nav:controller:deepLinkIds"
        const val KEY_ARGS = "android-support-nav:controller:deepLinkArgs"
        const val KEY_EXTRAS = "android-support-nav:controller:deepLinkExtras"
    }
}
