package com.codetutor.samplehabittrackerapp.data.repository

import androidx.room.withTransaction
import com.codetutor.samplehabittrackerapp.core.time.Clock
import com.codetutor.samplehabittrackerapp.core.time.snapshot
import com.codetutor.samplehabittrackerapp.data.local.DatabaseProvider
import com.codetutor.samplehabittrackerapp.data.local.entity.HabitEntity
import com.codetutor.samplehabittrackerapp.data.local.toDomain
import com.codetutor.samplehabittrackerapp.domain.model.HabitStatus
import com.codetutor.samplehabittrackerapp.domain.model.OverviewData
import com.codetutor.samplehabittrackerapp.domain.model.ProgressData
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceStatus
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.repository.ReconcileSummary
import com.codetutor.samplehabittrackerapp.domain.repository.SaveProgressResult
import com.codetutor.samplehabittrackerapp.domain.rules.BadgeEvaluator
import com.codetutor.samplehabittrackerapp.domain.rules.HabitInputResult
import com.codetutor.samplehabittrackerapp.domain.rules.HabitInputValidator
import com.codetutor.samplehabittrackerapp.domain.rules.HabitSchedule
import com.codetutor.samplehabittrackerapp.domain.rules.OccurrencePlanner
import com.codetutor.samplehabittrackerapp.domain.rules.OverviewAssembler
import com.codetutor.samplehabittrackerapp.domain.rules.PlanningState
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import com.codetutor.samplehabittrackerapp.domain.rules.FieldResult
import com.codetutor.samplehabittrackerapp.domain.rules.ProgressAssembler
import com.codetutor.samplehabittrackerapp.domain.rules.ScoringEngine
import java.time.Instant
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest

/**
 * Room-backed repository. Each command is one transaction: acquire the gate (the first statement),
 * capture one [com.codetutor.samplehabittrackerapp.core.time.TimeSnapshot], catch up every habit,
 * then make the command's own write. Business rejections return a result and still commit the
 * catch-up; an exception rolls the whole transaction back, including the gate increment.
 */
