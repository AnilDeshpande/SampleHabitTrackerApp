package com.codetutor.samplehabittrackerapp.feature.progress

import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import com.codetutor.samplehabittrackerapp.domain.rules.DecimalError
import java.time.Instant
import java.time.LocalDate

/** The stored period a draft is bound to. Dates and the end instant reach the screen unformatted. */
data class PeriodUi(val startLocalDate: LocalDate, val endLocalDate: LocalDate, val endsAt: Instant) {
    /** Daily and Custom periods are a single date; longer cadences show a range. */
    val isSingleDay: Boolean get() = startLocalDate == endLocalDate
}

/** [pointsMagnitude] is unsigned; the sign comes from [result] so the text never relies on colour. */
data class ClosedResultUi(
    val finalTotalText: String,
    val targetText: String,
    val unit: String,
    val result: OccurrenceResult,
    val pointsMagnitude: Long,
)

enum class ProgressSubmission { Idle, Saving, Failed }

sealed interface RecordProgressUiState {
    data object Loading : RecordProgressUiState

    /** Catch-up or the local read failed. Nothing about the habit is claimed. */
    data object ReadError : RecordProgressUiState

    data class Open(
        val name: String,
        val period: PeriodUi,
        val targetText: String,
        val unit: String,
        val typed: String,
        val error: DecimalError? = null,
        val submission: ProgressSubmission = ProgressSubmission.Idle,
        val isDirty: Boolean = false,
        val showDiscardDialog: Boolean = false,
    ) : RecordProgressUiState {
        val isSaving: Boolean get() = submission == ProgressSubmission.Saving

        /** Leaving asks first only when there is unsaved input that no accepted save is carrying. */
        val asksBeforeLeaving: Boolean get() = isDirty && !isSaving
    }

    /** The bound period has ended. [retained] is read-only until the user chooses the current period. */
    data class Closed(
        val period: PeriodUi,
        val result: ClosedResultUi,
        val retained: String,
        /** The period open now, if any. It is never bound without the user asking. */
        val currentOccurrenceId: Long?,
        val noOccurrenceToday: Boolean = false,
        val nextStartsAt: Instant? = null,
    ) : RecordProgressUiState

    data class NoOpenPeriod(val noOccurrenceToday: Boolean, val nextStartsAt: Instant?) : RecordProgressUiState

    data class NotOpenNow(val nextStartsAt: Instant) : RecordProgressUiState

    data object Unavailable : RecordProgressUiState
}

/** One-off events: never restored and never replayed. At most one leaves each screen instance. */
sealed interface RecordProgressEffect {
    data object Close : RecordProgressEffect
    data object Saved : RecordProgressEffect
}
