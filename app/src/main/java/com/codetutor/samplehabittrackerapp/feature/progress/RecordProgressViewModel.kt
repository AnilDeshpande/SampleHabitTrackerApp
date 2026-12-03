package com.codetutor.samplehabittrackerapp.feature.progress

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetutor.samplehabittrackerapp.core.lifecycle.ForegroundCoordinator
import com.codetutor.samplehabittrackerapp.core.time.Clock
import com.codetutor.samplehabittrackerapp.core.time.snapshot
import com.codetutor.samplehabittrackerapp.core.ui.DecimalFormatter
import com.codetutor.samplehabittrackerapp.core.work.CommandResult
import com.codetutor.samplehabittrackerapp.core.work.CommandRunner
import com.codetutor.samplehabittrackerapp.core.work.Submission
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.model.Habit
import com.codetutor.samplehabittrackerapp.domain.model.Occurrence
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import com.codetutor.samplehabittrackerapp.domain.model.ProgressData
import com.codetutor.samplehabittrackerapp.domain.model.Weekdays
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.repository.SaveProgressResult
import com.codetutor.samplehabittrackerapp.domain.rules.FieldResult
import com.codetutor.samplehabittrackerapp.domain.rules.HabitInputValidator
import com.codetutor.samplehabittrackerapp.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch

