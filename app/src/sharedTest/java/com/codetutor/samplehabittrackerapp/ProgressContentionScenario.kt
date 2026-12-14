package com.codetutor.samplehabittrackerapp

import android.content.Context
import androidx.room.withTransaction
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.model.SaveProgressResult
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import java.time.Instant
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

object ProgressContentionScenario {
    fun boundaryWhileWaitingForGateRejectsOldOccurrence(context: Context) = runBlocking {
        val file = "progress-contention.db"
        context.deleteDatabase(file)
        val clock = ManualClock(Instant.parse("2026-10-11T23:59:00Z"))
        val a = RepositoryFixture(context, file, clock)
        val b = RepositoryFixture(context, file, clock)
        val held = CountDownLatch(1)
        val release = CountDownLatch(1)
        val started = CountDownLatch(1)
        val finished = CountDownLatch(1)
        val failure = AtomicReference<Throwable?>()
        val result = AtomicReference<SaveProgressResult?>()
        try {
            val id = (a.repository.createHabit(RawHabitInput("Meditation", "minutes", "10", Frequency.DAILY, 0), Locale.US) as CreateHabitResult.Created).habitId
            val occurrence = a.repository.observeProgress(id, null).first()!!.boundOccurrence!!.occurrenceId
            b.provider.get()
            val holder = thread(name = "progress-gate-holder") {
                try { runBlocking { a.provider.get().withTransaction {
                    a.provider.get().reconciliationLockDao().acquire()
                    held.countDown()
                    check(release.await(20, TimeUnit.SECONDS))
                } } } catch (t: Throwable) { failure.set(t) }
            }
            check(held.await(20, TimeUnit.SECONDS))
            val saver = thread(name = "progress-gate-contender") {
                try { started.countDown(); result.set(runBlocking { b.repository.saveProgress(id, occurrence, "10", Locale.US) }) }
                catch (t: Throwable) { failure.set(t) } finally { finished.countDown() }
            }
            check(started.await(20, TimeUnit.SECONDS))
            assertFalse("save must wait while the other instance holds the gate", finished.await(300, TimeUnit.MILLISECONDS))
            clock.instant = Instant.parse("2026-10-12T00:00:00Z")
            release.countDown()
            holder.join(20_000); saver.join(20_000)
            assertFalse(holder.isAlive); assertFalse(saver.isAlive)
            assertEquals(null, failure.get())
            assertTrue(result.get() is SaveProgressResult.Late)
            assertEquals(1L, a.count("SELECT COUNT(*) FROM occurrences WHERE occurrenceId = $occurrence AND status = 'FINALIZED' AND progress = '0'"))
        } finally {
            release.countDown()
            a.close(); b.close(); context.deleteDatabase(file)
        }
    }
}
