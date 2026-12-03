package com.codetutor.samplehabittrackerapp

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.codetutor.samplehabittrackerapp.core.lifecycle.ForegroundCoordinator
import com.codetutor.samplehabittrackerapp.core.time.BoundaryTicker
import com.codetutor.samplehabittrackerapp.core.time.Clock
import com.codetutor.samplehabittrackerapp.core.time.TimeChangeSource
import com.codetutor.samplehabittrackerapp.core.work.CommandResult
import com.codetutor.samplehabittrackerapp.core.work.CommandRunner
import com.codetutor.samplehabittrackerapp.core.work.Submission
import com.codetutor.samplehabittrackerapp.core.work.TrackingCatchUp
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.repository.SaveProgressResult
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * SaveProgress through the real command runner, coordinator, ticker, repository and Room. The only
 * control is time: [HoldingClock] can hold a command at its snapshot, inside its transaction.
 */
@RunWith(RobolectricTestRunner::class)
class ProgressCoordinationTest {
    private class HoldingClock(private val delegate: ManualClock) : Clock {
        @Volatile private var hold: CountDownLatch? = null
        val held = CountDownLatch(1)

        fun holdNextRead(): CountDownLatch = CountDownLatch(1).also { hold = it }

        override fun now(): Instant {
            hold?.let { release ->
                hold = null
                held.countDown()
                check(release.await(20, TimeUnit.SECONDS)) { "the held command was never released" }
            }
            return delegate.now()
        }

        override fun zone(): ZoneId = delegate.zone()
    }

    private val time = ManualClock() // Sunday 2026-10-11T10:00:00Z
    private val clock = HoldingClock(time)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val runner = CommandRunner(appScope)
    private lateinit var fx: RepositoryFixture
    private var habit = 0L
    private val key get() = CommandRunner.saveProgressKey(habit)

    @Before fun setUp() = runBlocking {
        fx = RepositoryFixture(ApplicationProvider.getApplicationContext<Context>(), clock = time, repositoryClock = clock)
        habit = (fx.repository.createHabit(RawHabitInput("Meditation", "minutes", "10", Frequency.DAILY, 0), Locale.US) as CreateHabitResult.Created).habitId
    }

    @After fun tearDown() {
        appScope.cancel()
        fx.close()
    }

    private fun submit(occurrenceId: Long, raw: String) =
        runner.submit(key) { fx.repository.saveProgress(habit, occurrenceId, raw, Locale.US) }

    private suspend fun result(submission: Submission<SaveProgressResult>) =
        withTimeout(20_000) { (submission as Submission.Accepted).ticket.await() }

    private suspend fun progress() = fx.strings("SELECT progress FROM occurrences ORDER BY occurrenceId")

    @Test fun theKeyIsPerHabit() {
        assertEquals("progress.save:7", CommandRunner.saveProgressKey(7))
    }

    @Test fun aSecondSaveIsRejectedWhileTheFirstIsInFlightAndAdmittedAfterItCommits() = runBlocking {
        val release = clock.holdNextRead()
        val first = submit(1, "4")
        assertTrue(clock.held.await(20, TimeUnit.SECONDS))
        assertEquals(Submission.Busy, submit(1, "9"))
        assertTrue(runner.isBusyNow(key))
        release.countDown()
        assertEquals(CommandResult.Success(SaveProgressResult.Saved), result(first))
        assertTrue(!runner.isBusyNow(key))
        assertEquals(listOf("4"), progress())
        assertEquals(CommandResult.Success(SaveProgressResult.Saved), result(submit(1, "5")))
        assertEquals(listOf("5"), progress())
    }

    @Test fun theKeyIsReleasedAfterARejectionAndAfterAFailure() = runBlocking {
        assertEquals(CommandResult.Success(SaveProgressResult.Unavailable), result(submit(999, "4")))
        assertTrue(!runner.isBusyNow(key))
        fx.exec("CREATE TRIGGER fail_progress BEFORE UPDATE OF progress ON occurrences BEGIN SELECT RAISE(ABORT, 'forced failure'); END")
        assertTrue(result(submit(1, "4")) is CommandResult.Failure)
        assertTrue(!runner.isBusyNow(key))
        assertEquals(listOf("0"), progress())
    }

