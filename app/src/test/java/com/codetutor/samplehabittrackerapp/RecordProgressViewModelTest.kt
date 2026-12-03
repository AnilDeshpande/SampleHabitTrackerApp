@file:OptIn(ExperimentalCoroutinesApi::class)

package com.codetutor.samplehabittrackerapp

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.test.core.app.ApplicationProvider
import com.codetutor.samplehabittrackerapp.core.lifecycle.ForegroundCoordinator
import com.codetutor.samplehabittrackerapp.core.time.BoundaryTicker
import com.codetutor.samplehabittrackerapp.core.time.TimeChangeSource
import com.codetutor.samplehabittrackerapp.core.ui.DecimalFormatter
import com.codetutor.samplehabittrackerapp.core.work.CommandRunner
import com.codetutor.samplehabittrackerapp.core.work.TrackingCatchUp
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import com.codetutor.samplehabittrackerapp.domain.model.ProgressData
import com.codetutor.samplehabittrackerapp.domain.model.Weekdays
import com.codetutor.samplehabittrackerapp.domain.repository.CreateHabitResult
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.repository.SaveProgressResult
import com.codetutor.samplehabittrackerapp.domain.rules.DecimalError
import com.codetutor.samplehabittrackerapp.domain.rules.HabitInputValidator
import com.codetutor.samplehabittrackerapp.domain.rules.RawHabitInput
import com.codetutor.samplehabittrackerapp.feature.progress.ProgressSubmission
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressEffect
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressUiState
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressViewModel
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressViewModel.Companion.KEY_OCCURRENCE
import com.codetutor.samplehabittrackerapp.feature.progress.RecordProgressViewModel.Companion.KEY_TYPED
import com.codetutor.samplehabittrackerapp.navigation.Routes
import java.io.IOException
import java.time.DayOfWeek
import java.time.Instant
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Event-to-state tests for Record progress against the real repository, Room (in memory), rules,
 * command runner and coordinator. Time is controlled; a delegating wrapper gates or fails a call.
 */
@RunWith(RobolectricTestRunner::class)
class RecordProgressViewModelTest {
    private lateinit var fx: RepositoryFixture
    private lateinit var appScope: CoroutineScope
    private lateinit var uiScope: CoroutineScope
    private lateinit var runner: CommandRunner
    private val previousLocale = Locale.getDefault()

    @Before fun setUp() {
        Locale.setDefault(Locale.US)
        Dispatchers.setMain(UnconfinedTestDispatcher())
        fx = RepositoryFixture(ApplicationProvider.getApplicationContext()) // Sunday 2026-10-11T10:00:00Z
        appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        runner = CommandRunner(appScope)
    }

    @After fun tearDown() {
        uiScope.cancel(); appScope.cancel(); fx.close()
        Dispatchers.resetMain(); Locale.setDefault(previousLocale)
    }

    /** Delegates to the real repository; a test can hold or fail a save, or fail a read. */
    private inner class Controlled : HabitRepository by fx.repository {
        @Volatile var saveGate: CompletableDeferred<Unit>? = null
        val failSave = AtomicBoolean(false)
        val failRead = AtomicBoolean(false)
        val saves = AtomicInteger()

        override suspend fun saveProgress(habitId: Long, occurrenceId: Long, raw: String, locale: Locale): SaveProgressResult {
            saves.incrementAndGet()
            saveGate?.await()
            if (failSave.get()) throw IOException("disk full")
            return fx.repository.saveProgress(habitId, occurrenceId, raw, locale)
        }

        override fun observeProgress(habitId: Long, boundOccurrenceId: Long?): Flow<ProgressData> =
            if (failRead.get()) flow { throw IOException("cannot read") } else fx.repository.observeProgress(habitId, boundOccurrenceId)
    }

    private val repository by lazy { Controlled() }
    private val noTimeChanges = object : TimeChangeSource { override val events: Flow<Unit> = emptyFlow() }

