package com.codetutor.samplehabittrackerapp

import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.model.SaveProgressResult
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import java.math.BigDecimal
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

object ProgressScenarios {
    private suspend fun create(fx: RepositoryFixture, name: String): Long =
        (fx.repository.createHabit(RawHabitInput(name, "minutes", "10", Frequency.DAILY, 0), Locale.US) as CreateHabitResult.Created).habitId

    suspend fun replacesTotalAndRejectsLateSaveAfterCommittingCatchUp(fx: RepositoryFixture) {
        val id = create(fx, "Meditation")
        val initial = fx.repository.observeProgress(id, null).first()!!
        val occurrenceId = initial.boundOccurrence!!.occurrenceId
        assertEquals(SaveProgressResult.Saved, fx.repository.saveProgress(id, occurrenceId, "8", Locale.US))
        assertEquals(SaveProgressResult.Saved, fx.repository.saveProgress(id, occurrenceId, "2", Locale.US))
        assertEquals(0, BigDecimal("2").compareTo(fx.repository.observeProgress(id, occurrenceId).first()!!.boundOccurrence!!.progress))
        assertEquals(SaveProgressResult.Saved, fx.repository.saveProgress(id, occurrenceId, "0", Locale.US))
        assertEquals(0, BigDecimal.ZERO.compareTo(fx.repository.observeProgress(id, occurrenceId).first()!!.boundOccurrence!!.progress))
        assertTrue(fx.repository.saveProgress(id, occurrenceId, "-1", Locale.US) is SaveProgressResult.Invalid)
        fx.clock.instant = Instant.parse("2026-10-12T00:00:00Z")
        val late = fx.repository.saveProgress(id, occurrenceId, "20", Locale.US) as SaveProgressResult.Late
        assertEquals(occurrenceId, late.occurrence.occurrenceId)
        assertEquals("MISS", late.occurrence.result.toString())
        assertEquals(0, BigDecimal.ZERO.compareTo(late.occurrence.progress))
        assertTrue(late.currentOccurrence!!.occurrenceId != occurrenceId)
        assertEquals(1L, fx.count("SELECT COUNT(*) FROM occurrences WHERE status = 'FINALIZED'"))
        assertEquals(1L, fx.count("SELECT COUNT(*) FROM notification_events WHERE deliveryState = 'PENDING'"))
        assertEquals(0, fx.provider.get().occurrenceDao().replaceProgress(id, occurrenceId, BigDecimal("9")))
        assertEquals(0, BigDecimal.ZERO.compareTo(fx.repository.observeProgress(id, occurrenceId).first()!!.boundOccurrence!!.progress))
    }

    suspend fun acknowledgeIsScopedAndKeepsHistoryAndPoints(fx: RepositoryFixture) {
        val first = create(fx, "Meditation")
        val second = create(fx, "Reading")
        fx.clock.instant = Instant.parse("2026-10-14T10:00:00Z")
        fx.repository.reconcile()
        fx.exec("UPDATE notification_events SET deliveryState = 'RETRYABLE' WHERE eventId = (SELECT MIN(eventId) FROM notification_events WHERE habitId = ?)", first)
        fx.exec("UPDATE notification_events SET deliveryState = 'POSTED' WHERE eventId = (SELECT MAX(eventId) FROM notification_events WHERE habitId = ?)", first)
        fx.exec("INSERT INTO badges (habitId, type, awardedForLocalDate, awardedAtEpochMillis) VALUES (?, 'CONSISTENCY_21', '2026-10-13', ?)", first, fx.clock.instant.toEpochMilli())
        fx.exec("UPDATE app_state SET pointsBalance = 50 WHERE appStateId = 1")
        val before = fx.repository.observeHistory(first).first()!!
        val beforePoints = fx.count("SELECT pointsBalance FROM app_state")
        fx.repository.acknowledgeMisses(first)
        val after = fx.repository.observeHistory(first).first()!!
        assertEquals(before.occurrences.map { it.occurrenceId }, after.occurrences.map { it.occurrenceId })
        assertTrue(after.occurrences.zipWithNext().all { (a, b) -> a.startInclusiveEpochMillis > b.startInclusiveEpochMillis })
        assertEquals(before.occurrences.map { it.result to it.pointsEffect }, after.occurrences.map { it.result to it.pointsEffect })
        assertEquals(before.habit.successStreak, after.habit.successStreak)
        assertTrue(before.habit.badgeEarned)
        assertEquals(before.habit.badgeEarned, after.habit.badgeEarned)
        assertEquals(1L, fx.count("SELECT COUNT(*) FROM badges WHERE habitId = $first"))
        assertEquals(beforePoints, fx.count("SELECT pointsBalance FROM app_state"))
        assertEquals(0L, fx.count("SELECT COUNT(*) FROM occurrences WHERE habitId = $first AND result = 'MISS' AND missAcknowledgedAtEpochMillis IS NULL"))
        assertEquals(3L, fx.count("SELECT COUNT(*) FROM occurrences WHERE habitId = $second AND result = 'MISS' AND missAcknowledgedAtEpochMillis IS NULL"))
        assertEquals(2L, fx.count("SELECT COUNT(*) FROM notification_events WHERE habitId = $first AND deliveryState = 'SUPPRESSED'"))
        assertEquals(1L, fx.count("SELECT COUNT(*) FROM notification_events WHERE habitId = $first AND deliveryState = 'POSTED'"))
        assertEquals(3L, fx.count("SELECT COUNT(*) FROM notification_events WHERE habitId = $second AND deliveryState = 'PENDING'"))
        fx.repository.acknowledgeMisses(first)
        assertEquals(2L, fx.count("SELECT COUNT(*) FROM notification_events WHERE habitId = $first AND deliveryState = 'SUPPRESSED'"))
    }
}
