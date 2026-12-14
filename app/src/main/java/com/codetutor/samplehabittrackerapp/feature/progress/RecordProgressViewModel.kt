package com.codetutor.samplehabittrackerapp.feature.progress

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetutor.samplehabittrackerapp.core.lifecycle.ForegroundCoordinator
import com.codetutor.samplehabittrackerapp.core.ui.DecimalFormatter
import com.codetutor.samplehabittrackerapp.core.work.CommandResult
import com.codetutor.samplehabittrackerapp.core.work.ProgressCommands
import com.codetutor.samplehabittrackerapp.core.work.Submission
import com.codetutor.samplehabittrackerapp.domain.model.Occurrence
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceStatus
import com.codetutor.samplehabittrackerapp.domain.model.ProgressReadModel
import com.codetutor.samplehabittrackerapp.domain.model.SaveProgressResult
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.rules.FieldResult
import com.codetutor.samplehabittrackerapp.domain.rules.HabitInputValidator
import com.codetutor.samplehabittrackerapp.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi

sealed interface ProgressUiState {
    data object Loading : ProgressUiState
    data object ReadError : ProgressUiState
    data object Unavailable : ProgressUiState
    data class Open(val data: ProgressReadModel, val bound: Occurrence, val typed: String, val invalid: Boolean,
                    val dirty: Boolean, val saving: Boolean, val saveFailed: Boolean, val discard: Boolean) : ProgressUiState
    data class Late(val data: ProgressReadModel, val bound: Occurrence, val typed: String, val discard: Boolean) : ProgressUiState
}
sealed interface ProgressEffect { data object Saved : ProgressEffect; data object Closed : ProgressEffect }

@HiltViewModel
class RecordProgressViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val repository: HabitRepository,
    private val coordinator: ForegroundCoordinator,
    private val commands: ProgressCommands,
    private val validator: HabitInputValidator,
    private val formatter: DecimalFormatter,
) : ViewModel() {
    private val habitId: Long = checkNotNull(saved[Routes.ARG_HABIT_ID])
    private val restored = saved.contains(KEY_ID) && saved.contains(KEY_TYPED)
    private val reads = MutableStateFlow(0)
    private val data = MutableStateFlow<ProgressReadModel?>(null)
    private val loading = MutableStateFlow(true)
    private val error = MutableStateFlow(false)
    private val late = MutableStateFlow(restored)
    private val invalidAttempt = MutableStateFlow(restored)
    private val failed = MutableStateFlow(false)
    private val discard = MutableStateFlow(false)
    private val effectsChannel = Channel<ProgressEffect>(Channel.BUFFERED)
    val effects = effectsChannel.receiveAsFlow()
    private val id = saved.getStateFlow<Long?>(KEY_ID, null)
    private val typed = saved.getStateFlow(KEY_TYPED, "")

    private data class Flags(val loading: Boolean, val error: Boolean, val late: Boolean, val invalid: Boolean, val failed: Boolean, val discard: Boolean)
    private val flags = combine(loading, error, late, invalidAttempt, failed, discard) { values ->
        Flags(values[0], values[1], values[2], values[3], values[4], values[5])
    }
    val uiState: StateFlow<ProgressUiState> = combine(data, typed, flags, commands.saving(habitId), id) { snapshot, text, flags, saving, boundId ->
        when {
            flags.loading -> ProgressUiState.Loading
            flags.error -> ProgressUiState.ReadError
            snapshot == null || snapshot.boundOccurrence == null -> ProgressUiState.Unavailable
            snapshot.boundOccurrence.occurrenceId != boundId -> ProgressUiState.Loading
            snapshot.boundOccurrence.status == OccurrenceStatus.CANCELLED -> ProgressUiState.Unavailable
            flags.late && snapshot.boundOccurrence.status == OccurrenceStatus.FINALIZED -> ProgressUiState.Late(snapshot, snapshot.boundOccurrence, text, flags.discard)
            else -> ProgressUiState.Open(snapshot, snapshot.boundOccurrence, text,
                flags.invalid && validator.validateProgress(text, Locale.getDefault()) is FieldResult.Invalid,
                text != formatter.format(snapshot.boundOccurrence.progress), saving, flags.failed, flags.discard)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ProgressUiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun load() {
        viewModelScope.launch {
            reads.flatMapLatest {
                flow {
                    loading.value = true; error.value = false
                    coordinator.awaitCatchUp()
                    emit(Unit)
                }.catch { e -> if (e is CancellationException) throw e; error.value = true; loading.value = false }
            }.collectLatest {
                id.flatMapLatest { occurrenceId -> repository.observeProgress(habitId, occurrenceId) }
                    .catch { e -> if (e is CancellationException) throw e; error.value = true; loading.value = false }
                    .collect { snapshot ->
                        if (id.value == null && snapshot?.boundOccurrence != null) {
                            saved[KEY_TYPED] = formatter.format(snapshot.boundOccurrence.progress)
                            saved[KEY_ID] = snapshot.boundOccurrence.occurrenceId
                        }
                        data.value = snapshot
                        loading.value = false
                    }
            }
        }
    }
    init { load() }
    fun retryRead() { reads.value++ }
    fun onText(value: String) { saved[KEY_TYPED] = value; failed.value = false }
    fun save() {
        val current = uiState.value as? ProgressUiState.Open ?: return
        if (validator.validateProgress(current.typed, Locale.getDefault()) is FieldResult.Invalid) { invalidAttempt.value = true; return }
        failed.value = false
        val submission = commands.save(habitId, current.bound.occurrenceId, current.typed, Locale.getDefault())
        if (submission !is Submission.Accepted) return
        viewModelScope.launch {
            when (val result = submission.ticket.await()) {
                is CommandResult.Failure -> failed.value = true
                is CommandResult.Success -> when (result.value) {
                    SaveProgressResult.Saved -> effectsChannel.send(ProgressEffect.Saved)
                    is SaveProgressResult.Late, SaveProgressResult.NoCurrentOccurrence -> late.value = true
                    is SaveProgressResult.Invalid -> invalidAttempt.value = true
                    SaveProgressResult.Unavailable -> { data.value = null }
                }
            }
        }
    }
    fun rebind() {
        val current = (uiState.value as? ProgressUiState.Late)?.data?.currentOccurrence ?: return
        saved[KEY_ID] = current.occurrenceId
        late.value = false; failed.value = false; invalidAttempt.value = false
    }
    fun close() {
        val dirty = when (val state = uiState.value) {
            is ProgressUiState.Open -> state.dirty && !state.saving
            is ProgressUiState.Late -> false
            else -> false
        }
        if (dirty) discard.value = true else effectsChannel.trySend(ProgressEffect.Closed)
    }
    fun keepEditing() { discard.value = false }
    fun discard() { discard.value = false; effectsChannel.trySend(ProgressEffect.Closed) }
    companion object { const val KEY_TYPED = "progress.typed"; const val KEY_ID = "progress.occurrenceId" }
}