    private fun viewModel(handle: SavedStateHandle = handle()): RecordProgressViewModel {
        val catchUp = TrackingCatchUp(repository)
        val coordinator = ForegroundCoordinator(appScope, catchUp, BoundaryTicker(appScope, fx.clock, repository, catchUp, noTimeChanges))
        return RecordProgressViewModel(handle, repository, coordinator, runner, HabitInputValidator(), DecimalFormatter(), fx.clock)
    }

    private fun handle(habitId: Long = 1, vararg extra: Pair<String, Any?>) =
        SavedStateHandle(mapOf(Routes.ARG_HABIT_ID to habitId, *extra))

    private class Screen(val vm: RecordProgressViewModel) {
        val effects = java.util.Collections.synchronizedList(mutableListOf<RecordProgressEffect>())
        val state get() = vm.uiState.value
    }

    private fun show(vm: RecordProgressViewModel = viewModel()): Screen = Screen(vm).also { screen ->
        uiScope.launch { vm.uiState.collect { } }
        uiScope.launch { vm.effects.collect { screen.effects += it } }
    }

    private suspend inline fun <reified S : RecordProgressUiState> Screen.await(crossinline predicate: (S) -> Boolean = { true }): S {
        val found = withTimeoutOrNull(15_000) {
            while ((state as? S)?.let(predicate) != true) delay(10)
            state as S
        }
        return found ?: error("state never matched ${S::class.simpleName}; last was $state")
    }

    private suspend fun Screen.awaitEffect() = withTimeout(15_000) { while (effects.isEmpty()) delay(10) }

    private suspend fun create(name: String = "Meditation", frequency: Frequency = Frequency.DAILY, weekdays: Int = 0): Long =
        (fx.repository.createHabit(RawHabitInput(name, "minutes", "10", frequency, weekdays), Locale.US) as CreateHabitResult.Created).habitId

    private suspend fun progress() = fx.strings("SELECT progress FROM occurrences ORDER BY occurrenceId")
    private fun at(iso: String) { fx.clock.instant = Instant.parse(iso) }

    @Test fun theFirstLoadBindsTheCurrentPeriodAndLeavesAnUnrecordedTotalEmpty() = runBlocking {
        create()
        val handle = handle()
        val screen = show(viewModel(handle))
        val open = screen.await<RecordProgressUiState.Open>()
        assertEquals("Meditation", open.name)
        assertEquals("", open.typed)
        assertEquals("10", open.targetText)
        assertNull(open.error)
        assertTrue(!open.isDirty)
        assertEquals(1L, handle.get<Long>(KEY_OCCURRENCE))
        assertEquals("", handle.get<String>(KEY_TYPED))
    }

    @Test fun aSavedTotalIsPrefilledWithTheLocaleSeparator() = runBlocking {
        create()
        fx.repository.saveProgress(1, 1, "1.5", Locale.US)
        Locale.setDefault(Locale.GERMANY)
        assertEquals("1,5", show().await<RecordProgressUiState.Open>().typed)
    }

    @Test fun aLowerTotalReplacesTheSavedOneAndReportsSavedOnce() = runBlocking {
        create()
        fx.repository.saveProgress(1, 1, "12", Locale.US)
        val screen = show()
        screen.await<RecordProgressUiState.Open> { it.typed == "12" }
        screen.vm.onTotalChange("8")
        screen.await<RecordProgressUiState.Open> { it.isDirty }
        screen.vm.onSave()
        screen.awaitEffect()
        screen.vm.onDismiss() // a late dismiss from the closing sheet must not add a second effect
        delay(100)
        assertEquals(listOf(RecordProgressEffect.Saved), screen.effects)
        assertEquals(listOf("8"), progress())
    }

