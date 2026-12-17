@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
package com.codetutor.samplehabittrackerapp

import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import com.codetutor.samplehabittrackerapp.navigation.HabitTrackerNavHost
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@HiltAndroidTest
class RetirementNavigationTest {
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    @Inject lateinit var repository: HabitRepository
    @Inject lateinit var scheduler: TestCoroutineScheduler

    @Test fun cancelAndBackDismissWithoutRetiring() {
        hilt.inject()
        runTest(scheduler) { repository.createHabit(RawHabitInput("Meditation", "minutes", "10", Frequency.DAILY, 0), Locale.US) }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { HabitTrackerNavHost() } }
            compose.waitUntil(15_000) { scheduler.runCurrent(); compose.onAllNodesWithContentDescription("Retire Meditation").fetchSemanticsNodes().isNotEmpty() }
            repeat(2) { index ->
                compose.onNodeWithContentDescription("Retire Meditation").performClick()
                compose.waitUntil(15_000) { scheduler.runCurrent(); compose.onAllNodesWithText("Retire Meditation?").fetchSemanticsNodes().isNotEmpty() }
                if (index == 0) compose.onNodeWithText("Cancel").performClick()
                else InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                compose.waitUntil(15_000) { scheduler.runCurrent(); compose.onAllNodesWithContentDescription("Retire Meditation").fetchSemanticsNodes().isNotEmpty() }
            }
            runTest(scheduler) { assertEquals(1, repository.observeOverview().first().habits.size) }
        }
    }
}
