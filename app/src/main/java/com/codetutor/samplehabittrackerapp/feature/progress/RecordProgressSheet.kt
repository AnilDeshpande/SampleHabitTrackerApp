package com.codetutor.samplehabittrackerapp.feature.progress

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.window.DialogWindowProvider
import android.os.Build
import android.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codetutor.samplehabittrackerapp.R
import com.codetutor.samplehabittrackerapp.core.ui.DecimalFormatter
import com.codetutor.samplehabittrackerapp.ui.time.rememberTimeDisplay
import com.codetutor.samplehabittrackerapp.domain.model.CurrentStatus
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlinx.coroutines.delay

@Composable
fun RecordProgressRoute(onClosed: () -> Unit, onSaved: () -> Unit, viewModel: RecordProgressViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.effects.collect { if (it == ProgressEffect.Saved) onSaved() else onClosed() } }
    RecordProgressSheet(state, viewModel::onText, viewModel::save, viewModel::close, viewModel::retryRead,
        viewModel::rebind, viewModel::keepEditing, viewModel::discard)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordProgressSheet(state: ProgressUiState, onText: (String) -> Unit, onSave: () -> Unit, onClose: () -> Unit,
                        onRetry: () -> Unit, onRebind: () -> Unit, onKeep: () -> Unit, onDiscard: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val timeFormats = rememberTimeDisplay().formats(locale)
    val decimals = remember { DecimalFormatter() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { value ->
        if (value == SheetValue.Hidden) { onClose(); false } else true
    })
    // Material 3 can retain a stale sheet offset when asynchronously loaded content grows.
    LaunchedEffect(state::class) { delay(800); sheetState.expand() }
    BackHandler { onClose() }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { if (Build.VERSION.SDK_INT < 26) window?.navigationBarColor = Color.rgb(48, 54, 48) }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(stringResource(R.string.progress_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            when (state) {
                ProgressUiState.Loading -> { var show by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { delay(300); show = true }; if (show) CircularProgressIndicator() }
                ProgressUiState.ReadError -> {
                    Text(stringResource(R.string.progress_read_error), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.progress_read_error_body))
                    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.progress_retry)) }
                    TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.progress_close)) }
                }
                ProgressUiState.Unavailable -> {
                    Text(stringResource(R.string.progress_unavailable))
                    TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.progress_close)) }
                }
                is ProgressUiState.Open -> {
                    if (state.saveFailed) {
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.fillMaxWidth().padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                                Text(stringResource(R.string.progress_error_title), style = MaterialTheme.typography.titleSmall)
                                Text(stringResource(R.string.progress_error_body))
                            }
                        }; Spacer(Modifier.height(12.dp))
                    }
                    val occurrence = state.bound
                    val date = occurrence.startLocalDate.format(DateTimeFormatter.ofPattern("d MMM", locale))
                    val ends = timeFormats.dateTime(Instant.ofEpochMilli(occurrence.endExclusiveEpochMillis))
                    Text(stringResource(R.string.progress_header, state.data.habit.name, date, ends))
                    Text(stringResource(R.string.progress_target, decimals.format(occurrence.effectiveTarget, locale), state.data.habit.unit))
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(value = state.typed, onValueChange = onText, enabled = !state.saving, singleLine = true,
                        label = { Text(stringResource(R.string.progress_total)) }, isError = state.invalid,
                        supportingText = { Text(stringResource(if (state.invalid) R.string.progress_invalid else R.string.progress_helper), modifier = Modifier.semantics { if (state.invalid) liveRegion = LiveRegionMode.Polite }) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    var showSaving by remember { mutableStateOf(false) }
                    LaunchedEffect(state.saving) { showSaving = false; if (state.saving) { delay(300); showSaving = true } }
                    Button(onClick = onSave, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
                        if (showSaving) Text(stringResource(R.string.progress_saving)) else Text(stringResource(if (state.saveFailed) R.string.progress_retry else R.string.progress_save))
                    }
                    TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.progress_close)) }
                }
                is ProgressUiState.Late -> {
                    val bound = state.bound
                    val date = bound.startLocalDate.format(DateTimeFormatter.ofPattern("d MMM", locale))
                    val noCurrent = state.data.currentOccurrence == null
                    val selectedDay = noCurrent && state.data.habit.frequency == com.codetutor.samplehabittrackerapp.domain.model.Frequency.CUSTOM
                    val dayName = bound.startLocalDate.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium) {
                        Text(if (selectedDay) stringResource(R.string.progress_weekday_ended, dayName) else stringResource(R.string.progress_ended), Modifier.fillMaxWidth().padding(12.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(stringResource(R.string.progress_final_total, date, decimals.format(bound.progress, locale), decimals.format(bound.effectiveTarget, locale), state.data.habit.unit))
                            val outcome = stringResource(if (bound.result == OccurrenceResult.SUCCESS) R.string.progress_success else R.string.progress_missed)
                            if (selectedDay) Text(stringResource(R.string.progress_outcome_final, outcome))
                            else {
                                Text(pluralStringResource(R.plurals.progress_final_result, if (bound.pointsEffect == 1L || bound.pointsEffect == -1L) 1 else 2, outcome, if (bound.pointsEffect > 0) "+${bound.pointsEffect}" else bound.pointsEffect.toString()))
                                Text(stringResource(R.string.progress_final_immutable))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = state.typed, onValueChange = {}, readOnly = true, label = { Text(stringResource(R.string.progress_unsaved)) },
                        supportingText = { Text(if (selectedDay) stringResource(R.string.progress_retained_weekday, dayName) else stringResource(R.string.progress_still_bound, date)) }, modifier = Modifier.fillMaxWidth())
                    if (state.data.currentOccurrence != null) Button(onClick = onRebind, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.progress_current)) }
                    else {
                        Text(stringResource(R.string.progress_no_current))
                        val next = when (val status = state.data.habit.status) {
                            is CurrentStatus.NoOccurrenceToday -> status.nextStartsAt
                            is CurrentStatus.BetweenPeriods -> status.nextStartsAt
                            is CurrentStatus.WaitingForFirstPeriod -> status.startsAt
                            is CurrentStatus.InProgress -> null
                        }
                        if (next != null) Text(stringResource(R.string.progress_next, timeFormats.date(next)))
                    }
                    TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.progress_close)) }
                }
            }
        }
    }
    val showDiscard = when (state) { is ProgressUiState.Open -> state.discard; is ProgressUiState.Late -> state.discard; else -> false }
    if (showDiscard) AlertDialog(onDismissRequest = onKeep, title = { Text(stringResource(R.string.progress_discard_title)) },
        text = { Text(stringResource(R.string.progress_discard_body)) }, confirmButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.progress_discard)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.progress_keep)) } })
}
