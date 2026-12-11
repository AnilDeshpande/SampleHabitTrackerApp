package com.codetutor.samplehabittrackerapp.domain.model

/**
 * The minimum a retired habit exposes to the Retired habits destination. Retired habits are
 * read-only history: nothing here can be tracked, edited or reactivated.
 */
data class RetiredHabit(
    val habitId: Long,
    val name: String,
    val frequency: Frequency,
    val retiredAtEpochMillis: Long,
)
