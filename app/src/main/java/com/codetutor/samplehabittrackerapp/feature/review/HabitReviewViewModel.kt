package com.codetutor.samplehabittrackerapp.feature.review

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetutor.samplehabittrackerapp.core.lifecycle.ForegroundCoordinator
import com.codetutor.samplehabittrackerapp.core.ui.DecimalFormatter
import com.codetutor.samplehabittrackerapp.domain.model.CurrentStatus
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.rules.HabitReviewSelection
import com.codetutor.samplehabittrackerapp.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface HabitReviewUiState {
    data object Loading : HabitReviewUiState
    data object ReadError : HabitReviewUiState
    data object Unavailable : HabitReviewUiState
    data object HistoryUnavailable : HabitReviewUiState
    data class Empty(
        val name: String, val frequency: Frequency, val unit: String,
        val progress: String?, val target: String?, val progressFraction: Float, val canTrack: Boolean,
    ) : HabitReviewUiState
}

@HiltViewModel
class HabitReviewViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: HabitRepository,
    coordinator: ForegroundCoordinator,
    private val formatter: DecimalFormatter,
) : ViewModel() {
    val habitId: Long = checkNotNull(savedState[Routes.ARG_HABIT_ID])
    private val reads = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState = reads.flatMapLatest {
        flow {
            emit(HabitReviewUiState.Loading)
            emitAll(repository.observeHabitReview(habitId).map { selection ->
                when (selection) {
                    HabitReviewSelection.Unavailable -> HabitReviewUiState.Unavailable
                    HabitReviewSelection.HistoryUnavailable -> HabitReviewUiState.HistoryUnavailable
                    is HabitReviewSelection.NoFinalizedResults -> {
                        val habit = selection.habit
                        val current = habit.status as? CurrentStatus.InProgress
                        HabitReviewUiState.Empty(
                            name = habit.name, frequency = habit.frequency, unit = habit.unit,
                            progress = current?.let { formatter.format(it.progress, Locale.getDefault()) },
                            target = current?.let { formatter.format(it.target, Locale.getDefault()) },
                            progressFraction = current?.let {
                                (it.progress.toDouble() / it.target.toDouble()).coerceIn(0.0, 1.0).toFloat()
                            } ?: 0f,
                            canTrack = selection.canTrack,
                        )
                    }
                }
            }.catch { failure ->
                if (failure is CancellationException) throw failure
                emit(HabitReviewUiState.ReadError)
            })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitReviewUiState.Loading)

    init { coordinator.requestCatchUp() }
    fun retry() { reads.value++ }
}
