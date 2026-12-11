package com.codetutor.samplehabittrackerapp.feature.retired

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetutor.samplehabittrackerapp.core.lifecycle.ForegroundCoordinator
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.domain.rules.RetiredHabitsSelection
import com.codetutor.samplehabittrackerapp.domain.rules.RetiredHabitsSelector
import dagger.hilt.android.lifecycle.HiltViewModel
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

/**
 * Retired habits has no restorable input, so this ViewModel takes no `SavedStateHandle` (LLD). Opening the
 * screen asks for catch-up, so a pending retirement whose deadline has passed is settled and read as retired.
 */
@HiltViewModel
class RetiredHabitsViewModel @Inject constructor(
    private val repository: HabitRepository,
    coordinator: ForegroundCoordinator,
) : ViewModel() {
    private val selector = RetiredHabitsSelector()
    private val reads = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState = reads.flatMapLatest {
        flow {
            emit(RetiredHabitsUiState.Loading)
            emitAll(
                repository.observeRetiredHabits().map { retired ->
                    when (selector.select(retired)) {
                        RetiredHabitsSelection.Empty -> RetiredHabitsUiState.Empty
                        is RetiredHabitsSelection.RetainedListUnavailable -> RetiredHabitsUiState.RetainedListUnavailable
                    }
                }.catch { failure ->
                    if (failure is CancellationException) throw failure
                    emit(RetiredHabitsUiState.ReadError)
                },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RetiredHabitsUiState.Loading)

    init { coordinator.requestCatchUp() }

    fun retry() { reads.value++ }
}
