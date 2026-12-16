package com.codetutor.samplehabittrackerapp.feature.retirement

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codetutor.samplehabittrackerapp.core.work.CommandResult
import com.codetutor.samplehabittrackerapp.core.work.CommandRunner
import com.codetutor.samplehabittrackerapp.core.work.Submission
import com.codetutor.samplehabittrackerapp.domain.repository.HabitRepository
import com.codetutor.samplehabittrackerapp.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface RetirementState {
    data object Loading : RetirementState
    data object ReadError : RetirementState
    data class Confirm(val name: String, val busy: Boolean = false, val failed: Boolean = false) : RetirementState
}

@HiltViewModel
class RetireHabitViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: HabitRepository,
    private val runner: CommandRunner,
) : ViewModel() {
    private val habitId: Long = checkNotNull(savedState[Routes.ARG_HABIT_ID])
    private val mutableState = MutableStateFlow<RetirementState>(RetirementState.Loading)
    val state = mutableState.asStateFlow()
    private val closeEvents = Channel<Unit>(Channel.CONFLATED)
    val close = closeEvents.receiveAsFlow()
    private var readJob: Job? = null
    private var closing = false

    init { retryRead() }

    fun retryRead() {
        readJob?.cancel()
        mutableState.value = RetirementState.Loading
        readJob = viewModelScope.launch {
            try {
                repository.observeOverview().collect { overview ->
                    val habit = overview.habits.firstOrNull { it.habitId == habitId }
                    if (habit == null) closeOnce()
                    else {
                        val old = mutableState.value as? RetirementState.Confirm
                        mutableState.value = RetirementState.Confirm(habit.name, old?.busy ?: false, old?.failed ?: false)
                    }
                }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Throwable) { mutableState.value = RetirementState.ReadError }
        }
    }

    fun confirm() {
        val current = state.value as? RetirementState.Confirm ?: return
        if (current.busy) return
        val submission = runner.submit(CommandRunner.retirementConfirmKey(habitId)) { repository.confirmRetirement(habitId) }
        if (submission is Submission.Accepted) {
            mutableState.value = current.copy(busy = true, failed = false)
            viewModelScope.launch {
                when (submission.ticket.await()) {
                    is CommandResult.Success -> closeOnce()
                    is CommandResult.Failure -> {
                        val latest = state.value as? RetirementState.Confirm
                        if (latest != null) mutableState.value = latest.copy(busy = false, failed = true)
                    }
                }
            }
        }
    }

    private fun closeOnce() {
        if (!closing) { closing = true; closeEvents.trySend(Unit) }
    }
}
