package com.codetutor.samplehabittrackerapp.domain

import com.codetutor.samplehabittrackerapp.domain.model.CurrentStatus
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.model.HabitOverview
import com.codetutor.samplehabittrackerapp.domain.model.LastResult
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import com.codetutor.samplehabittrackerapp.domain.model.OverviewData
import com.codetutor.samplehabittrackerapp.domain.rules.HabitReviewSelection
import com.codetutor.samplehabittrackerapp.domain.rules.HabitReviewSelector
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitReviewSelectorTest {
    private val selector = HabitReviewSelector()
    private val day = LocalDate.parse("2026-10-11")
    private val open = CurrentStatus.InProgress(BigDecimal.TEN, BigDecimal.ZERO, day, day, Instant.parse("2026-10-12T00:00:00Z"))
    private val habit = HabitOverview(1, "Meditation", "minutes", Frequency.DAILY, 0, BigDecimal.TEN, open, 1, 0, false, 0, null)
    private fun data(vararg habits: HabitOverview) = OverviewData(0, habits.toList(), emptyList())

    @Test fun selectsRequestedHabitAndAllowsTrackingOnlyForAnOpenOccurrence() {
        val selection = selector.select(data(habit.copy(habitId = 2), habit), 1) as HabitReviewSelection.NoFinalizedResults
        assertEquals(habit, selection.habit)
        assertTrue(selection.canTrack)
    }

    @Test fun noCurrentOccurrenceCannotBeTracked() {
        val waiting = habit.copy(status = CurrentStatus.NoOccurrenceToday(Instant.parse("2026-10-12T00:00:00Z")))
        assertFalse((selector.select(data(waiting), 1) as HabitReviewSelection.NoFinalizedResults).canTrack)
    }

    @Test fun finalizedResultNeverAppearsAsEmptyHistory() {
        val completed = habit.copy(lastResult = LastResult(OccurrenceResult.MISS, -1))
        assertEquals(HabitReviewSelection.HistoryUnavailable, selector.select(data(completed), 1))
    }

    @Test fun missingOrNonactiveHabitIsUnavailable() {
        assertEquals(HabitReviewSelection.Unavailable, selector.select(data(habit), 2))
    }
}
