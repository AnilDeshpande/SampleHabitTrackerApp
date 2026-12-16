package com.codetutor.samplehabittrackerapp.domain.model

import com.codetutor.samplehabittrackerapp.domain.rules.DecimalError

/** A draft is bound to one occurrence, including after that occurrence closes. */
data class ProgressReadModel(
    val habit: HabitOverview,
    val boundOccurrence: Occurrence?,
    val currentOccurrence: Occurrence?,
)

sealed interface SaveProgressResult {
    data object Saved : SaveProgressResult
    data class Late(val occurrence: Occurrence, val currentOccurrence: Occurrence?) : SaveProgressResult
    data object NoCurrentOccurrence : SaveProgressResult
    data class Invalid(val error: DecimalError) : SaveProgressResult
    data object Unavailable : SaveProgressResult
}

/** Finalized results only, in reverse chronological order. */
data class HabitHistory(val habit: HabitOverview, val occurrences: List<Occurrence>)
