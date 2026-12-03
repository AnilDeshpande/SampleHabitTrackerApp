package com.codetutor.samplehabittrackerapp.feature.progress

import android.os.Build
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codetutor.samplehabittrackerapp.R
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import com.codetutor.samplehabittrackerapp.domain.rules.DecimalError
import com.codetutor.samplehabittrackerapp.ui.time.TimeDisplay
import com.codetutor.samplehabittrackerapp.ui.time.TimeFormats
import com.codetutor.samplehabittrackerapp.ui.time.rememberTimeDisplay
import kotlinx.coroutines.delay

private const val WAIT_INDICATOR_DELAY_MS = 300L

/** Long enough for the sheet's rise to have finished. */
private const val SHEET_SETTLE_MS = 500L

private val LegacyNavigationBarScrim = Color.Black.copy(alpha = 0.5f)

/** What the sheet reports to its owner. */
data class RecordProgressActions(
    val onTotalChange: (String) -> Unit = {},
    val onSave: () -> Unit = {},
    val onRecordForCurrentPeriod: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onKeepEditing: () -> Unit = {},
    val onDiscard: () -> Unit = {},
    val onRetry: () -> Unit = {},
)

/** Stateful entry for the `record-progress/{habitId}` dialog destination. */
@Composable
fun RecordProgressRoute(
    onClose: () -> Unit,
    onSaved: () -> Unit,
    viewModel: RecordProgressViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnClose by rememberUpdatedState(onClose)
    val currentOnSaved by rememberUpdatedState(onSaved)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                RecordProgressEffect.Close -> currentOnClose()
                RecordProgressEffect.Saved -> currentOnSaved()
            }
        }
    }
    // The sheet draws its own scrim, so the destination's host window must not dim Overview a second time.
    val host = LocalView.current.parent as? DialogWindowProvider
    LaunchedEffect(host) { host?.window?.setDimAmount(0f) }
    RecordProgressSheet(
        state = state,
        actions = remember(viewModel) {
            RecordProgressActions(
                onTotalChange = viewModel::onTotalChange,
                onSave = viewModel::onSave,
                onRecordForCurrentPeriod = viewModel::onRecordForCurrentPeriod,
                onDismiss = viewModel::onDismiss,
                onKeepEditing = viewModel::onKeepEditing,
                onDiscard = viewModel::onDiscard,
                onRetry = viewModel::onRetry,
            )
        },
    )
}

/**
 * The modal sheet over Overview. Swipe, scrim, Back and Close all end in [RecordProgressActions.onDismiss]:
 * while there is unsaved input the sheet refuses to hide and the owner shows the discard question.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordProgressSheet(
    state: RecordProgressUiState,
    actions: RecordProgressActions,
    timeDisplay: TimeDisplay = rememberTimeDisplay(),
) {
    val asksFirst by rememberUpdatedState((state as? RecordProgressUiState.Open)?.asksBeforeLeaving == true)
    val dismiss by rememberUpdatedState(actions.onDismiss)
    // One instance for the sheet's lifetime: a new lambda would rebuild the sheet state.
    val confirmChange = remember {
        { value: SheetValue ->
            if (value == SheetValue.Hidden && asksFirst) {
                dismiss()
                false
            } else {
                true
            }
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = confirmChange)
    ModalBottomSheet(onDismissRequest = { dismiss() }, sheetState = sheetState) {
        LegacyNavigationBar()
        RecordProgressContent(state, actions, timeDisplay)
    }
    // A sheet whose height changes as its rise ends can be left at the old position, mostly off screen, so
    // it is settled again after each new kind of content. Stranded like that, one of its two values still
    // reads Expanded (after process death: the current one, with Hidden as the target).
    LaunchedEffect(state::class) {
        delay(SHEET_SETTLE_MS)
        val expanded = SheetValue.Expanded
        if (sheetState.currentValue == expanded || sheetState.targetValue == expanded) sheetState.expand()
    }
    if (state is RecordProgressUiState.Open && state.showDiscardDialog) {
        AlertDialog(
            onDismissRequest = actions.onKeepEditing,
            title = { Text(stringResource(R.string.form_discard_title)) },
            text = { Text(stringResource(R.string.form_discard_body)) },
            dismissButton = { TextButton(onClick = actions.onKeepEditing) { Text(stringResource(R.string.form_keep_editing)) } },
            confirmButton = { TextButton(onClick = actions.onDiscard) { Text(stringResource(R.string.form_discard)) } },
        )
    }
}

/** Android 7 cannot draw dark navigation icons, so the sheet's window darkens the bar behind the white ones. */
@Composable
private fun LegacyNavigationBar() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) return
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    SideEffect { window.navigationBarColor = LegacyNavigationBarScrim.toArgb() }
}

/** The sheet's content for every state; it scrolls so large text never hides a control. */
@Composable
fun RecordProgressContent(
    state: RecordProgressUiState,
    actions: RecordProgressActions,
    timeDisplay: TimeDisplay,
    modifier: Modifier = Modifier,
) {
    val formats = timeDisplay.formats(LocalConfiguration.current.locales[0])
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.progress_title),
            style = MaterialTheme.typography.titleLarge,
            // The heading takes a new window's first focus (Android 7 gives it unasked), so the keyboard
            // opens only when the total is tapped.
            modifier = Modifier.focusable().semantics { heading() },
        )
        when (state) {
            RecordProgressUiState.Loading -> LoadingBody()
            RecordProgressUiState.ReadError -> {
                Message(stringResource(R.string.progress_read_error))
                PrimaryButton(stringResource(R.string.action_try_again), actions.onRetry)
            }
            is RecordProgressUiState.Open -> OpenBody(state, actions, formats)
            is RecordProgressUiState.Closed -> ClosedBody(state, actions, formats)
            is RecordProgressUiState.NoOpenPeriod -> {
                Message(noCurrentText(state.noOccurrenceToday))
                state.nextStartsAt?.let { Text(stringResource(R.string.habit_next_start, formats.date(it))) }
            }
            is RecordProgressUiState.NotOpenNow -> {
                Message(stringResource(R.string.progress_not_open_now))
                Text(stringResource(R.string.habit_next_start, formats.date(state.nextStartsAt)))
            }
            RecordProgressUiState.Unavailable -> Message(stringResource(R.string.progress_unavailable))
        }
        TextButton(onClick = actions.onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.progress_close))
        }
    }
}

