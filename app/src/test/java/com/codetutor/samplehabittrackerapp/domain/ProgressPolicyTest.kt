package com.codetutor.samplehabittrackerapp.domain

import com.codetutor.samplehabittrackerapp.domain.model.HabitStatus
import com.codetutor.samplehabittrackerapp.domain.model.Occurrence
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceStatus
import com.codetutor.samplehabittrackerapp.domain.rules.ProgressDecision
import com.codetutor.samplehabittrackerapp.domain.rules.ProgressPolicy
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressPolicyTest {
    private val policy = ProgressPolicy()
    private val open = Occurrence(1, 2, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1), "Z", 0, 10,
        BigDecimal.TEN, BigDecimal("8"), OccurrenceStatus.OPEN, 0, null, null, null)
    private fun decide(raw: String) = policy.decide(2, HabitStatus.ACTIVE, open, open, raw, Locale.US)

    @Test fun lowerAndZeroTotalsReplaceInsteadOfAdd() {
        assertEquals(ProgressDecision.Replace(BigDecimal("2")), decide("2"))
        assertEquals(ProgressDecision.Replace(BigDecimal.ZERO), decide("0"))
    }
    @Test fun validatesTheSameDecimalRulesAsTargets() {
        assertEquals(ProgressDecision.Replace(BigDecimal("1.234")), decide("1.234"))
        assertEquals(true, decide("1.2345") is ProgressDecision.Invalid)
        assertEquals(true, decide("-1") is ProgressDecision.Invalid)
    }
    @Test fun exactClosedOccurrenceReturnsItsFinalResultEvenIfAnotherIsCurrent() {
        val closed = open.copy(status = OccurrenceStatus.FINALIZED, result = OccurrenceResult.MISS, resolvedAtEpochMillis = 10)
        val next = open.copy(occurrenceId = 3)
        assertEquals(ProgressDecision.Late(closed), policy.decide(2, HabitStatus.ACTIVE, closed, next, "4", Locale.US))
    }
    @Test fun rejectsOtherHabitsAndNoncurrentOccurrences() {
        assertEquals(ProgressDecision.Unavailable, policy.decide(3, HabitStatus.ACTIVE, open, open, "4", Locale.US))
        assertEquals(ProgressDecision.Unavailable, policy.decide(2, HabitStatus.ACTIVE, open, open.copy(occurrenceId = 3), "4", Locale.US))
    }
}
