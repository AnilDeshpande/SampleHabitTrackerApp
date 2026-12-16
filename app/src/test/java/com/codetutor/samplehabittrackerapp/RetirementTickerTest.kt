@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.codetutor.samplehabittrackerapp

import androidx.test.core.app.ApplicationProvider
import com.codetutor.samplehabittrackerapp.core.time.BoundaryTicker
import com.codetutor.samplehabittrackerapp.core.time.TimeChangeSource
import com.codetutor.samplehabittrackerapp.core.work.TrackingCatchUp
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import java.util.Locale
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RetirementTickerTest {
    @Test fun confirmationRearmsTickerAndExpiryRetires() = runBlocking {
        val scope = TestScope()
        val clock = FakeClock(scope.testScheduler)
        val fx = RepositoryFixture(ApplicationProvider.getApplicationContext(), repositoryClock = clock)
        try {
            val id = (fx.repository.createHabit(RawHabitInput("Meditation", "minutes", "10", Frequency.DAILY, 0), Locale.US) as CreateHabitResult.Created).habitId
            val ticker = BoundaryTicker(scope.backgroundScope, clock, fx.repository, TrackingCatchUp(fx.repository), object : TimeChangeSource { override val events = emptyFlow<Unit>() })
            ticker.start()
            scope.runCurrent()
            // Room works on real threads; let its initial boundary query finish before the signal.
            repeat(100) { scope.runCurrent(); Thread.sleep(10) }
            assertTrue(fx.repository.confirmRetirement(id))
            repeat(100) { scope.runCurrent(); Thread.sleep(10) }
            scope.advanceTimeBy(10_001); scope.runCurrent()
            var status = ""
            repeat(200) {
                scope.runCurrent()
                status = fx.strings("SELECT status FROM habits").single()
                if (status == "RETIRED") return@repeat
                Thread.sleep(10)
            }
            assertEquals("RETIRED", status)
            assertEquals(listOf("CANCELLED"), fx.strings("SELECT status FROM occurrences"))
            ticker.stop()
        } finally { fx.close() }
    }
}
