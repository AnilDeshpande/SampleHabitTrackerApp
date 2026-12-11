@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.codetutor.samplehabittrackerapp

import androidx.test.core.app.ApplicationProvider
import com.codetutor.samplehabittrackerapp.core.lifecycle.ForegroundCoordinator
import com.codetutor.samplehabittrackerapp.core.time.BoundaryTicker
import com.codetutor.samplehabittrackerapp.core.time.TimeChangeSource
import com.codetutor.samplehabittrackerapp.core.work.TrackingCatchUp
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.model.RetiredHabit
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.repository.ReconcileSummary
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import com.codetutor.samplehabittrackerapp.feature.retired.RetiredHabitsUiState
import com.codetutor.samplehabittrackerapp.feature.retired.RetiredHabitsViewModel
import java.io.IOException
import java.time.Instant
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Retired habits state from repository emissions, against the real repository on in-memory Room. Only a
 * delegating wrapper fails or counts a call; the coordinator, catch-up and ticker are the real classes.
 * Retired habits has no saved-state key, so there is no restoration case (LLD).
 */
@RunWith(RobolectricTestRunner::class)
class RetiredHabitsViewModelTest {
    private lateinit var fx: RepositoryFixture
    private lateinit var scope: CoroutineScope

    @Before fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        fx = RepositoryFixture(ApplicationProvider.getApplicationContext())
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
    @After fun close() { scope.cancel(); fx.close(); Dispatchers.resetMain() }

    private fun model(repository: HabitRepository = fx.repository): RetiredHabitsViewModel {
        val catchUp = TrackingCatchUp(repository)
        val changes = object : TimeChangeSource { override val events: Flow<Unit> = emptyFlow() }
        val coordinator = ForegroundCoordinator(scope, catchUp, BoundaryTicker(scope, fx.clock, repository, catchUp, changes))
        return RetiredHabitsViewModel(repository, coordinator)
    }
    private suspend fun await(vm: RetiredHabitsViewModel, predicate: (RetiredHabitsUiState) -> Boolean): RetiredHabitsUiState =
        withTimeout(15_000) { while (!predicate(vm.uiState.value)) delay(10); vm.uiState.value }

    private suspend fun create(name: String): Long =
        (fx.repository.createHabit(RawHabitInput(name, "minutes", "10", Frequency.DAILY, 0), Locale.US) as CreateHabitResult.Created).habitId
    private suspend fun makePending(habitId: Long, deadline: Long) =
        fx.exec("UPDATE habits SET status = 'PENDING_RETIREMENT', retirementDeadlineEpochMillis = ? WHERE habitId = ?", deadline, habitId)

    @Test fun noHabitsShowsTheEmptyState() = runBlocking {
        val vm = model(); val job = launch { vm.uiState.collect {} }
        await(vm) { it == RetiredHabitsUiState.Empty }
        job.cancel()
    }

    @Test fun activeAndPendingRetirementHabitsStillShowTheEmptyState() = runBlocking {
        create("Reading")
        val pending = create("Meditation")
        makePending(pending, fx.clock.instant.toEpochMilli() + 600_000) // deadline far ahead, so catch-up leaves it pending
        val vm = model(); val job = launch { vm.uiState.collect {} }
        await(vm) { it == RetiredHabitsUiState.Empty }
        delay(300) // give a wrong classification time to appear
        assertEquals(RetiredHabitsUiState.Empty, vm.uiState.value)
        job.cancel()
    }

    @Test fun aRetiredHabitPresentOnEntryIsNeverShownAsEmpty() = runBlocking {
        val id = create("Meditation")
        makePending(id, fx.clock.instant.toEpochMilli() + 10_000)
        fx.clock.instant = Instant.parse("2026-10-11T10:01:00Z")
        fx.repository.reconcile()
        val seen = mutableListOf<RetiredHabitsUiState>()
        val vm = model(); val job = launch { vm.uiState.collect { seen += it } }
        await(vm) { it == RetiredHabitsUiState.RetainedListUnavailable }
        assertFalse("the empty claim must never appear while a habit is retired", RetiredHabitsUiState.Empty in seen)
        job.cancel()
    }

    @Test fun aHabitThatRetiresWhileOpenMovesFromEmptyToNotBuilt() = runBlocking {
        val id = create("Meditation")
        makePending(id, fx.clock.instant.toEpochMilli() + 10_000)
        val vm = model(); val job = launch { vm.uiState.collect {} }
        await(vm) { it == RetiredHabitsUiState.Empty }
        fx.clock.instant = Instant.parse("2026-10-11T10:01:00Z")
        fx.repository.reconcile()
        await(vm) { it == RetiredHabitsUiState.RetainedListUnavailable }
        job.cancel()
    }

    @Test fun openingTheScreenRequestsCatchUpSoAnExpiredRetirementIsSettled() = runBlocking {
        val id = create("Meditation")
        makePending(id, fx.clock.instant.toEpochMilli() + 10_000)
        fx.clock.instant = Instant.parse("2026-10-11T10:01:00Z") // expired, but no one has reconciled
        assertEquals(emptyList<RetiredHabit>(), fx.repository.observeRetiredHabits().first())
        val vm = model(); val job = launch { vm.uiState.collect {} }
        // Nothing but the ViewModel's own catch-up request can move this state.
        await(vm) { it == RetiredHabitsUiState.RetainedListUnavailable }
        job.cancel()
    }

    @Test fun openingTheScreenRequestsExactlyOneCatchUp() = runBlocking {
        val reconciles = AtomicInteger()
        val counting = object : HabitRepository by fx.repository {
            override suspend fun reconcile(): ReconcileSummary { reconciles.incrementAndGet(); return fx.repository.reconcile() }
        }
        val vm = model(counting); val job = launch { vm.uiState.collect {} }
        await(vm) { it == RetiredHabitsUiState.Empty }
        withTimeout(10_000) { while (reconciles.get() < 1) delay(10) }
        delay(200)
        assertEquals(1, reconciles.get())
        job.cancel()
    }

    @Test fun failedReadIsAnErrorNeverEmptyAndRetryRecovers() = runBlocking {
        var fail = true
        val repo = object : HabitRepository by fx.repository {
            override fun observeRetiredHabits(): Flow<List<RetiredHabit>> =
                if (fail) flow { throw IOException("read") } else fx.repository.observeRetiredHabits()
        }
        val seen = mutableListOf<RetiredHabitsUiState>()
        val vm = model(repo); val job = launch { vm.uiState.collect { seen += it } }
        await(vm) { it == RetiredHabitsUiState.ReadError }
        assertFalse("a failed read must never look like an empty list", RetiredHabitsUiState.Empty in seen)
        fail = false; vm.retry()
        await(vm) { it == RetiredHabitsUiState.Empty }
        job.cancel()
    }

    @Test fun aFailureAfterAnEmissionIsAlsoAnError() = runBlocking {
        val fail = CompletableDeferred<Unit>()
        val repo = object : HabitRepository by fx.repository {
            override fun observeRetiredHabits(): Flow<List<RetiredHabit>> = flow {
                emit(emptyList())
                fail.await()
                throw IOException("later")
            }
        }
        val vm = model(repo); val job = launch { vm.uiState.collect {} }
        await(vm) { it == RetiredHabitsUiState.Empty }
        fail.complete(Unit)
        await(vm) { it == RetiredHabitsUiState.ReadError }
        job.cancel()
    }
}
