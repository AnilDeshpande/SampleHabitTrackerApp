@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.codetutor.samplehabittrackerapp

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.codetutor.samplehabittrackerapp.data.local.DatabaseProvider
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import com.codetutor.samplehabittrackerapp.navigation.HabitTrackerNavHost
import com.codetutor.samplehabittrackerapp.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The real graph: Overview -> Retired habits -> Overview, by all three Back paths (plan D5). */
@HiltAndroidTest
class RetiredHabitsNavigationTest {
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    @Inject lateinit var repository: HabitRepository
    @Inject lateinit var scheduler: TestCoroutineScheduler
    @Inject lateinit var databaseProvider: DatabaseProvider

    @After fun tearDown() = databaseProvider.close()

    private fun waitForText(text: String) = compose.waitUntil(15_000) {
        scheduler.runCurrent()
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    /** The controller is created during composition, after onActivity returns, so the block reads it lazily. */
    private fun withGraph(block: (() -> NavHostController) -> Unit) {
        var navController: NavHostController? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    navController = rememberNavController()
                    HabitTrackerNavHost(navController = navController)
                }
            }
            block { checkNotNull(navController) { "the graph has not composed yet" } }
        }
    }

    private fun openRetiredFromEmptyOverview() {
        waitForText("Start your first habit")
        compose.onNodeWithText("Retired habits").performClick()
        waitForText("No retired habits")
        compose.onNodeWithText("Retired habits will remain here for review.").assertIsDisplayed()
    }

    private fun assertOnOverview(navController: () -> NavHostController) {
        waitForText("Start your first habit")
        compose.runOnIdle { assertEquals(Routes.OVERVIEW, navController().currentDestination?.route) }
    }

    @Test fun backToOverviewButtonReturnsToTheEmptyOverview() {
        hilt.inject()
        withGraph { nav ->
            openRetiredFromEmptyOverview()
            compose.runOnIdle { assertEquals(Routes.RETIRED_HABITS, nav().currentDestination?.route) }
            compose.onNodeWithText("Back to Overview").performClick()
            assertOnOverview(nav)
        }
    }

    @Test fun topBarBackReturnsToTheEmptyOverview() {
        hilt.inject()
        withGraph { nav ->
            openRetiredFromEmptyOverview()
            compose.onNodeWithContentDescription("Back").performClick()
            assertOnOverview(nav)
        }
    }

    @Test fun systemBackReturnsToTheEmptyOverview() {
        hilt.inject()
        withGraph { nav ->
            openRetiredFromEmptyOverview()
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            assertOnOverview(nav)
        }
    }

    @Test fun anExpiredPendingRetirementEndsInTheNotBuiltStateAfterEntryCatchUp() {
        hilt.inject()
        runTest(scheduler) {
            val created = repository.createHabit(RawHabitInput("Meditation", "minutes", "10", Frequency.DAILY, 0), Locale.US) as CreateHabitResult.Created
            val deadline = java.time.Instant.parse("2026-01-05T09:00:00Z").toEpochMilli() + 10_000
            databaseProvider.get().openHelper.writableDatabase.execSQL(
                "UPDATE habits SET status = 'PENDING_RETIREMENT', retirementDeadlineEpochMillis = ? WHERE habitId = ?",
                arrayOf<Any>(deadline, created.habitId),
            )
            scheduler.advanceTimeBy(60_000) // the fake clock follows the scheduler; the deadline has passed
        }
        withGraph { nav ->
            // Nothing has reconciled yet, so the habit is still pending and Overview is not empty.
            // Opening the screen requests catch-up. "No retired habits" may show briefly while that catch-up
            // runs (D4, accepted 2026-12-11); this test asserts only the endpoint: the not-built state.
            waitForText("Retired habits")
            compose.onNodeWithText("Retired habits").performClick()
            waitForText("The list of retired habits is not built yet.")
            compose.onNodeWithText("No retired habits").assertDoesNotExist()
            compose.onNodeWithText("Back to Overview").performClick()
            compose.waitUntil(15_000) {
                scheduler.runCurrent()
                compose.runOnIdle { nav().currentDestination?.route == Routes.OVERVIEW }
            }
        }
    }
}
