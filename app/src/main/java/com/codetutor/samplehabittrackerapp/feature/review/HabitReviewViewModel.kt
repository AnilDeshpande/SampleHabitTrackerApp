package com.codetutor.samplehabittrackerapp.feature.review

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetutor.samplehabittrackerapp.core.lifecycle.ForegroundCoordinator
import com.codetutor.samplehabittrackerapp.core.ui.DecimalFormatter
import com.codetutor.samplehabittrackerapp.core.work.CommandResult
import com.codetutor.samplehabittrackerapp.core.work.ProgressCommands
import com.codetutor.samplehabittrackerapp.core.work.Submission
import com.codetutor.samplehabittrackerapp.domain.model.CurrentStatus
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.rules.HabitReviewSelector
import com.codetutor.samplehabittrackerapp.domain.rules.HabitReviewSelection
import com.codetutor.samplehabittrackerapp.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HabitReviewViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: HabitRepository,
    private val coordinator: ForegroundCoordinator,
    private val formatter: DecimalFormatter,
    private val commands: ProgressCommands,
) : ViewModel() {
    val habitId: Long = checkNotNull(savedState[Routes.ARG_HABIT_ID])
    private val reads = MutableStateFlow(0)
    private val ackFailed = MutableStateFlow(false)
    private val ackCommitted = MutableStateFlow(false)
    private val ackInFlight = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState = reads.flatMapLatest {
        flow {
            emit(HabitReviewUiState.Loading)
            emitAll(combine(repository.observeHistory(habitId), ackFailed, ackCommitted) { history, failed, committed ->
                val selection = HabitReviewSelector().select(history)
                if (selection is HabitReviewSelection.Unavailable || history == null) HabitReviewUiState.Unavailable else {
                    val habit = history.habit
                    val current = habit.status as? CurrentStatus.InProgress
                    val progress = current?.let { formatter.format(it.progress) }
                    val target = current?.let { formatter.format(it.target) }
                    val fraction = current?.let { (it.progress.toDouble() / it.target.toDouble()).coerceIn(0.0, 1.0).toFloat() } ?: 0f
                    if (selection is HabitReviewSelection.NoFinalizedResults) HabitReviewUiState.Empty(habit.name, habit.frequency, habit.unit, progress, target, fraction, current != null, failed)
                    else HabitReviewUiState.History(
                        habit.name, habit.frequency, habit.unit, habit.activeRun, habit.successStreak, progress, target,
                        fraction, current != null,
                        committed && habit.unacknowledgedMisses == 0 && history.occurrences.any { it.result == OccurrenceResult.MISS }, failed,
                        history.occurrences.map { occurrence -> ReviewRow(
                            occurrence.startLocalDate.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())),
                            "${formatter.format(occurrence.progress)} / ${formatter.format(occurrence.effectiveTarget)} ${habit.unit}",
                            if (occurrence.result == OccurrenceResult.SUCCESS) "success" else "missed",
                            occurrence.pointsEffect, occurrence.result == OccurrenceResult.SUCCESS,
                        ) },
                    )
                }
            }.catch { failure -> if (failure is CancellationException) throw failure; emit(HabitReviewUiState.ReadError) })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitReviewUiState.Loading)

    init { acknowledge() }
    fun retry() { reads.value++ }
    fun acknowledge() {
        if (ackInFlight.value) return
        ackInFlight.value = true
        viewModelScope.launch {
            try {
                while (true) {
                    when (val submission = commands.acknowledge(habitId) { coordinator.awaitCatchUp() }) {
                        is Submission.Accepted -> {
                            when (submission.ticket.await()) {
                                is CommandResult.Success -> { ackCommitted.value = true; ackFailed.value = false }
                                is CommandResult.Failure -> ackFailed.value = true
                            }
                            break
                        }
                        Submission.Busy -> commands.acknowledging(habitId).first { !it }
                    }
                }
            } catch (failure: CancellationException) { throw failure }
            catch (failure: Exception) { ackFailed.value = true }
            finally { ackInFlight.value = false }
        }
    }
}
