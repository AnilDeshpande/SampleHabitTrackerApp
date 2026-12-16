package com.codetutor.samplehabittrackerapp.domain

import com.codetutor.samplehabittrackerapp.domain.model.CurrentStatus
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.model.HabitOverview
import com.codetutor.samplehabittrackerapp.domain.model.LastResult
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import com.codetutor.samplehabittrackerapp.domain.model.HabitHistory
import com.codetutor.samplehabittrackerapp.domain.model.Occurrence
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceStatus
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
    private fun data(habit: HabitOverview = this.habit, rows: List<Occurrence> = emptyList()) = HabitHistory(habit, rows)

    @Test fun selectsRequestedHabitAndAllowsTrackingOnlyForAnOpenOccurrence() {
        val selection = selector.select(data(habit)) as HabitReviewSelection.NoFinalizedResults
        assertEquals(habit, selection.habit)
        assertTrue(selection.canTrack)
    }

    @Test fun noCurrentOccurrenceCannotBeTracked() {
        val waiting = habit.copy(status = CurrentStatus.NoOccurrenceToday(Instant.parse("2026-10-12T00:00:00Z")))
        assertFalse((selector.select(data(waiting)) as HabitReviewSelection.NoFinalizedResults).canTrack)
    }

    @Test fun finalizedResultReturnsTheActualHistory() {
        val result = Occurrence(1, 1, day, day, "Z", 0, 10, BigDecimal.TEN, BigDecimal.ZERO,
            OccurrenceStatus.FINALIZED, -1, OccurrenceResult.MISS, 10, null)
        val completed = habit.copy(lastResult = LastResult(OccurrenceResult.MISS, -1))
        val selected = selector.select(data(completed, listOf(result))) as HabitReviewSelection.History
        assertEquals(completed, selected.habit)
        assertEquals(listOf(result), selected.occurrences)
        assertTrue(selected.canTrack)
    }

    @Test fun missingOrNonactiveHabitIsUnavailable() {
        assertEquals(HabitReviewSelection.Unavailable, selector.select(null))
    }

}
