package com.codetutor.samplehabittrackerapp.domain.rules

import com.codetutor.samplehabittrackerapp.domain.model.HabitStatus
import com.codetutor.samplehabittrackerapp.domain.model.Occurrence
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceStatus
import java.math.BigDecimal
import java.util.Locale

sealed interface ProgressDecision {
    data class Replace(val total: BigDecimal) : ProgressDecision
    data class Late(val occurrence: Occurrence) : ProgressDecision
    data object NoCurrentOccurrence : ProgressDecision
    data class Invalid(val error: DecimalError) : ProgressDecision
    data object Unavailable : ProgressDecision
}

/** Called after catch-up with the immutable occurrence identity admitted by the command runner. */
class ProgressPolicy(private val validator: HabitInputValidator = HabitInputValidator()) {
    fun decide(
        habitId: Long,
        status: HabitStatus?,
        requested: Occurrence?,
        current: Occurrence?,
        rawText: String,
        locale: Locale,
    ): ProgressDecision {
        if (status != HabitStatus.ACTIVE) return ProgressDecision.Unavailable
        if (requested == null || requested.habitId != habitId) return ProgressDecision.Unavailable
        if (requested.status == OccurrenceStatus.FINALIZED) return ProgressDecision.Late(requested)
        if (current == null) return ProgressDecision.NoCurrentOccurrence
        if (requested.status != OccurrenceStatus.OPEN || requested.occurrenceId != current.occurrenceId || current.habitId != habitId) {
            return ProgressDecision.Unavailable
        }
        return when (val value = validator.validateProgress(rawText, locale)) {
            is FieldResult.Valid -> ProgressDecision.Replace(value.value)
            is FieldResult.Invalid -> ProgressDecision.Invalid(value.error)
        }
    }
}
