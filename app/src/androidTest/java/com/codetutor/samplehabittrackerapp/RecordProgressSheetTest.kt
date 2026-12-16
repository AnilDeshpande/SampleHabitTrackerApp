package com.codetutor.samplehabittrackerapp

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.codetutor.samplehabittrackerapp.domain.model.*
import com.codetutor.samplehabittrackerapp.feature.progress.*
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RecordProgressSheetTest {
    @get:Rule val compose = createComposeRule()
    private val date = LocalDate.of(2026, 10, 11)
    private val occurrence = Occurrence(1, 1, date, date, "Z", 0, 86400000, BigDecimal.TEN, BigDecimal.ZERO, OccurrenceStatus.OPEN, 0, null, null, null)
    private val habit = HabitOverview(1, "Meditation", "minutes", Frequency.DAILY, 0, BigDecimal.TEN,
        CurrentStatus.InProgress(BigDecimal.TEN, BigDecimal.ZERO, date, date, Instant.ofEpochMilli(86400000)), 1, 0, false, 0, null)
    private val data = ProgressReadModel(habit, occurrence, occurrence)
    private fun open(invalid: Boolean = false, saving: Boolean = false, failed: Boolean = false, discard: Boolean = false) =
        ProgressUiState.Open(data, occurrence, if (invalid) "1e3" else "0", invalid, invalid, saving, failed, discard)
    private fun show(state: ProgressUiState, save: () -> Unit = {}, close: () -> Unit = {}, retry: () -> Unit = {}, rebind: () -> Unit = {}, discard: () -> Unit = {}) {
        compose.setContent { RecordProgressSheet(state, {}, save, close, retry, rebind, {}, discard) }
    }
    @Test fun openShowsPeriodAndSave() {
        var saved = false; show(open(), save = { saved = true })
        compose.onNodeWithText("Record progress").assertIsDisplayed()
        compose.onNodeWithText("Replaces total; does not add to it").assertIsDisplayed()
        compose.onNodeWithText("Save total").performScrollTo().performClick()
        assertTrue(saved)
    }
    @Test fun invalidAndFailureShowTheirMessages() {
        show(open(invalid = true, failed = true))
        compose.onNodeWithText("Use a nonnegative decimal").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Could not save total").assertIsDisplayed()
        compose.onNodeWithText("Retry").performScrollTo().assertIsDisplayed()
    }
    @Test fun savingDisablesSave() {
        show(open(saving = true))
        compose.onNodeWithText("Saving…").performScrollTo().assertIsNotEnabled()
    }
    @Test fun discardConfirmationUsesExplicitAction() {
        var discarded = false; show(open(discard = true), discard = { discarded = true })
        compose.onNodeWithText("Discard changes?").assertIsDisplayed()
        compose.onNodeWithText("Discard").performClick(); assertTrue(discarded)
    }
    @Test fun lateResultRetainsInputAndOffersRebind() {
        val closed = occurrence.copy(status = OccurrenceStatus.FINALIZED, result = OccurrenceResult.MISS, resolvedAtEpochMillis = 86400000)
        var rebound = false; show(ProgressUiState.Late(data.copy(boundOccurrence = closed), closed, "12", false), rebind = { rebound = true })
        compose.onNodeWithText("That period has ended").assertIsDisplayed()
        compose.onNodeWithText("12").assertIsDisplayed()
        compose.onNodeWithText("Record for current period").performScrollTo().performClick(); assertTrue(rebound)
    }
    @Test fun readErrorOffersRetry() {
        var retried = false; show(ProgressUiState.ReadError, retry = { retried = true })
        compose.onNodeWithText("Could not load this habit").assertIsDisplayed()
        compose.onNodeWithText("Retry").performClick(); assertTrue(retried)
    }
    @Test fun lateCustomDayShowsNextDateAndCloses() {
        val closed = occurrence.copy(status = OccurrenceStatus.FINALIZED, result = OccurrenceResult.MISS, resolvedAtEpochMillis = 86400000)
        val waiting = habit.copy(frequency = Frequency.CUSTOM, status = CurrentStatus.NoOccurrenceToday(Instant.parse("2026-10-12T00:00:00Z")))
        var closedSheet = false
        show(ProgressUiState.Late(ProgressReadModel(waiting, closed, null), closed, "5", false), close = { closedSheet = true })
        compose.onNodeWithText("No occurrence today").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Record for current period").assertDoesNotExist()
        compose.onNodeWithText("Close").performScrollTo().performClick(); assertTrue(closedSheet)
    }
    @Test fun largeTextCanScrollToSave() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                RecordProgressSheet(open(), {}, {}, {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Save total").performScrollTo().assertIsDisplayed()
    }

    @Test fun loadingToOpenSettlesWithSaveReachable() {
        val state = mutableStateOf<ProgressUiState>(ProgressUiState.Loading)
        compose.setContent { RecordProgressSheet(state.value, {}, {}, {}, {}, {}, {}, {}) }
        compose.runOnIdle { state.value = open() }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("Save total")).fetchSemanticsNodes().isNotEmpty() }
        // The content exists before the delayed sheet expansion finishes.
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        compose.onNodeWithText("Save total").performScrollTo().assertIsDisplayed()
    }

    @Test fun swipeDownRequestsClose() {
        var requested = false
        show(open(invalid = true), close = { requested = true })
        compose.onNodeWithContentDescription("Drag handle").performTouchInput {
            swipe(start = center, end = Offset(center.x, center.y + 600f), durationMillis = 250)
        }
        compose.waitUntil(3_000) { requested }
        assertTrue(requested)
    }
    @Test fun outsideTapRequestsClose() {
        var requested = false
        show(open(invalid = true), close = { requested = true })
        compose.onNodeWithText("Save total").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Close sheet").performTouchInput {
            click(Offset(center.x, height * 0.1f))
        }
        compose.waitUntil(3_000) { requested }
        assertTrue(requested)
    }

}
