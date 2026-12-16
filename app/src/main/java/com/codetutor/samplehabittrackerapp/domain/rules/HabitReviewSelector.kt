package com.codetutor.samplehabittrackerapp.domain.rules

import com.codetutor.samplehabittrackerapp.domain.model.CurrentStatus
import com.codetutor.samplehabittrackerapp.domain.model.HabitHistory
import com.codetutor.samplehabittrackerapp.domain.model.HabitOverview
import com.codetutor.samplehabittrackerapp.domain.model.Occurrence

/** Classifies one active habit using its actual finalized history. */
sealed interface HabitReviewSelection {
    data object Unavailable : HabitReviewSelection
    data class NoFinalizedResults(val habit: HabitOverview, val canTrack: Boolean) : HabitReviewSelection
    data class History(val habit: HabitOverview, val canTrack: Boolean, val occurrences: List<Occurrence>) : HabitReviewSelection
}

class HabitReviewSelector {
    fun select(history: HabitHistory?): HabitReviewSelection {
        history ?: return HabitReviewSelection.Unavailable
        val canTrack = history.habit.status is CurrentStatus.InProgress
        return if (history.occurrences.isEmpty()) HabitReviewSelection.NoFinalizedResults(history.habit, canTrack)
        else HabitReviewSelection.History(history.habit, canTrack, history.occurrences)
    }
}
