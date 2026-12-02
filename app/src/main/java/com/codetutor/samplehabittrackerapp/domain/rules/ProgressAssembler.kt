package com.codetutor.samplehabittrackerapp.domain.rules

import com.codetutor.samplehabittrackerapp.core.time.TimeSnapshot
import com.codetutor.samplehabittrackerapp.domain.model.Habit
import com.codetutor.samplehabittrackerapp.domain.model.HabitStatus
import com.codetutor.samplehabittrackerapp.domain.model.Occurrence
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceStatus
import com.codetutor.samplehabittrackerapp.domain.model.ProgressData
import java.time.Instant

/** Derives progress state without rebinding a draft to a later occurrence. */
class ProgressAssembler(private val planner: OccurrencePlanner) {
    fun assemble(habit: Habit?, occurrences: List<Occurrence>, boundId: Long?, snapshot: TimeSnapshot): ProgressData {
        if (habit == null || habit.status != HabitStatus.ACTIVE) return ProgressData.Unavailable
        val rows = occurrences.filter { it.habitId == habit.habitId }
        val now = snapshot.epochMillis
        val current = rows.singleOrNull {
            it.status == OccurrenceStatus.OPEN && now >= it.startInclusiveEpochMillis && now < it.endExclusiveEpochMillis
        }
        val bound = boundId?.let { id -> rows.singleOrNull { it.occurrenceId == id } }
        if (boundId != null && (bound == null || bound.status == OccurrenceStatus.CANCELLED)) return ProgressData.Unavailable

        fun nextStart(): Instant? {
            val futureOpen = rows.filter { it.status == OccurrenceStatus.OPEN && it.startInclusiveEpochMillis > now }
                .minOfOrNull { it.startInclusiveEpochMillis }
            if (futureOpen != null) return Instant.ofEpochMilli(futureOpen)
            return planner.nextOccurrence(
                HabitSchedule(habit.frequency, habit.selectedWeekdays, habit.creationLocalDate),
                PlanningState(habit.plannedThroughLocalDate, rows.maxOfOrNull { it.endExclusiveEpochMillis }),
                snapshot.zone,
            )?.startInstant
        }

        if (bound == null) return current?.let { ProgressData.Open(habit, it) }
            ?: ProgressData.NoOpenPeriod(habit, nextStart())
        if (bound.status == OccurrenceStatus.FINALIZED) {
            return ProgressData.Closed(habit, bound, current, if (current == null) nextStart() else null)
        }
        if (now < bound.startInclusiveEpochMillis) {
            return ProgressData.NotOpenNow(habit, Instant.ofEpochMilli(bound.startInclusiveEpochMillis))
        }
        return if (bound == current) ProgressData.Open(habit, bound) else ProgressData.Unavailable
    }
}