    @Test fun zeroIsAValidTotal() = runBlocking {
        create()
        fx.repository.saveProgress(1, 1, "12", Locale.US)
        val screen = show()
        screen.await<RecordProgressUiState.Open> { it.typed == "12" }
        screen.vm.onTotalChange("0")
        screen.vm.onSave()
        screen.awaitEffect()
        assertEquals(listOf("0"), progress())
    }

    @Test fun invalidAndEmptyInputShowAnErrorAndSaveNothing() = runBlocking {
        create()
        val screen = show()
        screen.await<RecordProgressUiState.Open>()
        screen.vm.onSave()
        screen.await<RecordProgressUiState.Open> { it.error == DecimalError.EMPTY }
        screen.vm.onTotalChange("1e3")
        screen.await<RecordProgressUiState.Open> { it.error == DecimalError.NOT_A_NUMBER && it.typed == "1e3" }
        screen.vm.onSave()
        screen.vm.onTotalChange("3")
        screen.await<RecordProgressUiState.Open> { it.error == null }
        assertEquals(0, repository.saves.get())
        assertEquals(listOf("0"), progress())
    }

    @Test fun savingDisablesASecondSubmissionAndAReopenedScreenSeesItInFlight() = runBlocking {
        create()
        val gate = CompletableDeferred<Unit>()
        repository.saveGate = gate
        val screen = show()
        screen.await<RecordProgressUiState.Open>()
        screen.vm.onTotalChange("4")
        screen.vm.onSave()
        screen.await<RecordProgressUiState.Open> { it.submission == ProgressSubmission.Saving }
        screen.vm.onSave()
        val reopened = show()
        reopened.await<RecordProgressUiState.Open> { it.submission == ProgressSubmission.Saving }
        reopened.vm.onTotalChange("9")
        reopened.vm.onSave()
        assertEquals(1, repository.saves.get())
        gate.complete(Unit)
        screen.awaitEffect()
        reopened.await<RecordProgressUiState.Open> { it.submission == ProgressSubmission.Idle }
        assertEquals(listOf("4"), progress())
    }

    @Test fun aFailedSaveKeepsTheDraftAndRetrySubmitsItOnTap() = runBlocking {
        create()
        repository.failSave.set(true)
        val screen = show()
        screen.await<RecordProgressUiState.Open>()
        screen.vm.onTotalChange("4")
        screen.vm.onSave()
        screen.await<RecordProgressUiState.Open> { it.submission == ProgressSubmission.Failed && it.typed == "4" }
        repository.failSave.set(false)
        delay(100)
        assertEquals("nothing retries by itself", listOf("0"), progress())
        screen.vm.onSave()
        screen.awaitEffect()
        assertEquals(listOf(RecordProgressEffect.Saved), screen.effects)
        assertEquals(listOf("4"), progress())
    }

    @Test fun leavingWithUnsavedInputAsksFirstAndKeepEditingKeepsTheText() = runBlocking {
        create()
        val screen = show()
        screen.await<RecordProgressUiState.Open>()
        screen.vm.onTotalChange("4")
        screen.vm.onDismiss()
        screen.vm.onDismiss() // Back reports twice when the sheet refuses to hide
        screen.await<RecordProgressUiState.Open> { it.showDiscardDialog }
        assertTrue(screen.effects.isEmpty())
        screen.vm.onKeepEditing()
        screen.await<RecordProgressUiState.Open> { !it.showDiscardDialog && it.typed == "4" }
        screen.vm.onDismiss()
        screen.vm.onDiscard()
        screen.awaitEffect()
        assertEquals(listOf(RecordProgressEffect.Close), screen.effects)
        assertEquals(listOf("0"), progress())
    }

    @Test fun anUnchangedScreenClosesDirectlyAndOnlyOnce() = runBlocking {
        create()
        val screen = show()
        screen.await<RecordProgressUiState.Open>()
        screen.vm.onDismiss()
        screen.vm.onDismiss()
        screen.awaitEffect()
        delay(100)
        assertEquals(listOf(RecordProgressEffect.Close), screen.effects)
    }

