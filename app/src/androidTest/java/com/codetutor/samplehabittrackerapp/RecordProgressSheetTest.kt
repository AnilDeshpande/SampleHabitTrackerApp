package com.codetutor.samplehabittrackerapp

import android.view.KeyEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import com.codetutor.samplehabittrackerapp.domain.rules.DecimalError
import com.codetutor.samplehabittrackerapp.feature.progress.ClosedResultUi
import com.codetutor.samplehabittrackerapp.feature.progress.PeriodUi
import com.codetutor.samplehabittrackerapp.feature.progress.ProgressSubmission
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressActions
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressSheet
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressUiState
import com.codetutor.samplehabittrackerapp.ui.theme.SampleHabitTrackerAppTheme
import com.codetutor.samplehabittrackerapp.ui.time.TimeDisplay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Renders every state of the Record progress sheet and its four ways out; behavior is tested on the host. */
@RunWith(AndroidJUnit4::class)
class RecordProgressSheetTest {
    @get:Rule val compose = createComposeRule()

    private val totals = mutableListOf<String>()
    private var saves = 0
    private var currents = 0
    private var dismisses = 0
    private var keeps = 0
    private var discards = 0
    private var retries = 0

    private val actions = RecordProgressActions(
        onTotalChange = { totals += it },
        onSave = { saves++ },
        onRecordForCurrentPeriod = { currents++ },
        onDismiss = { dismisses++ },
        onKeepEditing = { keeps++ },
        onDiscard = { discards++ },
        onRetry = { retries++ },
    )

    private var state by mutableStateOf<RecordProgressUiState>(RecordProgressUiState.Loading)