@Composable
private fun LoadingBody() {
    var showIndicator by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(WAIT_INDICATOR_DELAY_MS)
        showIndicator = true
    }
    if (showIndicator) {
        val description = stringResource(R.string.progress_loading)
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp).semantics { contentDescription = description },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun OpenBody(state: RecordProgressUiState.Open, actions: RecordProgressActions, formats: TimeFormats) {
    Text(
        stringResource(R.string.progress_heading, state.name, periodText(state.period, formats), formats.dateTime(state.period.endsAt)),
        style = MaterialTheme.typography.bodyLarge,
    )
    Text(
        stringResource(R.string.progress_target, state.targetText, state.unit),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val focus = LocalFocusManager.current
    // The ViewModel owns the text; the field keeps its own cursor and adopts the text whenever it differs.
    var field by remember { mutableStateOf(TextFieldValue(state.typed, TextRange(state.typed.length))) }
    if (field.text != state.typed) field = TextFieldValue(state.typed, TextRange(state.typed.length))
    OutlinedTextField(
        value = field,
        onValueChange = {
            field = it
            if (it.text != state.typed) actions.onTotalChange(it.text)
        },
        label = { Text(stringResource(R.string.progress_total_label)) },
        isError = state.error != null,
        supportingText = {
            val error = state.error
            if (error == null) {
                Text(stringResource(R.string.progress_total_helper))
            } else {
                Text(errorText(error), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        modifier = Modifier.fillMaxWidth(),
    )
    if (state.submission == ProgressSubmission.Failed) {
        Text(
            stringResource(R.string.progress_save_failed),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    // A wait indicator only if saving takes longer than 300 ms. Only this Save is disabled while it runs.
    var showWait by remember { mutableStateOf(false) }
    LaunchedEffect(state.isSaving) {
        showWait = false
        if (state.isSaving) {
            delay(WAIT_INDICATOR_DELAY_MS)
            showWait = true
        }
    }
    Button(onClick = actions.onSave, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth()) {
        if (state.isSaving && showWait) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.size(8.dp))
        }
        Text(
            stringResource(
                when (state.submission) {
                    ProgressSubmission.Saving -> R.string.form_saving
                    ProgressSubmission.Failed -> R.string.form_retry
                    ProgressSubmission.Idle -> R.string.progress_save
                },
            ),
        )
    }
}

@Composable
private fun ClosedBody(state: RecordProgressUiState.Closed, actions: RecordProgressActions, formats: TimeFormats) {
    val period = periodText(state.period, formats)
    Card(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Text(stringResource(R.string.progress_period_ended), Modifier.padding(16.dp))
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Column(Modifier.padding(16.dp)) {
            val result = state.result
            Text(stringResource(R.string.progress_final_total, period, result.finalTotalText, result.targetText, result.unit))
            Text(resultText(result))
            Text(stringResource(R.string.progress_final_result_fixed))
        }
    }
    OutlinedTextField(
        value = state.retained,
        onValueChange = {},
        readOnly = true,
        label = { Text(stringResource(R.string.progress_unsaved_label)) },
        supportingText = {
            Text(
                stringResource(
                    if (state.currentOccurrenceId != null) R.string.progress_still_bound else R.string.progress_retained,
                    period,
                ),
            )
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (state.currentOccurrenceId != null) {
        PrimaryButton(stringResource(R.string.progress_record_current), actions.onRecordForCurrentPeriod)
    } else {
        Text(noCurrentText(state.noOccurrenceToday))
        state.nextStartsAt?.let { Text(stringResource(R.string.habit_next_start, formats.date(it))) }
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(label) }
}

@Composable
private fun periodText(period: PeriodUi, formats: TimeFormats): String =
    if (period.isSingleDay) {
        formats.date(period.startLocalDate)
    } else {
        stringResource(R.string.progress_period_range, formats.date(period.startLocalDate), formats.date(period.endLocalDate))
    }

@Composable
private fun noCurrentText(noOccurrenceToday: Boolean): String =
    stringResource(if (noOccurrenceToday) R.string.habit_no_occurrence_today else R.string.habit_between_periods)

@Composable
private fun resultText(result: ClosedResultUi): String {
    val points = result.pointsMagnitude
    val quantity = points.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    return when {
        result.result == OccurrenceResult.SUCCESS -> pluralStringResource(R.plurals.progress_result_success, quantity, points)
        points == 0L -> stringResource(R.string.progress_result_miss_no_points)
        else -> pluralStringResource(R.plurals.progress_result_miss, quantity, points)
    }
}

@Composable
private fun errorText(error: DecimalError): String = stringResource(
    when (error) {
        DecimalError.EMPTY -> R.string.error_progress_empty
        DecimalError.NOT_A_NUMBER, DecimalError.MUST_BE_POSITIVE -> R.string.error_progress_not_a_number
        DecimalError.TOO_MANY_INTEGER_DIGITS -> R.string.error_target_integer_digits
        DecimalError.TOO_MANY_FRACTION_DIGITS -> R.string.error_target_fraction_digits
    },
)
