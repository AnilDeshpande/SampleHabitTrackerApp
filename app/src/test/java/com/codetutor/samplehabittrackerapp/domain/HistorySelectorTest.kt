package com.codetutor.samplehabittrackerapp.domain

import com.codetutor.samplehabittrackerapp.domain.model.Occurrence
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceStatus
import com.codetutor.samplehabittrackerapp.domain.rules.HistorySelector
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HistorySelectorTest {
    private fun row(id: Long, habitId: Long, start: Long, status: OccurrenceStatus) = Occurrence(
        id, habitId, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1), "Z", start, start + 10,
        BigDecimal.TEN, BigDecimal.ZERO, status, 0,
        if (status == OccurrenceStatus.FINALIZED) OccurrenceResult.MISS else null,
        if (status == OccurrenceStatus.FINALIZED) start + 10 else null, null,
    )

    @Test fun selectsOnlyFinalizedRowsForHabitNewestFirstWithStableTieBreak() {
        val rows = listOf(
            row(1, 1, 10, OccurrenceStatus.FINALIZED),
            row(2, 1, 20, OccurrenceStatus.FINALIZED),
            row(3, 2, 30, OccurrenceStatus.FINALIZED),
            row(4, 1, 40, OccurrenceStatus.OPEN),
            row(5, 1, 20, OccurrenceStatus.FINALIZED),
            row(6, 1, 50, OccurrenceStatus.CANCELLED),
        )
        assertEquals(listOf(5L, 2L, 1L), HistorySelector().select(1, rows).map { it.occurrenceId })
    }
}