/**
 * Record progress for one habit. The draft is two restorable values: the raw text and the id of the
 * period it was typed for. Both are written together on the first load, and the id changes afterwards
 * only when the user chooses to record for the current period, so a draft is never silently moved to
 * another period. Everything else is derived from Room, the clock and the locale.
 *
 * Saving goes through the application-scoped [CommandRunner]: leaving cancels only the wait.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RecordProgressViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: HabitRepository,
    private val coordinator: ForegroundCoordinator,
    private val runner: CommandRunner,
    private val validator: HabitInputValidator,
    private val formatter: DecimalFormatter,
    private val clock: Clock,
) : ViewModel() {

    private sealed interface Read {
        data object Pending : Read
        data object Failed : Read
        data class Loaded(val data: ProgressData) : Read
    }

    /** State that belongs to this screen instance only: never saved. */
    private data class Transient(val showErrors: Boolean, val failed: Boolean, val discardDialog: Boolean)

    private val habitId: Long = savedState.get<Long>(Routes.ARG_HABIT_ID) ?: NO_HABIT
    private val key = CommandRunner.saveProgressKey(habitId)

    // Read before any getStateFlow, which would add the keys.
    private val restoredDraft = savedState.get<Long>(KEY_OCCURRENCE) != null

    private val transient = MutableStateFlow(Transient(showErrors = false, failed = false, discardDialog = false))
    private val reads = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }
    private var lastReadFailed = false
    private var leaving = false

    private val _effects = Channel<RecordProgressEffect>(Channel.BUFFERED)
    val effects: Flow<RecordProgressEffect> = _effects.receiveAsFlow()

    private val readFlow: Flow<Read> = reads.flatMapLatest {
        flow {
            if (lastReadFailed) emit(Read.Pending)
            lastReadFailed = false
            // Catch up before reading, so an elapsed period is never shown as still open.
            coordinator.awaitCatchUp()
            emitAll(
                savedState.getStateFlow<Long?>(KEY_OCCURRENCE, null).flatMapLatest { boundId ->
                    repository.observeProgress(habitId, boundId).transform { data ->
                        // The first current period binds the draft; the new id restarts this read.
                        if (boundId == null && data is ProgressData.Open) bind(data.occurrence) else emit(Read.Loaded(data) as Read)
                    }
                },
            )
        }.catch { failure ->
            if (failure is CancellationException) throw failure
            lastReadFailed = true
            emit(Read.Failed)
        }
    }

    val uiState: StateFlow<RecordProgressUiState> = combine(
        readFlow,
        savedState.getStateFlow(KEY_TYPED, ""),
        transient,
        runner.isBusy(key),
        ::buildState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RecordProgressUiState.Loading)

    fun onTotalChange(value: String) {
        savedState[KEY_TYPED] = value
        transient.value = transient.value.copy(failed = false)
    }

    fun onSave() {
        if (leaving) return
        val occurrenceId = savedState.get<Long>(KEY_OCCURRENCE) ?: return
        val raw = savedState.get<String>(KEY_TYPED).orEmpty()
        val locale = Locale.getDefault()
        if (validator.validateProgress(raw, locale) is FieldResult.Invalid) {
            transient.value = transient.value.copy(showErrors = true)
            return
        }
        transient.value = transient.value.copy(failed = false)
        val submission = runner.submit(key) { repository.saveProgress(habitId, occurrenceId, raw, locale) }
        if (submission !is Submission.Accepted) return // a duplicate tap while one is already in flight
        viewModelScope.launch {
            when (val outcome = submission.ticket.await()) {
                is CommandResult.Failure -> transient.value = transient.value.copy(failed = true)
                is CommandResult.Success -> when (outcome.value) {
                    SaveProgressResult.Saved -> leave(RecordProgressEffect.Saved)
                    is SaveProgressResult.InvalidInput -> transient.value = transient.value.copy(showErrors = true)
                    // The rejected save committed its catch-up, so Room now shows why: closed, not open or gone.
                    is SaveProgressResult.PeriodClosed, SaveProgressResult.NotOpenNow, SaveProgressResult.Unavailable -> Unit
                }
            }
        }
    }

    /** Binds the retained text to the period open now. Nothing is saved until Save is tapped. */
    fun onRecordForCurrentPeriod() {
        val closed = uiState.value as? RecordProgressUiState.Closed ?: return
        val current = closed.currentOccurrenceId ?: return
        transient.value = Transient(showErrors = false, failed = false, discardDialog = false)
        savedState[KEY_OCCURRENCE] = current
    }

    /** Back, Close, swipe and scrim: unsaved input asks first; everything else leaves. */
    fun onDismiss() {
        if (leaving) return
        val open = uiState.value as? RecordProgressUiState.Open
        if (open?.asksBeforeLeaving == true) {
            transient.value = transient.value.copy(discardDialog = true)
        } else {
            leave(RecordProgressEffect.Close)
        }
    }

    fun onKeepEditing() {
        transient.value = transient.value.copy(discardDialog = false)
    }

    fun onDiscard() {
        transient.value = transient.value.copy(discardDialog = false)
        leave(RecordProgressEffect.Close)
    }

    fun onRetry() {
        reads.tryEmit(Unit)
    }

    private fun leave(effect: RecordProgressEffect) {
        if (leaving) return
        leaving = true
        _effects.trySend(effect)
    }

    private fun bind(occurrence: Occurrence) {
        savedState[KEY_TYPED] = prefill(occurrence, Locale.getDefault())
        savedState[KEY_OCCURRENCE] = occurrence.occurrenceId
    }

    /** The saved total as the field shows it: empty while nothing has been recorded. */
    private fun prefill(occurrence: Occurrence, locale: Locale): String =
        if (occurrence.progress.signum() == 0) "" else formatter.format(occurrence.progress, locale)

    private fun buildState(read: Read, typed: String, screen: Transient, saving: Boolean): RecordProgressUiState {
        val data = when (read) {
            Read.Pending -> return RecordProgressUiState.Loading
            Read.Failed -> return RecordProgressUiState.ReadError
            is Read.Loaded -> read.data
        }
        val locale = Locale.getDefault()
        return when (data) {
            is ProgressData.Open -> {
                val dirty = typed != prefill(data.occurrence, locale)
                val showError = screen.showErrors || (restoredDraft && dirty)
                RecordProgressUiState.Open(
                    name = data.habit.name,
                    period = data.occurrence.toPeriod(),
                    targetText = formatter.format(data.occurrence.effectiveTarget, locale),
                    unit = data.habit.unit,
                    typed = typed,
                    error = if (showError) (validator.validateProgress(typed, locale) as? FieldResult.Invalid)?.error else null,
                    submission = when {
                        saving -> ProgressSubmission.Saving
                        screen.failed -> ProgressSubmission.Failed
                        else -> ProgressSubmission.Idle
                    },
                    isDirty = dirty,
                    showDiscardDialog = screen.discardDialog,
                )
            }
            is ProgressData.Closed -> RecordProgressUiState.Closed(
                period = data.occurrence.toPeriod(),
                result = ClosedResultUi(
                    finalTotalText = formatter.format(data.occurrence.progress, locale),
                    targetText = formatter.format(data.occurrence.effectiveTarget, locale),
                    unit = data.habit.unit,
                    result = data.occurrence.result ?: OccurrenceResult.MISS,
                    pointsMagnitude = abs(data.occurrence.pointsEffect),
                ),
                retained = typed,
                currentOccurrenceId = data.current?.occurrenceId,
                noOccurrenceToday = data.current == null && data.habit.isOffToday(),
                nextStartsAt = data.nextStartsAt,
            )
            is ProgressData.NoOpenPeriod -> RecordProgressUiState.NoOpenPeriod(data.habit.isOffToday(), data.nextStartsAt)
            is ProgressData.NotOpenNow -> RecordProgressUiState.NotOpenNow(data.nextStartsAt)
            ProgressData.Unavailable -> RecordProgressUiState.Unavailable
        }
    }

    private fun Habit.isOffToday(): Boolean =
        frequency == Frequency.CUSTOM && !Weekdays.contains(selectedWeekdays, clock.snapshot().localDate.dayOfWeek)

    private fun Occurrence.toPeriod() =
        PeriodUi(startLocalDate, endLocalDate, Instant.ofEpochMilli(endExclusiveEpochMillis))

    companion object {
        const val KEY_TYPED = "progress.typed"
        const val KEY_OCCURRENCE = "progress.occurrenceId"
        private const val NO_HABIT = -1L
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
