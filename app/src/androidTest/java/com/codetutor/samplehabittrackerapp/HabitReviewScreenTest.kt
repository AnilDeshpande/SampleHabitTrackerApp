package com.codetutor.samplehabittrackerapp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.feature.review.HabitReviewScreen
import com.codetutor.samplehabittrackerapp.feature.review.HabitReviewUiState
import com.codetutor.samplehabittrackerapp.feature.review.ReviewRow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HabitReviewScreenTest {
    @get:Rule val compose = createComposeRule()
    private fun show(state: HabitReviewUiState, retry: () -> Unit = {}, record: () -> Unit = {}) {
        compose.setContent { HabitReviewScreen(state, {}, retry, record) }
    }
    @Test fun emptyReviewShowsProgressAndOpensRecord() {
        var called = false
        show(HabitReviewUiState.Empty("Meditation", Frequency.DAILY, "minutes", "0", "10", 0f, true), record = { called = true })
        compose.onNodeWithText("No finalized periods").assertIsDisplayed()
        compose.onNodeWithText("0 / 10 minutes").assertIsDisplayed()
        compose.onNodeWithContentDescription("Record progress for Meditation").assertIsDisplayed()
        compose.onNodeWithText("Record progress").performClick()
        assertTrue(called)
    }
    @Test fun noOccurrenceOffersNoProgressAction() {
        show(HabitReviewUiState.Empty("Meditation", Frequency.CUSTOM, "minutes", null, null, 0f, false))
        compose.onNodeWithText("No current occurrence").assertIsDisplayed()
        compose.onNodeWithText("Record progress").assertDoesNotExist()
    }
    @Test fun existingHistoryAndAcknowledgementFailureShowRetry() {
        var called = false
        val history = HabitReviewUiState.History("Meditation", Frequency.DAILY, "minutes", 2, 0, "0", "10", 0f, true,
            false, true, listOf(ReviewRow("11 Oct", "0 / 10 minutes", "missed", -1, false)))
        compose.setContent { HabitReviewScreen(history, {}, {}, {}, { called = true }) }
        compose.onNodeWithText("Missed results were not cleared.").assertIsDisplayed()
        compose.onNodeWithText("Retry").performClick()
        assertTrue(called)
        compose.onNodeWithText("No unacknowledged misses").assertDoesNotExist()
        compose.onNodeWithText("11 Oct · 0 / 10 minutes").performScrollTo().assertIsDisplayed()
    }
    @Test fun failedReadOffersRetry() {
        var called = false
        show(HabitReviewUiState.ReadError, retry = { called = true })
        compose.onNodeWithText("Try again").performClick()
        assertTrue(called)
    }
    @Test fun loadingIndicatorWaitsBeforeAppearing() {
        compose.mainClock.autoAdvance = false
        show(HabitReviewUiState.Loading)
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithContentDescription("Loading habit review").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithContentDescription("Loading habit review").assertIsDisplayed()
    }
    @Test fun backActionCallsItsHandler() {
        var called = false
        compose.setContent { HabitReviewScreen(HabitReviewUiState.Unavailable, { called = true }, {}, {}) }
        compose.onNodeWithContentDescription("Back").performClick()
        assertTrue(called)
    }
    @Test fun unavailableHabitDoesNotShowProgress() {
        show(HabitReviewUiState.Unavailable)
        compose.onNodeWithText("This habit is no longer available.").assertIsDisplayed()
        compose.onNodeWithText("Record progress").assertDoesNotExist()
    }
    @Test fun emptyStateRemainsReachableAtTwiceFontScale() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                HabitReviewScreen(HabitReviewUiState.Empty("Meditation", Frequency.DAILY, "minutes", "0", "10", 0f, true), {}, {}, {})
            }
        }
        compose.onNodeWithText("No finalized periods").performScrollTo().assertIsDisplayed()
    }
}