@Singleton
class RoomHabitRepository @Inject constructor(
    private val provider: DatabaseProvider,
    private val clock: Clock,
    private val validator: HabitInputValidator,
    private val planner: OccurrencePlanner,
    private val scoring: ScoringEngine,
    private val badges: BadgeEvaluator,
    private val assembler: OverviewAssembler,
) : HabitRepository {

    private val _boundaryChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val boundaryChanges: Flow<Unit> = _boundaryChanges

    private suspend fun engine() = TrackingEngine(provider.get(), planner, scoring, badges)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeOverview(): Flow<OverviewData> = flow {
        val db = provider.get()
        emitAll(
            db.invalidationTracker
                // reconciliation_lock is watched on purpose: a clock or timezone change can be absorbed by a
                // catch-up that writes only the gate, yet the time-derived status must still be re-read.
                .createFlow("app_state", "habits", "occurrences", "badges", "reconciliation_lock")
                .mapLatest {
                    val rows = db.overviewDao().read()
                    assembler.assemble(
                        pointsBalance = rows.pointsBalance,
                        habits = rows.habits.map { it.toDomain() },
                        occurrences = rows.occurrences.map { it.toDomain() },
                        habitIdsWithBadge = rows.habitIdsWithBadge,
                        snapshot = clock.snapshot(),
                    )
                }
                .distinctUntilChanged(),
        )
    }

    override suspend fun reconcile(): ReconcileSummary {
        val db = provider.get()
        val engine = engine()
        return db.withTransaction {
            db.reconciliationLockDao().acquire()
            engine.reconcile(clock.snapshot())
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeProgress(habitId: Long, boundOccurrenceId: Long?): Flow<ProgressData> = flow {
        val db = provider.get()
        val progressAssembler = ProgressAssembler(planner)
        emitAll(db.invalidationTracker.createFlow("habits", "occurrences", "reconciliation_lock")
            .mapLatest {
                db.withTransaction {
                    val habit = db.habitDao().get(habitId)?.toDomain()
                    val occurrences = db.occurrenceDao().forHabit(habitId).map { it.toDomain() }
                    progressAssembler.assemble(habit, occurrences, boundOccurrenceId, clock.snapshot())
                }
            }.distinctUntilChanged())
    }

    override suspend fun saveProgress(habitId: Long, occurrenceId: Long, raw: String, locale: Locale): SaveProgressResult {
        val db = provider.get()
        val engine = engine()
        val result = db.withTransaction {
            db.reconciliationLockDao().acquire()
            val snapshot = clock.snapshot()
            engine.reconcile(snapshot)
            val habit = db.habitDao().get(habitId)
            val occurrence = db.occurrenceDao().forHabit(habitId).singleOrNull { it.occurrenceId == occurrenceId }
            when {
                habit == null || habit.status != HabitStatus.ACTIVE || occurrence == null || occurrence.status == OccurrenceStatus.CANCELLED -> SaveProgressResult.Unavailable
                occurrence.status == OccurrenceStatus.FINALIZED -> SaveProgressResult.PeriodClosed(occurrence.toDomain())
                snapshot.epochMillis < occurrence.startInclusiveEpochMillis -> SaveProgressResult.NotOpenNow
                snapshot.epochMillis >= occurrence.endExclusiveEpochMillis -> SaveProgressResult.Unavailable
                else -> when (val value = validator.validateProgress(raw, locale)) {
                    is FieldResult.Invalid -> SaveProgressResult.InvalidInput(value.error)
                    is FieldResult.Valid -> {
                        check(db.occurrenceDao().replaceOpenProgress(habitId, occurrenceId, value.value) == 1)
                        SaveProgressResult.Saved
                    }
                }
            }
        }
        _boundaryChanges.tryEmit(Unit)
        return result
    }

    override suspend fun createHabit(raw: RawHabitInput, locale: Locale): CreateHabitResult {
        val db = provider.get()
        val engine = engine()
        val result = db.withTransaction {
            db.reconciliationLockDao().acquire()
            val snapshot = clock.snapshot()
            engine.reconcile(snapshot)

            when (val validation = validator.validateHabit(raw, locale)) {
                is HabitInputResult.Invalid -> CreateHabitResult.InvalidInput(validation.errors)
                is HabitInputResult.Valid -> {
                    val input = validation.input
                    if (db.habitDao().countNonRetiredWithNameKey(input.nameKey) > 0) {
                        CreateHabitResult.DuplicateName
                    } else {
                        val inserted = HabitEntity(
                            name = input.name,
                            nameKey = input.nameKey,
                            unit = input.unit,
                            frequency = input.frequency,
                            selectedWeekdays = input.selectedWeekdays,
                            creationLocalDate = snapshot.localDate,
                            currentTarget = input.target,
                            status = HabitStatus.ACTIVE,
                        )
                        val habit = inserted.copy(habitId = db.habitDao().insert(inserted))
                        // Open the first period now if it has started, so the overview shows it at once.
                        engine.planHabit(habit, snapshot)
                        CreateHabitResult.Created(
                            habitId = habit.habitId,
                            firstStartLocalDate = planner.firstStartDate(
                                HabitSchedule(input.frequency, input.selectedWeekdays, snapshot.localDate),
                            ),
                        )
                    }
                }
            }
        }
        // Only a committed habit changes the next boundary; a rejection or a rollback never reaches here.
        if (result is CreateHabitResult.Created) _boundaryChanges.tryEmit(Unit)
        return result
    }

    override suspend fun nextBoundary(): Instant? {
        val db = provider.get()
        val zone = clock.zone()
        val candidates = mutableListOf<Long>()
        db.occurrenceDao().earliestOpenEndOfActiveHabits()?.let(candidates::add)
        db.habitDao().earliestRetirementDeadline()?.let(candidates::add)
        for (habit in db.habitDao().active()) {
            val state = PlanningState(habit.plannedThroughLocalDate, db.occurrenceDao().latestEndExclusive(habit.habitId))
            planner.nextOccurrence(
                HabitSchedule(habit.frequency, habit.selectedWeekdays, habit.creationLocalDate),
                state,
                zone,
            )?.let { candidates += it.startInstant.toEpochMilli() }
        }
        return candidates.minOrNull()?.let(Instant::ofEpochMilli)
    }
}
