package com.codetutor.samplehabittrackerapp.domain.rules

import com.codetutor.samplehabittrackerapp.domain.model.CurrentStatus
import com.codetutor.samplehabittrackerapp.domain.model.HabitOverview
import com.codetutor.samplehabittrackerapp.domain.model.OverviewData

/** Classifies the selected active habit without treating existing results as an empty history. */
sealed interface HabitReviewSelection {
    data object Unavailable : HabitReviewSelection
    data object HistoryUnavailable : HabitReviewSelection
    data class NoFinalizedResults(val habit: HabitOverview, val canTrack: Boolean) : HabitReviewSelection
}

class HabitReviewSelector {
    fun select(data: OverviewData, habitId: Long): HabitReviewSelection {
        val habit = data.habits.firstOrNull { it.habitId == habitId }
            ?: return HabitReviewSelection.Unavailable
        if (habit.lastResult != null) return HabitReviewSelection.HistoryUnavailable
        return HabitReviewSelection.NoFinalizedResults(habit, habit.status is CurrentStatus.InProgress)
    }
}
