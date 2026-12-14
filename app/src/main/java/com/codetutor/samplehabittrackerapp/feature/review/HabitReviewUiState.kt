package com.codetutor.samplehabittrackerapp.feature.review

import com.codetutor.samplehabittrackerapp.domain.model.Frequency

data class ReviewRow(val date: String, val total: String, val result: String, val points: Long, val success: Boolean)

sealed interface HabitReviewUiState {
    data object Loading : HabitReviewUiState
    data object ReadError : HabitReviewUiState
    data object Unavailable : HabitReviewUiState
    data class Empty(
        val name: String, val frequency: Frequency, val unit: String,
        val progress: String?, val target: String?, val progressFraction: Float, val canTrack: Boolean,
        val acknowledgementFailed: Boolean = false,
    ) : HabitReviewUiState
    data class History(
        val name: String, val frequency: Frequency, val unit: String, val activeRun: Int, val successStreak: Int,
        val progress: String?, val target: String?, val progressFraction: Float, val canTrack: Boolean,
        val showNoMisses: Boolean, val acknowledgementFailed: Boolean, val rows: List<ReviewRow>,
    ) : HabitReviewUiState
}
