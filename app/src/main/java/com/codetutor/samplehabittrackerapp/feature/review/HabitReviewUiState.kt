package com.codetutor.samplehabittrackerapp.feature.review

import com.codetutor.samplehabittrackerapp.domain.model.Frequency

sealed interface HabitReviewUiState {
    data object Loading : HabitReviewUiState
    data object ReadError : HabitReviewUiState
    data object Unavailable : HabitReviewUiState
    data object HistoryUnavailable : HabitReviewUiState
    data class Empty(
        val name: String, val frequency: Frequency, val unit: String,
        val progress: String?, val target: String?, val progressFraction: Float, val canTrack: Boolean,
    ) : HabitReviewUiState
}

