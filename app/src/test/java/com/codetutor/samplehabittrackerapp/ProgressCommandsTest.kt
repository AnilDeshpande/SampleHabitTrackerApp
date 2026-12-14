@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.codetutor.samplehabittrackerapp

import androidx.test.core.app.ApplicationProvider
import com.codetutor.samplehabittrackerapp.core.work.CommandResult
import com.codetutor.samplehabittrackerapp.core.work.CommandRunner
import com.codetutor.samplehabittrackerapp.core.work.ProgressCommands
import com.codetutor.samplehabittrackerapp.core.work.Submission
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.model.SaveProgressResult
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProgressCommandsTest {
    private lateinit var fx: RepositoryFixture
    @Before fun setUp() { fx = RepositoryFixture(ApplicationProvider.getApplicationContext()) }
    @After fun tearDown() { fx.close() }

    @Test fun duplicateSaveIsRejectedAndCancelledWaitDoesNotCancelRealSave() = runTest {
        val id = (fx.repository.createHabit(RawHabitInput("Walk", "minutes", "10", Frequency.DAILY, 0), Locale.US) as CreateHabitResult.Created).habitId
        val occurrence = fx.repository.observeProgress(id, null).first()!!.boundOccurrence!!.occurrenceId
        val gate = CompletableDeferred<Unit>()
        val held = object : HabitRepository by fx.repository {
            override suspend fun saveProgress(habitId: Long, occurrenceId: Long, rawText: String, locale: Locale): SaveProgressResult {
                gate.await()
                return fx.repository.saveProgress(habitId, occurrenceId, rawText, locale)
            }
        }
        val appScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val commands = ProgressCommands(held, CommandRunner(appScope))
        val accepted = commands.save(id, occurrence, "3", Locale.US) as Submission.Accepted
        runCurrent()
        assertTrue(commands.isSaving(id))
        assertEquals(Submission.Busy, commands.save(id, occurrence, "7", Locale.US))
        val screen = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val waiter = screen.launch { accepted.ticket.await() }
        runCurrent(); screen.cancel(); assertTrue(waiter.isCancelled)
        gate.complete(Unit)
        assertEquals(CommandResult.Success(SaveProgressResult.Saved), accepted.ticket.await())
        assertFalse(commands.isSaving(id))
        assertEquals("3", fx.repository.observeProgress(id, occurrence).first()!!.boundOccurrence!!.progress.toPlainString())
        appScope.cancel()
    }

    @Test fun acknowledgementHasAnIndependentPerHabitKey() = runTest {
        val gate = CompletableDeferred<Unit>()
        val held = object : HabitRepository by fx.repository {
            override suspend fun acknowledgeMisses(habitId: Long) { gate.await(); fx.repository.acknowledgeMisses(habitId) }
        }
        val appScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val commands = ProgressCommands(held, CommandRunner(appScope))
        val first = commands.acknowledge(1) as Submission.Accepted
        runCurrent()
        assertEquals(Submission.Busy, commands.acknowledge(1))
        val otherSubmission = commands.acknowledge(2)
        assertTrue("a different habit must be admitted", otherSubmission is Submission.Accepted)
        val other = otherSubmission as Submission.Accepted
        gate.complete(Unit)
        assertEquals(CommandResult.Success(Unit), first.ticket.await())
        assertEquals(CommandResult.Success(Unit), other.ticket.await())
        appScope.cancel()
    }
}
