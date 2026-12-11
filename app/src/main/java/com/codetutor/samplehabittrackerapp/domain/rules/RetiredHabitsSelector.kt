package com.codetutor.samplehabittrackerapp.domain.rules

import com.codetutor.samplehabittrackerapp.domain.model.RetiredHabit

/**
 * Classifies the retired habits. The retained list is not built yet, so any retired habit is
 * reported as [RetainedListUnavailable] and never as an empty list (plan decision D1).
 */
sealed interface RetiredHabitsSelection {
    data object Empty : RetiredHabitsSelection
    data class RetainedListUnavailable(val count: Int) : RetiredHabitsSelection
}

class RetiredHabitsSelector {
    fun select(retired: List<RetiredHabit>): RetiredHabitsSelection =
        if (retired.isEmpty()) RetiredHabitsSelection.Empty
        else RetiredHabitsSelection.RetainedListUnavailable(retired.size)
}
