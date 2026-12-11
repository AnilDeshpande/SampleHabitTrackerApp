package com.codetutor.samplehabittrackerapp.domain

import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.model.RetiredHabit
import com.codetutor.samplehabittrackerapp.domain.rules.RetiredHabitsSelection
import com.codetutor.samplehabittrackerapp.domain.rules.RetiredHabitsSelector
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The selector only sees habits the read already filtered to RETIRED. Active and pending-retirement
 * habits never reach it; the repository tests prove that filter (plan D2).
 */
class RetiredHabitsSelectorTest {
    private val selector = RetiredHabitsSelector()
    private fun retired(id: Long) = RetiredHabit(id, "Habit $id", Frequency.DAILY, 1_000L * id)

    @Test fun noRetiredHabitsIsEmpty() {
        assertEquals(RetiredHabitsSelection.Empty, selector.select(emptyList()))
    }

    @Test fun oneRetiredHabitIsNeverEmpty() {
        assertEquals(RetiredHabitsSelection.RetainedListUnavailable(1), selector.select(listOf(retired(1))))
    }

    @Test fun severalRetiredHabitsAreCounted() {
        assertEquals(RetiredHabitsSelection.RetainedListUnavailable(3), selector.select(listOf(retired(1), retired(2), retired(3))))
    }

    @Test fun selectionDoesNotDependOnOrderOrFrequency() {
        val mixed = listOf(retired(2).copy(frequency = Frequency.MONTHLY), retired(1).copy(frequency = Frequency.CUSTOM))
        assertEquals(RetiredHabitsSelection.RetainedListUnavailable(2), selector.select(mixed))
        assertEquals(RetiredHabitsSelector().select(mixed.reversed()), selector.select(mixed))
    }
}
