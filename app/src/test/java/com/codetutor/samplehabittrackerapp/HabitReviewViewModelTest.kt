@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.codetutor.samplehabittrackerapp

import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.codetutor.samplehabittrackerapp.core.lifecycle.ForegroundCoordinator
import com.codetutor.samplehabittrackerapp.core.time.BoundaryTicker
import com.codetutor.samplehabittrackerapp.core.time.TimeChangeSource
import com.codetutor.samplehabittrackerapp.core.ui.DecimalFormatter
import com.codetutor.samplehabittrackerapp.core.work.TrackingCatchUp
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.rules.HabitReviewSelection
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import com.codetutor.samplehabittrackerapp.feature.review.HabitReviewUiState
import com.codetutor.samplehabittrackerapp.feature.review.HabitReviewViewModel
import java.io.IOException
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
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

@RunWith(RobolectricTestRunner::class)
class HabitReviewViewModelTest {
    private lateinit var fx: RepositoryFixture
    private lateinit var scope: CoroutineScope
    @Before fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        fx = RepositoryFixture(ApplicationProvider.getApplicationContext())
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
    @After fun close() { scope.cancel(); fx.close(); Dispatchers.resetMain() }

    private fun model(repository: HabitRepository = fx.repository, id: Long = 1): HabitReviewViewModel {
        val catchUp = TrackingCatchUp(repository)
        val changes = object : TimeChangeSource { override val events: Flow<Unit> = emptyFlow() }
        val coordinator = ForegroundCoordinator(scope, catchUp, BoundaryTicker(scope, fx.clock, repository, catchUp, changes))
        return HabitReviewViewModel(SavedStateHandle(mapOf("habitId" to id)), repository, coordinator, DecimalFormatter())
    }
    private suspend fun await(vm: HabitReviewViewModel, predicate: (HabitReviewUiState) -> Boolean): HabitReviewUiState =
        withTimeout(15_000) { while (!predicate(vm.uiState.value)) delay(10); vm.uiState.value }

    @Test fun displaysSelectedHabitAndTransitionsWhenResultFinalizes() = runBlocking {
        fx.repository.createHabit(RawHabitInput("Meditation", "minutes", "10", Frequency.DAILY, 0), Locale.US)
        val vm = model(); val job = launch { vm.uiState.collect {} }
        val empty = await(vm) { it is HabitReviewUiState.Empty } as HabitReviewUiState.Empty
        assertEquals("Meditation", empty.name)
        assertEquals("0", empty.progress)
        assertTrue(empty.canTrack)
        fx.clock.instant = Instant.parse("2026-10-12T10:00:00Z")
        fx.repository.reconcile()
        await(vm) { it == HabitReviewUiState.HistoryUnavailable }
        job.cancel()
    }

    @Test fun missingHabitIsUnavailable() = runBlocking {
        val vm = model(id = 77); val job = launch { vm.uiState.collect {} }
        await(vm) { it == HabitReviewUiState.Unavailable }
        job.cancel()
    }

    @Test fun failedReadIsRetryable() = runBlocking {
        var fail = true
        val repo = object : HabitRepository by fx.repository {
            override fun observeHabitReview(habitId: Long): Flow<HabitReviewSelection> =
                if (fail) flow { throw IOException("read") } else fx.repository.observeHabitReview(habitId)
        }
        val vm = model(repo); val job = launch { vm.uiState.collect {} }
        await(vm) { it == HabitReviewUiState.ReadError }
        fail = false; vm.retry()
        await(vm) { it == HabitReviewUiState.Unavailable }
        job.cancel()
    }
}
