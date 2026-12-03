package com.codetutor.samplehabittrackerapp

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.codetutor.samplehabittrackerapp.feature.overview.TotalSavedFeedback
import com.codetutor.samplehabittrackerapp.navigation.OverviewResult
import com.codetutor.samplehabittrackerapp.navigation.Routes
import com.codetutor.samplehabittrackerapp.navigation.returnToOverview
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The return contract of Record progress (S5, S54, S114, S115) on the real navigation library and the
 * production return function, with stub screens; and the "Total saved" confirmation on Overview.
 */
@RunWith(AndroidJUnit4::class)
class RecordProgressReturnTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var nav: NavHostController
    private val argument = listOf(navArgument(Routes.ARG_HABIT_ID) { type = NavType.LongType })

    private fun showGraph() {
        compose.setContent {
            nav = rememberNavController()
            NavHost(nav, startDestination = Routes.OVERVIEW) {
                composable(Routes.OVERVIEW) { Text("overview") }
                composable(Routes.HABIT_REVIEW, argument) { Text("review") }
                dialog(Routes.RECORD_PROGRESS, argument) { Text("record") }
            }
        }
        compose.waitForIdle()
    }

    private fun route() = nav.currentBackStackEntry?.destination?.route
    private fun totalSaved() = nav.getBackStackEntry(Routes.OVERVIEW).savedStateHandle.get<Boolean>(OverviewResult.KEY_TOTAL_SAVED)

    @Test fun aSaveEnteredFromReviewReturnsToOverviewWithItsResult() {
        showGraph()
        compose.runOnIdle { nav.navigate(Routes.habitReview(1)) }
        compose.runOnIdle { nav.navigate(Routes.recordProgress(1)) }
        compose.runOnIdle {
            val record = nav.currentBackStackEntry!!
            nav.returnToOverview(from = record) { set(OverviewResult.KEY_TOTAL_SAVED, true) }
        }
        compose.runOnIdle {
            assertEquals(Routes.OVERVIEW, route())
            assertEquals(true, totalSaved())
        }
    }

    @Test fun aRepeatedReturnFromADepartedDestinationDoesNothing() {
        showGraph()
        compose.runOnIdle { nav.navigate(Routes.recordProgress(1)) }
        compose.runOnIdle {
            val record = nav.currentBackStackEntry!!
            nav.returnToOverview(from = record)
            nav.returnToOverview(from = record) { set(OverviewResult.KEY_TOTAL_SAVED, true) }
        }
        compose.runOnIdle {
            assertEquals(Routes.OVERVIEW, route())
            assertEquals("closing without a save reports nothing", null, totalSaved())
        }
        compose.onNodeWithText("overview").assertIsDisplayed()
    }

    @Test fun totalSavedIsShownAndConsumed() {
        val results = SavedStateHandle()
        compose.setContent {
            val snackbar = remember { SnackbarHostState() }
            SnackbarHost(snackbar)
            TotalSavedFeedback(results, snackbar)
        }
        compose.runOnIdle { results[OverviewResult.KEY_TOTAL_SAVED] = true }
        compose.onNodeWithText("Total saved").assertIsDisplayed()
        compose.runOnIdle { assertEquals(false, results.get<Boolean>(OverviewResult.KEY_TOTAL_SAVED)) }
    }
}
