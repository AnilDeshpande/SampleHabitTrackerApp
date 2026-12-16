@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
package com.codetutor.samplehabittrackerapp

import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.codetutor.samplehabittrackerapp.core.lifecycle.ForegroundCoordinator
import com.codetutor.samplehabittrackerapp.core.time.BoundaryTicker
import com.codetutor.samplehabittrackerapp.core.time.TimeChangeSource
import com.codetutor.samplehabittrackerapp.core.ui.DecimalFormatter
import com.codetutor.samplehabittrackerapp.core.work.CommandRunner
import com.codetutor.samplehabittrackerapp.core.work.ProgressCommands
import com.codetutor.samplehabittrackerapp.core.work.TrackingCatchUp
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.rules.HabitInputValidator
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import com.codetutor.samplehabittrackerapp.feature.progress.ProgressEffect
import com.codetutor.samplehabittrackerapp.feature.progress.ProgressUiState
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressViewModel
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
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
class RecordProgressViewModelTest {
    private lateinit var fx: RepositoryFixture
    private lateinit var scope: CoroutineScope
    @Before fun setup() { Dispatchers.setMain(UnconfinedTestDispatcher()); fx = RepositoryFixture(ApplicationProvider.getApplicationContext()); scope = CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    @After fun close() { scope.cancel(); fx.close(); Dispatchers.resetMain() }
    private fun model(handle: SavedStateHandle, repo: HabitRepository = fx.repository): RecordProgressViewModel {
        val catchUp = TrackingCatchUp(repo)
        val changes = object : TimeChangeSource { override val events: Flow<Unit> = emptyFlow() }
        val coordinator = ForegroundCoordinator(scope, catchUp, BoundaryTicker(scope, fx.clock, repo, catchUp, changes))
        return RecordProgressViewModel(handle, repo, coordinator, ProgressCommands(repo, CommandRunner(scope)), HabitInputValidator(), DecimalFormatter())
    }
    private suspend fun await(vm: RecordProgressViewModel, predicate: (ProgressUiState) -> Boolean): ProgressUiState =
        withTimeout(15_000) { while (!predicate(vm.uiState.value)) delay(10); vm.uiState.value }
    private suspend fun create(): Long {
        fx.repository.createHabit(RawHabitInput("Meditation", "minutes", "10", Frequency.DAILY, 0), Locale.US)
        return fx.repository.observeProgress(1, null).first()!!.boundOccurrence!!.occurrenceId
    }
    @Test fun initialBindingValidationDiscardAndSave() = runBlocking {
        val occurrence = create()
        val handle = SavedStateHandle(mapOf("habitId" to 1L)); val vm = model(handle)
        val initial = await(vm) { it is ProgressUiState.Open } as ProgressUiState.Open
        assertEquals("0", initial.typed); assertEquals(occurrence, handle.get<Long>("progress.occurrenceId"))
        vm.onText("1e3"); vm.save()
        val invalid = await(vm) { it is ProgressUiState.Open && it.invalid } as ProgressUiState.Open
        assertEquals("1e3", invalid.typed); assertEquals("1e3", handle.get<String>("progress.typed"))
        vm.close(); assertTrue((vm.uiState.value as ProgressUiState.Open).discard)
        vm.keepEditing(); assertFalse((vm.uiState.value as ProgressUiState.Open).discard)
        vm.onText("2")
        val effect = async { vm.effects.first() }
        vm.save()
        assertEquals(ProgressEffect.Saved, withTimeout(15_000) { effect.await() })
        assertEquals("2", fx.repository.observeProgress(1, occurrence).first()!!.boundOccurrence!!.progress.toPlainString())
    }
    @Test fun restoredDraftStaysBoundToClosedOccurrenceUntilExplicitRebind() = runBlocking {
        val occurrence = create()
        fx.clock.instant = Instant.parse("2026-10-12T10:00:00Z")
        val handle = SavedStateHandle(mapOf("habitId" to 1L, "progress.occurrenceId" to occurrence, "progress.typed" to "12"))
        val vm = model(handle)
        val restoredState = await(vm) { it !is ProgressUiState.Loading }
        assertTrue("restored closed occurrence is shown as late", restoredState is ProgressUiState.Late)
        val late = restoredState as ProgressUiState.Late
        assertEquals(occurrence, late.bound.occurrenceId); assertEquals("12", late.typed)
        assertEquals(occurrence, handle.get<Long>("progress.occurrenceId"))
        vm.rebind()
        val open = await(vm) { it is ProgressUiState.Open && it.bound.occurrenceId != occurrence } as ProgressUiState.Open
        assertEquals("12", open.typed); assertEquals("12", handle.get<String>("progress.typed"))
        assertEquals(open.bound.occurrenceId, handle.get<Long>("progress.occurrenceId"))
        assertTrue(open.dirty)
    }
    @Test fun restoredInvalidInputIsKeptAndValidated() = runBlocking {
        val occurrence = create()
        val vm = model(SavedStateHandle(mapOf("habitId" to 1L, "progress.occurrenceId" to occurrence, "progress.typed" to "1e3")))
        val state = await(vm) { it is ProgressUiState.Open } as ProgressUiState.Open
        assertEquals("1e3", state.typed); assertTrue(state.invalid)
    }
    @Test fun failedSaveKeepsDraftAndRetryUsesSameOccurrence() = runBlocking {
        val occurrence = create()
        var fail = true
        val repo = object : HabitRepository by fx.repository {
            override suspend fun saveProgress(habitId: Long, occurrenceId: Long, rawText: String, locale: Locale): com.codetutor.samplehabittrackerapp.domain.model.SaveProgressResult {
                if (fail) throw java.io.IOException("save")
                return fx.repository.saveProgress(habitId, occurrenceId, rawText, locale)
            }
        }
        val vm = model(SavedStateHandle(mapOf("habitId" to 1L)), repo)
        await(vm) { it is ProgressUiState.Open }
        vm.onText("8"); vm.save()
        val failed = await(vm) { it is ProgressUiState.Open && it.saveFailed } as ProgressUiState.Open
        assertEquals("8", failed.typed); assertEquals(occurrence, failed.bound.occurrenceId)
        fail = false
        val effect = async { vm.effects.first() }; vm.save()
        assertEquals(ProgressEffect.Saved, withTimeout(15_000) { effect.await() })
        assertEquals("8", fx.repository.observeProgress(1, occurrence).first()!!.boundOccurrence!!.progress.toPlainString())
    }
    @Test fun savingAfterBoundaryRetainsDraftAndDoesNotRebind() = runBlocking {
        val occurrence = create()
        val handle = SavedStateHandle(mapOf("habitId" to 1L)); val vm = model(handle)
        await(vm) { it is ProgressUiState.Open }; vm.onText("12")
        fx.clock.instant = Instant.parse("2026-10-12T00:00:00Z")
        vm.save()
        val late = await(vm) { it is ProgressUiState.Late } as ProgressUiState.Late
        assertEquals("12", late.typed); assertEquals(occurrence, late.bound.occurrenceId)
        assertEquals(occurrence, handle.get<Long>("progress.occurrenceId"))
        assertNotEquals(occurrence, late.data.currentOccurrence!!.occurrenceId)
    }

    @Test fun failedReadCanBeRetried() = runBlocking {
        create(); var failing = true
        val repo = object : HabitRepository by fx.repository {
            override fun observeProgress(habitId: Long, occurrenceId: Long?): Flow<com.codetutor.samplehabittrackerapp.domain.model.ProgressReadModel?> =
                if (failing) kotlinx.coroutines.flow.flow { throw java.io.IOException("read") } else fx.repository.observeProgress(habitId, occurrenceId)
        }
        val vm = model(SavedStateHandle(mapOf("habitId" to 1L)), repo)
        await(vm) { it is ProgressUiState.ReadError }
        failing = false; vm.retryRead()
        await(vm) { it is ProgressUiState.Open }
        Unit
    }
    @Test fun restoredCustomDraftCanBeLateWithNoCurrentOccurrence() = runBlocking {
        fx.clock.instant = Instant.parse("2026-10-12T10:00:00Z")
        fx.repository.createHabit(RawHabitInput("Stretch", "minutes", "5", Frequency.CUSTOM, 1), Locale.US)
        val occurrence = fx.repository.observeProgress(1, null).first()!!.boundOccurrence!!.occurrenceId
        fx.clock.instant = Instant.parse("2026-10-13T10:00:00Z")
        val handle = SavedStateHandle(mapOf("habitId" to 1L, "progress.occurrenceId" to occurrence, "progress.typed" to "5"))
        val vm = model(handle)
        val late = await(vm) { it is ProgressUiState.Late } as ProgressUiState.Late
        assertNull(late.data.currentOccurrence); assertEquals("5", late.typed)
    }

}