    @Test fun clearingTheViewModelMidSaveStillCommitsAndNeverReportsToTheDepartedScreen() = runBlocking {
        at("2026-10-12T10:00:00Z") // Monday
        create(frequency = Frequency.WEEKLY)
        create(name = "Reading") // daily: its period will elapse while the weekly one stays current
        val gate = CompletableDeferred<Unit>()
        repository.saveGate = gate
        val store = ViewModelStore()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T = viewModel() as T
        }
        val screen = show(ViewModelProvider.create(store, factory)[RecordProgressViewModel::class])
        screen.await<RecordProgressUiState.Open>()
        screen.vm.onTotalChange("12")
        screen.vm.onSave()
        screen.await<RecordProgressUiState.Open> { it.isSaving }
        screen.vm.onDismiss() // leaving while saving needs no confirmation
        screen.awaitEffect()
        store.clear()
        at("2026-10-13T00:00:01Z")
        gate.complete(Unit)
        withTimeout(15_000) { runner.isBusy(CommandRunner.saveProgressKey(1)).first { !it } }
        delay(100)
        assertEquals("12", fx.strings("SELECT progress FROM occurrences WHERE habitId = 1").single())
        assertEquals("the save's catch-up also recorded the other habit's miss", 1L, fx.count("SELECT COUNT(*) FROM notification_events WHERE habitId = 2"))
        assertEquals(listOf(RecordProgressEffect.Close), screen.effects)
    }

    @Test fun aPeriodThatEndsWhileOpenShowsItsResultAndOnlyAnExplicitChoiceMovesTheText() = runBlocking {
        create()
        val handle = handle()
        val screen = show(viewModel(handle))
        screen.await<RecordProgressUiState.Open>()
        screen.vm.onTotalChange("12")
        at("2026-10-12T00:00:00Z")
        fx.repository.reconcile()
        val closed = screen.await<RecordProgressUiState.Closed> { it.currentOccurrenceId != null }
        assertEquals("12", closed.retained)
        assertEquals(OccurrenceResult.MISS, closed.result.result)
        assertEquals("0", closed.result.finalTotalText)
        assertEquals(1L, handle.get<Long>(KEY_OCCURRENCE))

        screen.vm.onRecordForCurrentPeriod()
        val open = screen.await<RecordProgressUiState.Open> { it.typed == "12" && it.isDirty }
        assertNull(open.error)
        assertEquals(2L, handle.get<Long>(KEY_OCCURRENCE))
        assertEquals("choosing the period saves nothing", listOf("0", "0"), progress())
        assertEquals(0, repository.saves.get())

        screen.vm.onSave()
        screen.awaitEffect()
        assertEquals(listOf("0", "12"), progress())
    }

    @Test fun aSaveAfterTheEndWithNoTickerShowsTheClosedStateAndKeepsTheText() = runBlocking {
        create()
        val screen = show()
        screen.await<RecordProgressUiState.Open>()
        screen.vm.onTotalChange("12")
        at("2026-10-12T00:00:00Z") // nothing has caught up yet
        screen.vm.onSave()
        val closed = screen.await<RecordProgressUiState.Closed>()
        assertEquals("12", closed.retained)
        assertTrue(screen.effects.isEmpty())
        assertEquals(listOf("0", "0"), progress())
        screen.vm.onDismiss()
        screen.awaitEffect()
        assertEquals("a closed draft leaves without asking", listOf(RecordProgressEffect.Close), screen.effects)
    }

    @Test fun aClosedCustomPeriodWithNothingDueShowsTheNextStart() = runBlocking {
        create(frequency = Frequency.CUSTOM, weekdays = Weekdays.maskOf(DayOfWeek.SUNDAY, DayOfWeek.WEDNESDAY))
        val screen = show()
        screen.await<RecordProgressUiState.Open>()
        screen.vm.onTotalChange("5")
        at("2026-10-12T09:00:00Z") // Monday
        screen.vm.onSave()
        val closed = screen.await<RecordProgressUiState.Closed>()
        assertNull(closed.currentOccurrenceId)
        assertTrue(closed.noOccurrenceToday)
        assertEquals(Instant.parse("2026-10-14T00:00:00Z"), closed.nextStartsAt)
        screen.vm.onRecordForCurrentPeriod()
        delay(100)
        assertTrue(screen.state is RecordProgressUiState.Closed)
    }

    @Test fun enteringWithNothingOpenShowsTheNextStartAndBindsNothing() = runBlocking {
        create(frequency = Frequency.WEEKLY) // created on a Sunday: the first week starts Monday
        val handle = handle()
        val state = show(viewModel(handle)).await<RecordProgressUiState.NoOpenPeriod>()
        assertEquals(Instant.parse("2026-10-12T00:00:00Z"), state.nextStartsAt)
        assertNull(handle.get<Long>(KEY_OCCURRENCE))
    }

    @Test fun aMissingHabitIsUnavailable() = runBlocking {
        show(viewModel(handle(habitId = 99))).await<RecordProgressUiState.Unavailable>()
        Unit
    }

    @Test fun aReadFailureIsItsOwnStateAndRetryReadsAgain() = runBlocking {
        create()
        repository.failRead.set(true)
        val screen = show()
        screen.await<RecordProgressUiState.ReadError>()
        repository.failRead.set(false)
        screen.vm.onRetry()
        screen.await<RecordProgressUiState.Open>()
        Unit
    }

    @Test fun aRestoredInvalidDraftComesBackUnchangedWithItsErrorRecomputed() = runBlocking {
        create()
        val screen = show(viewModel(handle(extra = arrayOf(KEY_TYPED to "1,2.3", KEY_OCCURRENCE to 1L))))
        val open = screen.await<RecordProgressUiState.Open>()
        assertEquals("1,2.3", open.typed)
        assertEquals(DecimalError.NOT_A_NUMBER, open.error)
        assertTrue(open.isDirty)
    }

    @Test fun anIntentionallyEmptiedRestoredFieldIsNotRefilledFromRoom() = runBlocking {
        create()
        fx.repository.saveProgress(1, 1, "7", Locale.US)
        val open = show(viewModel(handle(extra = arrayOf(KEY_TYPED to "", KEY_OCCURRENCE to 1L)))).await<RecordProgressUiState.Open>()
        assertEquals("", open.typed)
        assertEquals(DecimalError.EMPTY, open.error)
    }

    @Test fun aDraftRestoredAfterItsPeriodEndedStaysBoundToThatPeriod() = runBlocking {
        create()
        at("2026-10-12T08:00:00Z") // the process was dead across midnight; nothing has caught up
        val handle = handle(extra = arrayOf(KEY_TYPED to "9", KEY_OCCURRENCE to 1L))
        val screen = show(viewModel(handle))
        val closed = screen.await<RecordProgressUiState.Closed>()
        assertEquals("9", closed.retained)
        assertEquals(2L, closed.currentOccurrenceId)
        assertEquals(1L, handle.get<Long>(KEY_OCCURRENCE))
        screen.vm.onSave() // no Save is offered here, and an event that arrives anyway cannot reach the new period
        delay(200)
        assertEquals(listOf("0", "0"), progress())
    }

    @Test fun aClockMovedBackShowsThatTheBoundPeriodIsNotOpenNow() = runBlocking {
        create()
        at("2026-10-10T20:00:00Z")
        val state = show(viewModel(handle(extra = arrayOf(KEY_TYPED to "9", KEY_OCCURRENCE to 1L)))).await<RecordProgressUiState.NotOpenNow>()
        assertEquals(Instant.parse("2026-10-11T00:00:00Z"), state.nextStartsAt)
    }
}
