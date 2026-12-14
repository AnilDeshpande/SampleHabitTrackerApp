@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.codetutor.samplehabittrackerapp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performScrollTo
import androidx.activity.compose.setContent
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import com.codetutor.samplehabittrackerapp.navigation.HabitTrackerNavHost
import com.codetutor.samplehabittrackerapp.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals

@HiltAndroidTest
class HabitReviewNavigationTest {
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    @Inject lateinit var repository: HabitRepository
    @Inject lateinit var scheduler: TestCoroutineScheduler

    @Test fun selectedHabitOpensAndProgressBackReturnsToOverview() {
        hilt.inject()
        var meditationId = 0L
        runTest(scheduler) {
            val result = repository.createHabit(RawHabitInput("Meditation", "minutes", "10", Frequency.DAILY, 0), Locale.US) as CreateHabitResult.Created
            repository.createHabit(RawHabitInput("Reading", "pages", "5", Frequency.DAILY, 0), Locale.US)
            meditationId = result.habitId
        }
        lateinit var navController: NavHostController
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    navController = rememberNavController()
                    HabitTrackerNavHost(navController = navController)
                }
            }
            compose.waitUntil(15_000) {
                scheduler.runCurrent()
                compose.onAllNodesWithContentDescription("Review Meditation").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("Review Meditation").performClick()
            compose.waitUntil(15_000) {
                scheduler.runCurrent()
                compose.onAllNodesWithText("No finalized periods").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Meditation").assertIsDisplayed()
            compose.onNodeWithText("No finalized periods").assertIsDisplayed()
            compose.onNodeWithText("Record progress").performClick()
            compose.waitUntil(15_000) { scheduler.runCurrent(); compose.onAllNodesWithText("Period total").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Period total").assertIsDisplayed()
            compose.runOnIdle { assertEquals(meditationId, navController.currentBackStackEntry?.arguments?.getLong(Routes.ARG_HABIT_ID)) }
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            compose.onNodeWithText("Overview").assertIsDisplayed()
            compose.onNodeWithContentDescription("Review Meditation").performClick()
            compose.waitUntil(15_000) {
                scheduler.runCurrent()
                compose.onAllNodesWithText("No finalized periods").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Record progress").performClick()
            compose.waitUntil(15_000) { scheduler.runCurrent(); compose.onAllNodesWithText("Close").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Close").performClick()
            compose.runOnIdle { assertEquals(Routes.OVERVIEW, navController.currentDestination?.route) }
        }
    }
    @Test fun saveFromOverviewAndReviewReturnsOneShotFeedback() {
        hilt.inject()
        runTest(scheduler) { repository.createHabit(RawHabitInput("Meditation", "minutes", "10", Frequency.DAILY, 0), Locale.US) }
        lateinit var navController: NavHostController
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> activity.setContent { navController = rememberNavController(); HabitTrackerNavHost(navController = navController) } }
            compose.waitUntil(15_000) { scheduler.runCurrent(); compose.onAllNodesWithContentDescription("Record progress for Meditation").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Record progress for Meditation").performClick()
            compose.waitUntil(15_000) { scheduler.runCurrent(); compose.onAllNodesWithText("Period total").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Period total").performTextReplacement("5")
            compose.onNodeWithText("Save total").performScrollTo().performClick()
            compose.waitUntil(15_000) { scheduler.runCurrent(); compose.onAllNodesWithText("Total saved").fetchSemanticsNodes().isNotEmpty() }
            compose.runOnIdle { assertEquals(Routes.OVERVIEW, navController.currentDestination?.route) }
            compose.onNodeWithContentDescription("Review Meditation").performClick()
            compose.waitUntil(15_000) { scheduler.runCurrent(); compose.onAllNodesWithText("No finalized periods").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Record progress").performClick()
            compose.waitUntil(15_000) { scheduler.runCurrent(); compose.onAllNodesWithText("Period total").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Period total").performTextReplacement("8")
            compose.onNodeWithText("Save total").performScrollTo().performClick()
            compose.waitUntil(15_000) { scheduler.runCurrent(); navController.currentDestination?.route == Routes.OVERVIEW }
            compose.runOnIdle { assertEquals(Routes.OVERVIEW, navController.currentDestination?.route) }
        }
    }

}
