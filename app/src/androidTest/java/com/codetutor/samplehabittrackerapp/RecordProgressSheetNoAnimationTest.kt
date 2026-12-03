@file:OptIn(ExperimentalTestApi::class)

package com.codetutor.samplehabittrackerapp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.codetutor.samplehabittrackerapp.feature.progress.PeriodUi
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressActions
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressSheet
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressUiState
import com.codetutor.samplehabittrackerapp.ui.theme.SampleHabitTrackerAppTheme
import com.codetutor.samplehabittrackerapp.ui.time.TimeDisplay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Found on a device with animations removed: a form that arrives just as the sheet finishes rising was
 * left mostly below the screen edge, with Save unreachable. Each case delivers the form at a different
 * moment around that rise.
 */
@RunWith(AndroidJUnit4::class)
class RecordProgressSheetNoAnimationTest {
    private object NoAnimation : MotionDurationScale {
        override val scaleFactor: Float = 0f
    }

    @get:Rule val compose = createComposeRule(effectContext = NoAnimation)

    private var state by mutableStateOf<RecordProgressUiState>(RecordProgressUiState.Loading)
    private val day = LocalDate.parse("2026-10-11")
    private val open = RecordProgressUiState.Open(
        "Meditation", PeriodUi(day, day, Instant.parse("2026-10-12T00:00:00Z")), "10", "minutes", "12",
    )

    private companion object {
        const val AFTER_THE_RISE_MS = 2_000L
    }

    private fun formArrivesAfterFrames(frames: Int) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SampleHabitTrackerAppTheme {
                RecordProgressSheet(state, RecordProgressActions(), TimeDisplay(ZoneId.of("UTC"), is24Hour = true))
            }
        }
        repeat(frames) { compose.mainClock.advanceTimeByFrame() }
        compose.runOnUiThread { state = open }
        compose.mainClock.autoAdvance = true
        compose.mainClock.advanceTimeBy(AFTER_THE_RISE_MS)
        compose.waitForIdle()
        compose.onNodeWithText("Save total").assertIsDisplayed()
        compose.onNodeWithText("Close").assertIsDisplayed()
    }

    @Test fun afterNoFrame() = formArrivesAfterFrames(0)
    @Test fun afterOneFrame() = formArrivesAfterFrames(1)
    @Test fun afterTwoFrames() = formArrivesAfterFrames(2)
    @Test fun afterThreeFrames() = formArrivesAfterFrames(3)
    @Test fun afterFourFrames() = formArrivesAfterFrames(4)
    @Test fun afterSixFrames() = formArrivesAfterFrames(6)
    @Test fun justBeforeTheLoadingSheetRises() = formArrivesAfterFrames(18)
    @Test fun asTheLoadingSheetStartsToRise() = formArrivesAfterFrames(20)
    @Test fun oneFrameIntoTheLoadingSheetRise() = formArrivesAfterFrames(21)
    @Test fun twoFramesIntoTheLoadingSheetRise() = formArrivesAfterFrames(22)
    @Test fun afterTheLoadingSheetHasRisen() = formArrivesAfterFrames(60)
}
