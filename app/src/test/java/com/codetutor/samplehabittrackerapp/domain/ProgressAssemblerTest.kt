package com.codetutor.samplehabittrackerapp.domain

import com.codetutor.samplehabittrackerapp.core.time.TimeSnapshot
import com.codetutor.samplehabittrackerapp.domain.model.*
import com.codetutor.samplehabittrackerapp.domain.rules.OccurrencePlanner
import com.codetutor.samplehabittrackerapp.domain.rules.ProgressAssembler
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class ProgressAssemblerTest {
    private val assembler = ProgressAssembler(OccurrencePlanner())
    private val date = LocalDate.parse("2026-10-12")
    private val habit = Habit(1, "Walk", "walk", "minutes", Frequency.DAILY, 0, date,
        BigDecimal.TEN, HabitStatus.ACTIVE, date, null, null)
    private fun at(value: String) = TimeSnapshot(Instant.parse(value), ZoneOffset.UTC)

    @Test fun currentOpenOccurrenceIsSelectedOnEntry() {
        val row = dailyOccurrence(1, date, null)
        assertEquals(ProgressData.Open(habit, row), assembler.assemble(habit, listOf(row), null, at("2026-10-12T12:00:00Z")))
    }

    @Test fun closedDraftKeepsItsIdentityAndExposesNewCurrent() {
        val old = dailyOccurrence(1, date, OccurrenceResult.MISS).copy(pointsEffect = -1)
        val current = dailyOccurrence(2, date.plusDays(1), null)
        val state = assembler.assemble(habit, listOf(old, current), 1, at("2026-10-13T12:00:00Z"))
        assertTrue("the saved draft remains bound to the closed period", state is ProgressData.Closed)
        state as ProgressData.Closed
        assertEquals(old, state.occurrence)
        assertEquals(current, state.current)
        assertNull(state.nextStartsAt)
    }

    @Test fun finalizedOutcomesIncludingZeroPointMissArePreserved() {
        for (result in listOf(OccurrenceResult.SUCCESS, OccurrenceResult.MISS)) {
            val row = dailyOccurrence(1, date, result)
            val state = assembler.assemble(habit, listOf(row), 1, at("2026-10-13T00:00:00Z")) as ProgressData.Closed
            assertEquals(result, state.occurrence.result)
            assertEquals(0L, state.occurrence.pointsEffect)
        }
    }

    @Test fun clockMovingBackKeepsBoundOccurrence() {
        val row = dailyOccurrence(1, date, null)
        val state = assembler.assemble(habit, listOf(row), 1, at("2026-10-11T23:00:00Z")) as ProgressData.NotOpenNow
        assertEquals(Instant.parse("2026-10-12T00:00:00Z"), state.nextStartsAt)
    }

    @Test fun customOffDayFindsNextSelectedDay() {
        val custom = habit.copy(frequency = Frequency.CUSTOM, selectedWeekdays = Weekdays.maskOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))
        val row = dailyOccurrence(1, date, OccurrenceResult.SUCCESS)
        val state = assembler.assemble(custom, listOf(row), null, at("2026-10-13T12:00:00Z")) as ProgressData.NoOpenPeriod
        assertEquals(Instant.parse("2026-10-16T00:00:00Z"), state.nextStartsAt)
    }

    @Test fun gapBeforeNextPeriodUsesItsStoredStart() {
        val future = dailyOccurrence(2, date.plusDays(1), null).copy(
            startInclusiveEpochMillis = Instant.parse("2026-10-13T06:00:00Z").toEpochMilli(),
        )
        val state = assembler.assemble(habit, listOf(future), null, at("2026-10-13T03:00:00Z")) as ProgressData.NoOpenPeriod
        assertEquals(Instant.parse("2026-10-13T06:00:00Z"), state.nextStartsAt)
    }

    @Test fun missingForeignCancelledAndInactiveAreUnavailable() {
        val row = dailyOccurrence(1, date, null)
        val now = at("2026-10-12T12:00:00Z")
        assertEquals(ProgressData.Unavailable, assembler.assemble(null, listOf(row), 1, now))
        assertEquals(ProgressData.Unavailable, assembler.assemble(habit.copy(status = HabitStatus.RETIRED), listOf(row), 1, now))
        assertEquals(ProgressData.Unavailable, assembler.assemble(habit, listOf(row.copy(habitId = 2)), 1, now))
        assertEquals(ProgressData.Unavailable, assembler.assemble(habit, listOf(row.copy(status = OccurrenceStatus.CANCELLED)), 1, now))
    }

    @Test fun exclusiveEndIsNotOpenBeforeReconciliation() {
        val row = dailyOccurrence(1, date, null)
        assertEquals(ProgressData.Unavailable, assembler.assemble(habit, listOf(row), 1, at("2026-10-13T00:00:00Z")))
    }
}
