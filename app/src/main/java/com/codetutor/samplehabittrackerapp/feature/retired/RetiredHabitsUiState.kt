package com.codetutor.samplehabittrackerapp.feature.retired

/** What the Retired habits destination shows. Derived from the durable read; never saved or restored. */
sealed interface RetiredHabitsUiState {
    data object Loading : RetiredHabitsUiState
    data object ReadError : RetiredHabitsUiState

    /** S117: there are no retired habits. */
    data object Empty : RetiredHabitsUiState

    /** Plan D1: at least one habit is retired, but the retained list is a later increment. Offers no tracking controls. */
    data object RetainedListUnavailable : RetiredHabitsUiState
}
