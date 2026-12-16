package com.codetutor.samplehabittrackerapp.domain

import com.codetutor.samplehabittrackerapp.domain.rules.retirementSecondsRemaining
import org.junit.Assert.assertEquals
import org.junit.Test

class RetirementCountdownTest {
    @Test
    fun roundsUpAndClampsAtZero() {
        assertEquals(10L, retirementSecondsRemaining(10_000))
        assertEquals(9L, retirementSecondsRemaining(8_001))
        assertEquals(1L, retirementSecondsRemaining(1))
        assertEquals(0L, retirementSecondsRemaining(0))
        assertEquals(0L, retirementSecondsRemaining(-1))
    }
}
