package com.codetutor.samplehabittrackerapp.data.local

import com.codetutor.samplehabittrackerapp.data.local.entity.HabitEntity
import com.codetutor.samplehabittrackerapp.data.local.entity.OccurrenceEntity
import com.codetutor.samplehabittrackerapp.domain.model.Habit
import com.codetutor.samplehabittrackerapp.domain.model.Occurrence
import com.codetutor.samplehabittrackerapp.domain.model.RetiredHabit

fun HabitEntity.toDomain() = Habit(
    habitId = habitId,
    name = name,
    nameKey = nameKey,
    unit = unit,
    frequency = frequency,
    selectedWeekdays = selectedWeekdays,
    creationLocalDate = creationLocalDate,
    currentTarget = currentTarget,
    status = status,
    plannedThroughLocalDate = plannedThroughLocalDate,
    retirementDeadlineEpochMillis = retirementDeadlineEpochMillis,
    retiredAtEpochMillis = retiredAtEpochMillis,
)

fun OccurrenceEntity.toDomain() = Occurrence(
    occurrenceId = occurrenceId,
    habitId = habitId,
    startLocalDate = startLocalDate,
    endLocalDate = endLocalDate,
    boundaryZoneId = boundaryZoneId,
    startInclusiveEpochMillis = startInclusiveEpochMillis,
    endExclusiveEpochMillis = endExclusiveEpochMillis,
    effectiveTarget = effectiveTarget,
    progress = progress,
    status = status,
    pointsEffect = pointsEffect,
    result = result,
    resolvedAtEpochMillis = resolvedAtEpochMillis,
    missAcknowledgedAtEpochMillis = missAcknowledgedAtEpochMillis,
)

/** A RETIRED row always has a retirement time (the schema guard enforces it); a missing one is corruption, not an empty value. */
fun HabitEntity.toRetiredHabit() = RetiredHabit(
    habitId = habitId,
    name = name,
    frequency = frequency,
    retiredAtEpochMillis = checkNotNull(retiredAtEpochMillis) { "Retired habit $habitId has no retirement time" },
)
