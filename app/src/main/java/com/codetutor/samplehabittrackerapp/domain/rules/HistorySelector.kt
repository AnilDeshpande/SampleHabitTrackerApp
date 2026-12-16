package com.codetutor.samplehabittrackerapp.domain.rules

import com.codetutor.samplehabittrackerapp.domain.model.Occurrence
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceStatus

/** Restricts history to the requested habit and uses a deterministic newest-first order. */
class HistorySelector {
    fun select(habitId: Long, occurrences: List<Occurrence>): List<Occurrence> = occurrences
        .filter { it.habitId == habitId && it.status == OccurrenceStatus.FINALIZED }
        .sortedWith(compareByDescending<Occurrence> { it.startInclusiveEpochMillis }.thenByDescending { it.occurrenceId })
}
