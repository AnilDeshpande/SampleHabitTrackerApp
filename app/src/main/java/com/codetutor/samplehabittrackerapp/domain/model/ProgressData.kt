package com.codetutor.samplehabittrackerapp.domain.model

import java.time.Instant

/** State of the exact occurrence bound to a progress draft, derived from durable rows. */
sealed interface ProgressData {
    data object Unavailable : ProgressData
    data class Open(val habit: Habit, val occurrence: Occurrence) : ProgressData
    data class Closed(
        val habit: Habit,
        val occurrence: Occurrence,
        val current: Occurrence?,
        val nextStartsAt: Instant?,
    ) : ProgressData
    data class NoOpenPeriod(val habit: Habit, val nextStartsAt: Instant?) : ProgressData
    data class NotOpenNow(val habit: Habit, val nextStartsAt: Instant) : ProgressData
}