    private fun show(initial: RecordProgressUiState, fontScale: Float? = null) {
        state = initial
        compose.setContent {
            SampleHabitTrackerAppTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale ?: density.fontScale)) {
                    RecordProgressSheet(state, actions, TimeDisplay(ZoneId.of("UTC"), is24Hour = true))
                }
            }
        }
    }

    private val sunday = PeriodUi(LocalDate.parse("2026-10-11"), LocalDate.parse("2026-10-11"), Instant.parse("2026-10-12T00:00:00Z"))

    private fun open(
        typed: String = "12",
        error: DecimalError? = null,
        submission: ProgressSubmission = ProgressSubmission.Idle,
        dirty: Boolean = false,
        dialog: Boolean = false,
        period: PeriodUi = sunday,
    ) = RecordProgressUiState.Open("Meditation", period, "10", "minutes", typed, error, submission, dirty, dialog)

    private fun closed(currentId: Long?, points: Long, result: OccurrenceResult = OccurrenceResult.MISS) = RecordProgressUiState.Closed(
        period = sunday,
        result = ClosedResultUi("8", "10", "minutes", result, points),
        retained = "12",
        currentOccurrenceId = currentId,
        noOccurrenceToday = currentId == null,
        nextStartsAt = if (currentId == null) Instant.parse("2026-10-14T00:00:00Z") else null,
    )

    /** A real Back key to whichever window has focus: the sheet is its own window, once it has taken focus. */
    private fun pressBack() {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        Thread.sleep(WINDOW_FOCUS_MS)
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
    }

    private companion object {
        const val WINDOW_FOCUS_MS = 1_000L
    }

    private fun shown(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()

    @Test fun s4ShowsThePeriodTargetTotalAndActions() {
        show(open())
        shown("Record progress")
        shown("Meditation · Sun 11 Oct · ends Mon 12 Oct 00:00")
        shown("Target: 10 minutes")
        shown("Period total")
        shown("Replaces total; does not add to it")
        compose.onNodeWithText("Save total").performScrollTo().assertIsEnabled().performClick()
        shown("Close")
        assertEquals(1, saves)
    }

    /** Android 7 focuses a new window's first focusable control; the keyboard must wait until it is asked for. */
    @Test fun openingTheSheetLeavesTheKeyboardClosed() {
        show(open())
        compose.waitForIdle()
        compose.onNodeWithText("Period total").assertIsNotFocused()
    }

    @Test fun aLongerCadenceShowsItsRange() {
        show(open(period = PeriodUi(LocalDate.parse("2026-10-12"), LocalDate.parse("2026-10-18"), Instant.parse("2026-10-19T00:00:00Z"))))
        shown("Meditation · Mon 12 Oct – Sun 18 Oct · ends Mon 19 Oct 00:00")
    }

    @Test fun typingReportsTheRawText() {
        show(open(typed = ""))
        compose.onNodeWithText("Period total").performTextInput("1e3")
        assertEquals(listOf("1e3"), totals)
    }

    @Test fun s27AndTheEmptyTotalStateTheirErrors() {
        show(open(typed = "1e3", error = DecimalError.NOT_A_NUMBER))
        shown("Use a nonnegative decimal")
        state = open(typed = "", error = DecimalError.EMPTY)
        shown("Enter a total")
        state = open(typed = "1234567890", error = DecimalError.TOO_MANY_INTEGER_DIGITS)
        shown("Use at most 9 digits before the decimal separator")
    }

    @Test fun s100DisablesOnlySaveAndS101OffersRetry() {
        show(open(submission = ProgressSubmission.Saving))
        compose.onNodeWithText("Saving…").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Close").performScrollTo().assertIsEnabled()
        state = open(submission = ProgressSubmission.Failed)
        shown("Could not save total. Your input is retained. Nothing was saved.")
        compose.onNodeWithText("Retry").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, saves)
    }

    @Test fun s56ShowsTheFinalResultAndAsksBeforeMovingTheText() {
        show(closed(currentId = 2, points = 1))
        shown("That period has ended")
        shown("Sun 11 Oct · final total 8 / 10 minutes")
        shown("Missed · −1 point")
        shown("Final result cannot change")
        shown("Unsaved total")
        shown("12")
        shown("Still bound to Sun 11 Oct")
        compose.onNodeWithText("Record for current period").performScrollTo().performClick()
        compose.onNodeWithText("Save total").assertDoesNotExist()
        assertEquals(1, currents)
        assertEquals(0, saves)
    }

    @Test fun s61ShowsNothingDueAndTheNextStart() {
        show(closed(currentId = null, points = 0))
        shown("Missed")
        shown("Retained; Sun 11 Oct cannot be changed")
        shown("No occurrence today")
        shown("Next start: Wed 14 Oct")
        shown("Close")
        compose.onNodeWithText("Record for current period").assertDoesNotExist()
    }

    @Test fun aSuccessfulClosedResultAndAPluralMissAreWorded() {
        show(closed(currentId = 2, points = 10, result = OccurrenceResult.SUCCESS))
        shown("Success · +10 points")
        state = closed(currentId = 2, points = 3)
        shown("Missed · −3 points")
    }

    @Test fun theStatesWithoutAnOpenPeriodExplainThemselvesAndClose() {
        show(RecordProgressUiState.NoOpenPeriod(noOccurrenceToday = false, nextStartsAt = Instant.parse("2026-10-12T00:00:00Z")))
        shown("No current occurrence")
        shown("Next start: Mon 12 Oct")
        state = RecordProgressUiState.NotOpenNow(Instant.parse("2026-10-11T00:00:00Z"))
        shown("That period is not open now")
        shown("Next start: Sun 11 Oct")
        state = RecordProgressUiState.Unavailable
        shown("This habit can't be tracked")
        compose.onNodeWithText("Close").performScrollTo().performClick()
        assertEquals(1, dismisses)
    }

    @Test fun readFailureOffersTryAgain() {
        show(RecordProgressUiState.ReadError)
        shown("Could not load this habit")
        compose.onNodeWithText("Try again").performScrollTo().performClick()
        assertEquals(1, retries)
    }

    @Test fun loadingShowsAWaitIndicator() {
        show(RecordProgressUiState.Loading)
        compose.waitUntil(5_000) { runCatching { compose.onNodeWithContentDescription("Loading this habit…").assertIsDisplayed() }.isSuccess }
    }

    @Test fun s52AsksBeforeDiscarding() {
        show(open(dirty = true, dialog = true))
        compose.onNodeWithText("Discard changes?").assertIsDisplayed()
        compose.onNodeWithText("Your unsaved changes will be lost.").assertIsDisplayed()
        compose.onNodeWithText("Keep editing").performClick()
        compose.onNodeWithText("Discard").performClick()
        assertEquals(1, keeps)
        assertEquals(1, discards)
    }

    @Test fun backOnAnUnchangedSheetAsksToLeave() {
        show(open())
        compose.waitForIdle()
        pressBack()
        compose.waitUntil(5_000) { dismisses >= 1 }
    }

    @Test fun backWithUnsavedInputReportsAndKeepsTheSheet() {
        show(open(dirty = true))
        compose.waitForIdle()
        pressBack()
        compose.waitUntil(5_000) { dismisses >= 1 }
        compose.waitForIdle()
        shown("Save total")
    }

    @Test fun swipingDownWithUnsavedInputReportsAndKeepsTheSheet() {
        show(open(dirty = true))
        compose.waitForIdle()
        compose.onNodeWithText("Record progress").performTouchInput { swipeDown(startY = centerY, endY = centerY + 1500f, durationMillis = 150) }
        compose.waitUntil(5_000) { dismisses >= 1 }
        compose.waitForIdle()
        shown("Save total")
    }

    @Test fun swipingDownAnUnchangedSheetAsksToLeave() {
        show(open())
        compose.waitForIdle()
        compose.onNodeWithText("Record progress").performTouchInput { swipeDown(startY = centerY, endY = centerY + 1500f, durationMillis = 150) }
        compose.waitUntil(5_000) { dismisses >= 1 }
        assertTrue(saves == 0)
    }

    @Test fun atTwiceTheFontScaleEveryControlIsStillReachable() {
        show(open(typed = "1e3", error = DecimalError.NOT_A_NUMBER, submission = ProgressSubmission.Failed), fontScale = 2f)
        shown("Period total")
        shown("Use a nonnegative decimal")
        shown("Retry")
        shown("Close")
        state = closed(currentId = 2, points = 1)
        shown("Record for current period")
        shown("Close")
    }
}
