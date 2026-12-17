package com.codetutor.samplehabittrackerapp.domain.rules

/** Whole seconds still available, rounded up so a partial second remains visible. */
fun retirementSecondsRemaining(remainingMillis: Long): Long =
    if (remainingMillis <= 0) 0 else 1 + (remainingMillis - 1) / 1_000
