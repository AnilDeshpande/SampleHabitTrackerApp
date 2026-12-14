package com.codetutor.samplehabittrackerapp.domain.repository

import com.codetutor.samplehabittrackerapp.domain.model.OverviewData
import com.codetutor.samplehabittrackerapp.domain.model.ProgressReadModel
import com.codetutor.samplehabittrackerapp.domain.model.HabitHistory
import com.codetutor.samplehabittrackerapp.domain.model.SaveProgressResult
import com.codetutor.samplehabittrackerapp.domain.rules.HabitInputErrors
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import com.codetutor.samplehabittrackerapp.domain.rules.HabitReviewSelection
import com.codetutor.samplehabittrackerapp.domain.rules.HabitReviewSelector
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What one catch-up changed. */
data class ReconcileSummary(
    val plannedCount: Int,
    val finalizedCount: Int,
    val missCount: Int,
    val retiredCount: Int,
) {
    val changedAnything: Boolean get() = plannedCount + finalizedCount + retiredCount > 0
}

sealed interface CreateHabitResult {
    data class Created(val habitId: Long, val firstStartLocalDate: LocalDate) : CreateHabitResult

    /** Nothing was saved; every invalid field is reported so the form can show them all. */
    data class InvalidInput(val errors: HabitInputErrors) : CreateHabitResult

    /** An active or pending-retirement habit already has this name, ignoring case. */
    data object DuplicateName : CreateHabitResult
}

/**
 * Durable product truth. Every period-sensitive command runs in one transaction that acquires the
 * database gate, captures one time snapshot, and catches up all habits before its own write. An
 * ordinary failure surfaces as an exception and leaves nothing partially saved.
 */
interface HabitRepository {
    /** Re-emits after every committed change. Fails if the local database cannot be read. */
    fun observeOverview(): Flow<OverviewData>

    /** Review uses the same transactionally consistent, invalidation-aware snapshot as Overview. */
    fun observeHabitReview(habitId: Long): Flow<HabitReviewSelection> =
        observeOverview().map { HabitReviewSelector().select(it, habitId) }.distinctUntilChanged()

    fun observeProgress(habitId: Long, occurrenceId: Long?): Flow<ProgressReadModel?>
    fun observeHistory(habitId: Long): Flow<HabitHistory?>
    suspend fun saveProgress(habitId: Long, occurrenceId: Long, rawText: String, locale: Locale): SaveProgressResult
    suspend fun acknowledgeMisses(habitId: Long)

    suspend fun reconcile(): ReconcileSummary

    /**
     * Emits after a tracking command commits something that can move the next boundary (for example a
     * created habit with its first period), so the foreground ticker can re-arm. Never emits for a
     * rolled-back or rejected command.
     */
    val boundaryChanges: Flow<Unit>

    suspend fun createHabit(raw: RawHabitInput, locale: Locale): CreateHabitResult

    /** When the next catch-up matters: a period end, a retirement deadline, or a period start. */
    suspend fun nextBoundary(): Instant?
}
