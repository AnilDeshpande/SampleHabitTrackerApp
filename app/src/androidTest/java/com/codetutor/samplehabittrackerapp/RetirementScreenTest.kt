package com.codetutor.samplehabittrackerapp

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.feature.overview.*
import com.codetutor.samplehabittrackerapp.feature.retirement.*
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

@RunWith(AndroidJUnit4::class)
class RetirementScreenTest {
    @get:Rule val compose = createComposeRule()
    private val card = HabitCardUi(7, "Meditation", "minutes", Frequency.DAILY, 0, "10", HabitStatusUi.InProgress("0", "10", false, LocalDate.parse("2026-10-11"), LocalDate.parse("2026-10-11"), Instant.parse("2026-10-12T00:00:00Z")), 1, 0, false, 0, null)
    private fun overview(state: OverviewUiState, fontScale: Float = 1f, onRetire: (Long) -> Unit = {}, onUndo: (Long) -> Unit = {}) {
        compose.setContent {
            SampleHabitTrackerAppTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    OverviewScreen(state, SnackbarHostState(), {}, {}, {}, {}, {}, timeDisplay = TimeDisplay(ZoneId.of("UTC"), true), onRetireHabit = onRetire, onUndoRetirement = onUndo)
                }
            }
        }
    }
    @Test fun activeCardActionWrapsAtLargeFontAndNamesHabit() {
        var target = 0L
        overview(OverviewUiState.Content(0, listOf(card), emptyList()), 2f, onRetire = { target = it })
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Retire Meditation"))
        val review = compose.onNodeWithContentDescription("Review Meditation").fetchSemanticsNode().boundsInRoot
        val retire = compose.onNodeWithContentDescription("Retire Meditation").fetchSemanticsNode().boundsInRoot
        assertTrue("review and retire occupy separate rows", review.bottom <= retire.top)
        compose.onNodeWithContentDescription("Retire Meditation").assertIsDisplayed().performClick()
        assertEquals(7L, target)
    }
    @Test fun pendingShowsCountdownAndRetryableUndoFailure() {
        var target = 0L
        overview(OverviewUiState.Content(10, emptyList(), listOf(PendingRetirementUi(7, "Meditation", secondsRemaining = 8, undoFailed = true))), onUndo = { target = it })
        compose.onNodeWithText("Undo available: 8 seconds").assertIsDisplayed()
        compose.onNodeWithText("Undo could not be completed. Try again.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Undo retirement of Meditation").performClick()
        assertEquals(7L, target)
    }
    @Test fun pendingReflowsAtLargeFont() {
        overview(OverviewUiState.Content(10, emptyList(), listOf(PendingRetirementUi(7, "Meditation", secondsRemaining = 1))), 2f)
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Undo retirement of Meditation"))
        compose.onNodeWithText("Undo available: 1 second").assertIsDisplayed()
        compose.onNodeWithContentDescription("Undo retirement of Meditation").assertIsDisplayed()
    }
    @Test fun retiredEmptyUsesRetainedHistoryCopy() {
        overview(OverviewUiState.Content(0, emptyList(), emptyList(), hasRetiredHabits = true))
        compose.onNodeWithText("No active habits").assertIsDisplayed()
        compose.onNodeWithText("Retired history is still available.").assertIsDisplayed()
    }
    @Test fun dialogRendersConfirmationAndFailureWithRetry() {
        var confirms = 0; var cancels = 0
        compose.setContent { SampleHabitTrackerAppTheme { RetireHabitDialog(RetirementState.Confirm("Meditation", failed = true), { cancels++ }, {}, { confirms++ }) } }
        compose.onNodeWithText("Retire Meditation?").assertIsDisplayed()
        compose.onNodeWithText("Tracking stops. You have 10 seconds to undo; history and points remain.").assertIsDisplayed()
        compose.onNodeWithText("Retirement could not be completed. Try again.").assertIsDisplayed()
        compose.onNodeWithText("Retire").performClick(); compose.onNodeWithText("Cancel").performClick()
        assertEquals(1, confirms); assertEquals(1, cancels)
    }
    @Test fun dialogReadFailureOffersRetryAndCancel() {
        var retries = 0; var cancels = 0
        compose.setContent { SampleHabitTrackerAppTheme { RetireHabitDialog(RetirementState.ReadError, { cancels++ }, { retries++ }, {}) } }
        compose.onNodeWithText("Try again to load your saved habits.").assertIsDisplayed()
        compose.onNodeWithText("Retry").performClick(); compose.onNodeWithText("Cancel").performClick()
        assertEquals(1, retries); assertEquals(1, cancels)
    }
}
