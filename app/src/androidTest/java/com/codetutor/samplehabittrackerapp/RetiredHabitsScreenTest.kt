package com.codetutor.samplehabittrackerapp

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.codetutor.samplehabittrackerapp.feature.retired.RetiredHabitsScreen
import com.codetutor.samplehabittrackerapp.feature.retired.RetiredHabitsUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Every row of the Retired habits screen-state map, rendered statelessly at twice the font scale and
 * scrolled to before asserting. The configured devices are 1080x1920; there is no smaller profile, so
 * the large font scale stands in for a small screen (plan, Device tiers).
 */
class RetiredHabitsScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun show(state: RetiredHabitsUiState, fontScale: Float = 2f, onBack: () -> Unit = {}, onRetry: () -> Unit = {}) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                RetiredHabitsScreen(state, onBack, onRetry)
            }
        }
    }

    @Test fun emptyStateShowsTheHandoffCopyAtNormalScale() {
        show(RetiredHabitsUiState.Empty, fontScale = 1f)
        compose.onNodeWithText("Retired habits").assertIsDisplayed()
        compose.onNodeWithText("No retired habits").assertIsDisplayed()
        compose.onNodeWithText("Retired habits will remain here for review.").assertIsDisplayed()
        compose.onNodeWithText("Back to Overview").assertIsDisplayed()
    }

    @Test fun emptyStateIsReachableAtTwiceFontScale() {
        show(RetiredHabitsUiState.Empty)
        compose.onNodeWithText("Retired habits").assertIsDisplayed()
        compose.onNodeWithText("No retired habits").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Retired habits will remain here for review.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Back to Overview").performScrollTo().assertIsDisplayed()
    }

    @Test fun emptyStateOffersNoTrackingOrReactivationControls() {
        show(RetiredHabitsUiState.Empty)
        compose.onNodeWithText("Record progress").assertDoesNotExist()
        compose.onNodeWithText("Create habit").assertDoesNotExist()
        compose.onNodeWithText("Reactivate").assertDoesNotExist()
    }

    @Test fun backToOverviewButtonCallsItsHandlerOnce() {
        var calls = 0
        show(RetiredHabitsUiState.Empty, onBack = { calls++ })
        compose.onNodeWithText("Back to Overview").performScrollTo().performClick()
        assertEquals(1, calls)
    }

    @Test fun topBarBackCallsItsHandlerOnce() {
        var calls = 0
        show(RetiredHabitsUiState.Empty, onBack = { calls++ })
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, calls)
    }

    @Test fun retainedListUnavailableNeverClaimsTheListIsEmpty() {
        show(RetiredHabitsUiState.RetainedListUnavailable)
        compose.onNodeWithText("Retired habits").assertIsDisplayed()
        compose.onNodeWithText("Retired habits are saved").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("The list of retired habits is not built yet.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("No retired habits").assertDoesNotExist()
        compose.onNodeWithText("Retired habits will remain here for review.").assertDoesNotExist()
        compose.onNodeWithText("Record progress").assertDoesNotExist()
    }

    @Test fun retainedListUnavailableStillOffersBack() {
        var calls = 0
        show(RetiredHabitsUiState.RetainedListUnavailable, onBack = { calls++ })
        compose.onNodeWithText("Back to Overview").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(2, calls)
    }

    @Test fun loadingIndicatorWaitsBeforeAppearing() {
        compose.mainClock.autoAdvance = false
        show(RetiredHabitsUiState.Loading)
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithContentDescription("Loading retired habits").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithContentDescription("Loading retired habits").assertIsDisplayed()
        compose.onNodeWithText("No retired habits").assertDoesNotExist()
    }

    @Test fun failedReadOffersRetryAndNeverShowsTheEmptyClaim() {
        var calls = 0
        show(RetiredHabitsUiState.ReadError, onRetry = { calls++ })
        compose.onNodeWithText("Could not load retired habits.").assertIsDisplayed()
        compose.onNodeWithText("No retired habits").assertDoesNotExist()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, calls)
    }

    @Test fun failedReadStillOffersTopBarBack() {
        var calls = 0
        show(RetiredHabitsUiState.ReadError, onBack = { calls++ })
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, calls)
    }
}
