package com.codetutor.samplehabittrackerapp.feature.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetutor.samplehabittrackerapp.core.lifecycle.ForegroundCoordinator
import com.codetutor.samplehabittrackerapp.core.ui.DecimalFormatter
import com.codetutor.samplehabittrackerapp.core.time.Clock
import com.codetutor.samplehabittrackerapp.core.work.CommandRunner
import com.codetutor.samplehabittrackerapp.core.work.CommandResult
import com.codetutor.samplehabittrackerapp.core.work.Submission
import com.codetutor.samplehabittrackerapp.domain.rules.retirementSecondsRemaining
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Observes the durable overview. A failed read becomes [OverviewUiState.ReadError], never an empty
 * state, and [retry] reads again. Opening the overview asks the one foreground pipeline for catch-up.
 */
@HiltViewModel
class OverviewViewModel @Inject constructor(
    private val repository: HabitRepository,
    coordinator: ForegroundCoordinator,
    private val formatter: DecimalFormatter,
    private val clock: Clock,
    private val runner: CommandRunner,
) : ViewModel() {

    private val undoFailures = MutableStateFlow<Set<Long>>(emptySet())
    private val ticks = flow { while (true) { emit(clock.now().toEpochMilli()); delay(1_000) } }
    private val reads = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<OverviewUiState> = reads
        .flatMapLatest {
            flow {
                emit(OverviewUiState.Loading)
                emitAll(
                    combine(repository.observeOverview(), ticks, undoFailures) { overview, _, failures ->
                        val now = clock.now().toEpochMilli()
                        val content = overview.toUiState(formatter, Locale.getDefault())
                        content.copy(pendingRetirements = content.pendingRetirements.map { row ->
                            row.copy(secondsRemaining = retirementSecondsRemaining(row.deadlineEpochMillis - now), undoFailed = row.habitId in failures)
                        }) as OverviewUiState
                    }
                        .catch { failure ->
                            if (failure is CancellationException) throw failure
                            emit(OverviewUiState.ReadError)
                        },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), OverviewUiState.Loading)

    init {
        coordinator.requestCatchUp()
    }

    fun onUndo(habitId: Long) {
        val submission = runner.submit(CommandRunner.retirementUndoKey(habitId)) { repository.undoRetirement(habitId) }
        if (submission is Submission.Accepted) {
            undoFailures.update { it - habitId }
            viewModelScope.launch {
                if (submission.ticket.await() is CommandResult.Failure) undoFailures.update { it + habitId }
            }
        }
    }

    fun onRetry() {
        reads.tryEmit(Unit)
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