    @Test fun leavingTheWaitStillCommitsTheAcceptedSave() = runBlocking {
        val release = clock.holdNextRead()
        val accepted = submit(1, "4") as Submission.Accepted
        assertTrue(clock.held.await(20, TimeUnit.SECONDS))
        val screen = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val waiting = screen.launch { accepted.ticket.await() }
        waiting.cancelAndJoin()
        screen.cancel()
        release.countDown()
        withTimeout(20_000) { runner.isBusy(key).first { !it } }
        assertEquals(listOf("4"), progress())
    }

    @Test fun aSaveThatRunsAfterMidnightRejectsTheCapturedPeriodAndLeavesTheNewOne() = runBlocking {
        time.instant = Instant.parse("2026-10-11T23:59:59Z")
        val release = clock.holdNextRead()
        val accepted = submit(1, "12") // typed and admitted before midnight
        assertTrue(clock.held.await(20, TimeUnit.SECONDS))
        time.instant = Instant.parse("2026-10-12T00:00:01Z") // the transaction's snapshot is after it
        release.countDown()
        val closed = (result(accepted) as CommandResult.Success).value as SaveProgressResult.PeriodClosed
        assertEquals(1L, closed.occurrence.occurrenceId)
        assertEquals(listOf("0", "0"), progress())
    }

    @Test fun theTickerRecomputesAfterSavedAndRejectedProgressButNotAfterARollback() = runBlocking {
        val lookups = AtomicInteger()
        val repository = object : HabitRepository by fx.repository {
            override suspend fun nextBoundary(): Instant? = fx.repository.nextBoundary().also { lookups.incrementAndGet() }
        }
        val ticker = BoundaryTicker(appScope, time, repository, TrackingCatchUp(repository), noTimeChanges)
        suspend fun awaitLookups(count: Int) = withTimeout(10_000) { while (lookups.get() < count) delay(10) }
        ticker.start()
        awaitLookups(1)
        delay(200) // the ticker's collectors are subscribed and it sleeps until midnight

        var before = lookups.get()
        repository.saveProgress(habit, 1, "4", Locale.US)
        awaitLookups(before + 1)

        before = lookups.get()
        assertEquals(SaveProgressResult.Unavailable, repository.saveProgress(habit, 999, "4", Locale.US))
        awaitLookups(before + 1)

        fx.exec("CREATE TRIGGER fail_progress BEFORE UPDATE OF progress ON occurrences BEGIN SELECT RAISE(ABORT, 'forced failure'); END")
        before = lookups.get()
        try {
            repository.saveProgress(habit, 1, "5", Locale.US)
            fail("the forced SQL error must escape")
        } catch (expected: Exception) {
            delay(300)
        }
        assertEquals(before, lookups.get())
        ticker.stop()
    }

    @Test fun awaitedCatchUpOutlivesItsWaiter() = runBlocking {
        val coordinator = coordinator()
        time.instant = Instant.parse("2026-10-12T00:00:01Z")
        val release = clock.holdNextRead()
        val screen = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val waiting = screen.launch { coordinator.awaitCatchUp() }
        assertTrue(clock.held.await(20, TimeUnit.SECONDS))
        waiting.cancel()
        release.countDown()
        withTimeout(20_000) { while (fx.count("SELECT COUNT(*) FROM occurrences WHERE status = 'FINALIZED'") != 1L) delay(10) }
        screen.cancel()
    }

    @Test fun awaitedCatchUpReportsItsFailureAndLeavesTheScopeUsable() = runBlocking {
        val coordinator = coordinator()
        fx.exec("CREATE TRIGGER fail_gate BEFORE UPDATE ON reconciliation_lock BEGIN SELECT RAISE(ABORT, 'forced failure'); END")
        try {
            coordinator.awaitCatchUp()
            fail("the failure must reach the caller")
        } catch (expected: Exception) {
            assertTrue(expected.message.orEmpty().contains("forced failure"))
        }
        fx.exec("DROP TRIGGER fail_gate")
        coordinator.awaitCatchUp()
    }

    private val noTimeChanges = object : TimeChangeSource { override val events: Flow<Unit> = MutableSharedFlow() }

    private fun coordinator(): ForegroundCoordinator {
        val catchUp = TrackingCatchUp(fx.repository)
        return ForegroundCoordinator(appScope, catchUp, BoundaryTicker(appScope, time, fx.repository, catchUp, noTimeChanges))
    }
}
