package com.codetutor.samplehabittrackerapp.feature.review

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codetutor.samplehabittrackerapp.R
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import kotlinx.coroutines.delay

@Composable
fun HabitReviewRoute(onBack: () -> Unit, onRecordProgress: (Long) -> Unit, viewModel: HabitReviewViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HabitReviewScreen(state, onBack, viewModel::retry, { onRecordProgress(viewModel.habitId) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitReviewScreen(state: HabitReviewUiState, onBack: () -> Unit, onRetry: () -> Unit, onRecordProgress: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.review_title)) }, navigationIcon = {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) }
    }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp)) {
            when (state) {
                HabitReviewUiState.Loading -> {
                    var show by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { delay(300); show = true }
                    val loadingDescription = stringResource(R.string.review_loading)
                    if (show) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).semantics { contentDescription = loadingDescription })
                }
                HabitReviewUiState.ReadError -> {
                    Text(stringResource(R.string.review_read_error), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.action_try_again)) }
                }
                HabitReviewUiState.Unavailable -> Text(stringResource(R.string.review_unavailable))
                HabitReviewUiState.HistoryUnavailable -> Text(stringResource(R.string.review_history_unavailable))
                is HabitReviewUiState.Empty -> {
                    Text(state.name, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(when (state.frequency) {
                        Frequency.DAILY -> R.string.frequency_daily
                        Frequency.WEEKLY -> R.string.frequency_weekly
                        Frequency.FORTNIGHTLY -> R.string.frequency_fortnightly
                        Frequency.MONTHLY -> R.string.frequency_monthly
                        Frequency.CUSTOM -> R.string.frequency_custom
                    }), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(28.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp)) {
                            if (state.progress != null && state.target != null) {
                                Text(stringResource(if (state.frequency == Frequency.DAILY || state.frequency == Frequency.CUSTOM) R.string.review_today else R.string.review_current_period), style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(12.dp))
                                Text(stringResource(R.string.review_progress, state.progress, state.target, state.unit), style = MaterialTheme.typography.titleLarge)
                                Spacer(Modifier.height(16.dp))
                                LinearProgressIndicator(progress = { state.progressFraction }, modifier = Modifier.fillMaxWidth())
                                if (state.canTrack) {
                                    Spacer(Modifier.height(16.dp))
                                    val description = stringResource(R.string.overview_record_progress_for, state.name)
                                    Button(onClick = onRecordProgress, modifier = Modifier.semantics { contentDescription = description }) {
                                        Text(stringResource(R.string.overview_record_progress))
                                    }
                                }
                            } else Text(stringResource(R.string.habit_between_periods))
                        }
                    }
                    Spacer(Modifier.height(64.dp))
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Text(stringResource(R.string.review_empty_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.review_empty_body), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
