package com.codetutor.samplehabittrackerapp

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.codetutor.samplehabittrackerapp.feature.retirement.RetireHabitDialog
import com.codetutor.samplehabittrackerapp.feature.retirement.RetirementState
import com.codetutor.samplehabittrackerapp.ui.theme.SampleHabitTrackerAppTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RetirementDialogLayoutTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val longName = "Morning mindfulness and breathing practice at home"

    private data class Case(
        val name: String,
        val landscape: Boolean,
        val failed: Boolean,
        val captureAs: String? = null,
    )

    private fun shell(command: String): String = instrumentation.uiAutomation.executeShellCommand(command).use { fd ->
        java.io.FileInputStream(fd.fileDescriptor).readBytes().toString(Charsets.UTF_8)
    }

    private fun runOrientation(landscape: Boolean, cases: List<Case>) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            var ready = false
            var configuration = ""
            for (attempt in 0 until 80) {
                scenario.onActivity { activity ->
                    val config = activity.resources.configuration
                    ready = config.fontScale == 2f &&
                        (config.orientation == Configuration.ORIENTATION_LANDSCAPE) == landscape
                    configuration = "fontScale=${config.fontScale}, orientation=${config.orientation}, ${config.screenWidthDp}x${config.screenHeightDp}dp"
                }
                if (ready) break
                Thread.sleep(250)
            }
            assertTrue("Device did not reach requested 200% layout: $configuration", ready)
            Thread.sleep(1500)
            cases.forEach { runCase(scenario, it) }
        }
    }

    private fun runCase(scenario: ActivityScenario<ComponentActivity>, case: Case) {
        scenario.onActivity { activity ->
            activity.setContent {
                SampleHabitTrackerAppTheme {
                    key(case.name, case.failed) {
                        androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
                            RetireHabitDialog(RetirementState.Confirm(case.name, failed = case.failed), {}, {}, {})
                        }
                    }
                }
            }
        }
        compose.waitForIdle()

        val cancel = compose.onNode(androidx.compose.ui.test.hasText("Cancel") and hasClickAction())
        val retire = compose.onNode(androidx.compose.ui.test.hasText("Retire") and hasClickAction())
        cancel.assertIsDisplayed()
        retire.assertIsDisplayed()
        var density = 1f
        scenario.onActivity { density = it.resources.displayMetrics.density }
        val cancelBounds = cancel.fetchSemanticsNode().boundsInRoot
        val retireBounds = retire.fetchSemanticsNode().boundsInRoot
        assertTrue("Cancel must be at least 48dp tall: ${cancelBounds.height / density}", cancelBounds.height / density >= 48f)
        assertTrue("Retire must be at least 48dp tall: ${retireBounds.height / density}", retireBounds.height / density >= 48f)

        val title = compose.onNodeWithText("Retire ${case.name}?")
        assertTrue("Retirement title is not displayed for $case", runCatching { title.assertIsDisplayed() }.isSuccess)
        if (case.landscape && case.name == longName) {
            val scroll = compose.onNode(hasScrollAction())
            scroll.performScrollToNode(androidx.compose.ui.test.hasText("Tracking stops. You have 10 seconds to undo; history and points remain."))
            compose.waitForIdle()
            compose.onNodeWithText("Tracking stops. You have 10 seconds to undo; history and points remain.").assertIsDisplayed()
            cancel.assertIsDisplayed()
            retire.assertIsDisplayed()
            assertEquals(cancelBounds.top, cancel.fetchSemanticsNode().boundsInRoot.top, 1f)
            assertEquals(retireBounds.top, retire.fetchSemanticsNode().boundsInRoot.top, 1f)
        }
        if (case.captureAs == "S77-portrait-200-long-failure") {
            compose.onNode(hasScrollAction()).performScrollToNode(androidx.compose.ui.test.hasText("Retirement could not be completed. Try again."))
            compose.onNodeWithText("Retirement could not be completed. Try again.").assertIsDisplayed()
            cancel.assertIsDisplayed()
            retire.assertIsDisplayed()
        }
        val screenshot = instrumentation.uiAutomation.takeScreenshot()
        val minBottomInset = 24f * density
        assertTrue(
            "Retire must fit above the display bottom: bounds=$retireBounds screenHeight=${screenshot.height}",
            retireBounds.bottom <= screenshot.height - minBottomInset,
        )
        if (case.captureAs != null) saveScreenshot(case.captureAs, screenshot)
        cancel.performClick()
        retire.performClick()
    }

    private fun saveScreenshot(name: String, bitmap: Bitmap) {
        val output = File(instrumentation.targetContext.getExternalFilesDir(null), "address-pr14-01")
        output.mkdirs()
        File(output, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("Retirement dialog screenshot: ${File(output, "$name.png").absolutePath}")
    }

    @Test fun actionsStayVisibleAndContentScrollsAt200PercentInBothOrientations() {
        val originalFontScale = shell("settings get system font_scale").trim().ifEmpty { "1.0" }
        File(instrumentation.targetContext.getExternalFilesDir(null), "address-pr14-01").deleteRecursively()
        shell("settings put system font_scale 2.0")
        try {
            runOrientation(
                landscape = false,
                cases = listOf(
                    Case("Meditation", landscape = false, failed = false),
                    Case(longName, landscape = false, failed = false),
                    Case("Meditation", landscape = false, failed = true),
                    Case(longName, landscape = false, failed = true, captureAs = "S77-portrait-200-long-failure"),
                ),
            )
            runOrientation(
                landscape = true,
                cases = listOf(
                    Case("Meditation", landscape = true, failed = false),
                    Case(longName, landscape = true, failed = false, captureAs = "S77-landscape-200-long"),
                    Case("Meditation", landscape = true, failed = true),
                    Case(longName, landscape = true, failed = true),
                ),
            )
        } finally {
            shell("settings put system font_scale $originalFontScale")
        }
    }
}
