package com.codetutor.samplehabittrackerapp.feature.overview

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import com.codetutor.samplehabittrackerapp.R
import com.codetutor.samplehabittrackerapp.domain.model.Frequency
import com.codetutor.samplehabittrackerapp.domain.model.OccurrenceResult
import com.codetutor.samplehabittrackerapp.domain.model.Weekdays
import com.codetutor.samplehabittrackerapp.navigation.OverviewResult
import com.codetutor.samplehabittrackerapp.ui.icons.LeafIcon
import com.codetutor.samplehabittrackerapp.ui.time.TimeDisplay
import com.codetutor.samplehabittrackerapp.ui.time.rememberTimeDisplay
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val WAIT_INDICATOR_DELAY_MS = 300L

/** Stateful entry: connects the ViewModel, the snackbar and the one-shot results from Create habit. */
@Composable
fun OverviewRoute(
    backStackEntry: NavBackStackEntry,
    onCreateHabit: () -> Unit,
    onRetiredHabits: () -> Unit,
    onRecordProgress: (Long) -> Unit,
    onReviewHabit: (Long) -> Unit,
    onRetireHabit: (Long) -> Unit,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // The permission result is not used: a denied permission never blocks tracking, and misses stay visible
    // in the app. The confirmation waits for the system dialog to close, because its timer would otherwise
    // run while the dialog covers it.
    var dialogClosed by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        dialogClosed?.invoke()
        dialogClosed = null
    }
    HabitSavedFeedback(backStackEntry.savedStateHandle, snackbarHostState) { onDialogClosed ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            dialogClosed = onDialogClosed
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onDialogClosed()
        }
    }

    OverviewScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onCreateHabit = onCreateHabit,
        onRetiredHabits = onRetiredHabits,
        onRetry = viewModel::onRetry,
        onRecordProgress = onRecordProgress,
        onReviewHabit = onReviewHabit,
        onRetireHabit = onRetireHabit,
        onUndoRetirement = viewModel::onUndo,
    )
}

/**
 * Shows "Habit saved" once for each one-shot result handed back by Create habit. The results are consumed
 * first, so they are never replayed, and the message is shown from the composition's own scope: consuming the
 * result changes this effect's key, which would cancel a message shown inside the effect itself.
 *
 * When the result asks for the notification permission, [requestPermission] opens the system dialog and calls
 * its argument once the dialog has closed; the message appears then.
 */
@Composable
internal fun HabitSavedFeedback(
    results: SavedStateHandle,
    snackbarHostState: SnackbarHostState,
    requestPermission: (onDialogClosed: () -> Unit) -> Unit,
) {
    val habitSaved by results.getStateFlow(OverviewResult.KEY_HABIT_SAVED, false).collectAsStateWithLifecycle()
    val savedMessage = stringResource(R.string.overview_habit_saved)
    val scope = rememberCoroutineScope()
    val currentRequestPermission by rememberUpdatedState(requestPermission)

    LaunchedEffect(habitSaved) {
        if (!habitSaved) return@LaunchedEffect
        val askPermission = results.get<Boolean>(OverviewResult.KEY_REQUEST_NOTIFICATION_PERMISSION) == true
        results[OverviewResult.KEY_HABIT_SAVED] = false
        results[OverviewResult.KEY_REQUEST_NOTIFICATION_PERMISSION] = false
        val show = { scope.launch { snackbarHostState.showSnackbar(savedMessage) }; Unit }
        if (askPermission) currentRequestPermission(show) else show()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    state: OverviewUiState,
    snackbarHostState: SnackbarHostState,
    onCreateHabit: () -> Unit,
    onRetiredHabits: () -> Unit,
    onRetry: () -> Unit,
    onRecordProgress: (Long) -> Unit,
    onReviewHabit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    timeDisplay: TimeDisplay = rememberTimeDisplay(),
    onRetireHabit: (Long) -> Unit = {},
    onUndoRetirement: (Long) -> Unit = {},
) {
    val createLabel = stringResource(R.string.overview_create_habit)
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.overview_title)) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (state is OverviewUiState.Content && !state.isEmpty) {
                ExtendedFloatingActionButton(
                    onClick = onCreateHabit,
                    // The name sits on the clickable node itself: the accessibility service reads that node,
                    // not the text inside it.
                    modifier = Modifier.semantics { contentDescription = createLabel },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(createLabel) },
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                OverviewUiState.Loading -> LoadingContent()
                OverviewUiState.ReadError -> ReadErrorContent(onRetry)
                is OverviewUiState.Content ->
                    if (state.isEmpty) EmptyContent(state.points, state.hasRetiredHabits, onCreateHabit, onRetiredHabits)
                    else HabitListContent(state, timeDisplay, onRetiredHabits, onRecordProgress, onReviewHabit, onRetireHabit, onUndoRetirement)
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    // A wait indicator only if the read takes longer than 300 ms, so a fast read never flashes one.
    var showIndicator by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(WAIT_INDICATOR_DELAY_MS)
        showIndicator = true
    }
    if (showIndicator) {
        val description = stringResource(R.string.overview_loading)
        Column(
            Modifier.fillMaxSize().semantics { contentDescription = description },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator()
            Spacer(Modifier.size(16.dp))
            Text(description, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ReadErrorContent(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.overview_read_error),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(16.dp))
        Button(onClick = onRetry) { Text(stringResource(R.string.action_try_again)) }
    }
}

@Composable
private fun PointsCard(points: Long, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.overview_points_description, points)
    Card(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.overview_points_label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(points.toString(), style = MaterialTheme.typography.headlineMedium)
        }
    }
}

/** S1: no habits. Points first, then a centred first-habit prompt that scrolls under large text sizes. */
@Composable
private fun EmptyContent(points: Long, hasRetiredHabits: Boolean, onCreateHabit: () -> Unit, onRetiredHabits: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        PointsCard(points, Modifier.padding(top = 8.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = maxHeight).verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(72.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            LeafIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
                Spacer(Modifier.size(24.dp))
                Text(
                    stringResource(if (hasRetiredHabits) R.string.overview_retired_empty_title else R.string.overview_empty_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    stringResource(if (hasRetiredHabits) R.string.overview_retired_empty_body else R.string.overview_empty_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.size(24.dp))
                Button(onClick = onCreateHabit) { Text(stringResource(R.string.overview_create_habit)) }
                Spacer(Modifier.size(8.dp))
                TextButton(onClick = onRetiredHabits) { Text(stringResource(R.string.overview_retired_habits)) }
            }
        }
    }
}

@Composable
private fun HabitListContent(
    state: OverviewUiState.Content,
    timeDisplay: TimeDisplay,
    onRetiredHabits: () -> Unit,
    onRecordProgress: (Long) -> Unit,
    onReviewHabit: (Long) -> Unit,
    onRetireHabit: (Long) -> Unit,
    onUndoRetirement: (Long) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "points") { PointsCard(state.points) }
        items(state.habits, key = { "habit-${it.habitId}" }) { habit ->
            HabitCard(habit, timeDisplay, onRecordProgress, onReviewHabit, onRetireHabit)
        }
        items(state.pendingRetirements, key = { "pending-${it.habitId}" }) { pending ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.habit_pending_retirement, pending.name), style = MaterialTheme.typography.titleMedium)
                    val seconds = pending.secondsRemaining.coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
                    Text(pluralStringResource(R.plurals.retire_seconds_remaining, seconds, seconds), style = MaterialTheme.typography.bodyMedium)
                    if (pending.undoFailed) Text(stringResource(R.string.retire_undo_failed), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                    val label = stringResource(R.string.retire_undo_for, pending.name)
                    FilledTonalButton(onClick = { onUndoRetirement(pending.habitId) }, modifier = Modifier.semantics { contentDescription = label }) {
                        Text(stringResource(R.string.retire_undo))
                    }
                }
            }
        }
        item(key = "retired") { TextButton(onClick = onRetiredHabits) { Text(stringResource(R.string.overview_retired_habits)) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitCard(
    habit: HabitCardUi,
    timeDisplay: TimeDisplay,
    onRecordProgress: (Long) -> Unit,
    onReviewHabit: (Long) -> Unit,
    onRetireHabit: (Long) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.habit_card_title, habit.name, scheduleLabel(habit, locale)),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(stringResource(R.string.habit_target_line, habit.targetText, habit.unit), style = MaterialTheme.typography.bodyMedium)
                StatusLines(habit, locale, timeDisplay)
                Text(stringResource(R.string.habit_run_streak, habit.activeRun, habit.successStreak), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(if (habit.badgeEarned) R.string.habit_badge_earned else R.string.habit_badge_not_earned),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(stringResource(R.string.habit_unacknowledged_misses, habit.unacknowledgedMisses), style = MaterialTheme.typography.bodyMedium)
                habit.lastResult?.let { last ->
                    // Success and miss are stated in words and a sign, never by colour alone.
                    val text = when {
                        last.result == OccurrenceResult.SUCCESS -> stringResource(R.string.habit_last_success, last.pointsMagnitude.toInt())
                        last.pointsMagnitude > 0 -> stringResource(R.string.habit_last_miss, last.pointsMagnitude.toInt())
                        else -> stringResource(R.string.habit_last_miss_no_points)
                    }
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = if (LocalDensity.current.fontScale >= 2f) 1 else Int.MAX_VALUE) {
                if (habit.canRecordProgress) {
                    val record = stringResource(R.string.overview_record_progress_for, habit.name)
                    FilledTonalButton(
                        onClick = { onRecordProgress(habit.habitId) },
                        modifier = Modifier.semantics { contentDescription = record },
                    ) { Text(stringResource(R.string.overview_record_progress)) }
                }
                val review = stringResource(R.string.overview_review_habit_for, habit.name)
                TextButton(
                    onClick = { onReviewHabit(habit.habitId) },
                    modifier = Modifier.semantics { contentDescription = review },
                ) { Text(stringResource(R.string.overview_review_habit)) }
                val retire = stringResource(R.string.retire_action_for, habit.name)
                TextButton(onClick = { onRetireHabit(habit.habitId) }, modifier = Modifier.semantics { contentDescription = retire }) {
                    Text(stringResource(R.string.retire_action), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun StatusLines(habit: HabitCardUi, locale: Locale, timeDisplay: TimeDisplay) {
    // Rebuilt with the display settings, never cached across a timezone or 12/24-hour change.
    val formats = timeDisplay.formats(locale)

    val style = MaterialTheme.typography.bodyMedium
    when (val status = habit.status) {
        is HabitStatusUi.InProgress -> {
            val daily = habit.frequency == Frequency.DAILY
            val progressRes = if (daily) R.string.habit_today_progress else R.string.habit_period_progress
            if (!daily) {
                // The stored period the progress total belongs to, kept apart from the end instant below.
                Text(
                    stringResource(R.string.habit_period_range, formats.date(status.startLocalDate), formats.date(status.endLocalDate)),
                    style = style,
                )
            }
            Text(stringResource(progressRes, status.progressText, status.targetText, habit.unit), style = style)
            if (status.targetMet) Text(stringResource(R.string.habit_target_met), style = style)
            Text(
                if (daily) stringResource(R.string.habit_ends_tonight, formats.time(status.endsAt))
                else stringResource(R.string.habit_ends_at, formats.dateTime(status.endsAt)),
                style = style,
            )
        }
        is HabitStatusUi.WaitingForFirstPeriod -> {
            Text(stringResource(R.string.habit_waiting_first_period), style = style)
            Text(stringResource(R.string.habit_next_start, formats.date(status.startsAt)), style = style)
        }
        is HabitStatusUi.NoOccurrenceToday -> {
            Text(stringResource(R.string.habit_no_occurrence_today), style = style)
            Text(stringResource(R.string.habit_next_start, formats.date(status.nextStartsAt)), style = style)
        }
        is HabitStatusUi.BetweenPeriods -> {
            Text(stringResource(R.string.habit_between_periods), style = style)
            Text(stringResource(R.string.habit_next_start, formats.dateTime(status.nextStartsAt)), style = style)
        }
    }
}

@Composable
private fun scheduleLabel(habit: HabitCardUi, locale: Locale): String = when (habit.frequency) {
    Frequency.DAILY -> stringResource(R.string.frequency_daily)
    Frequency.WEEKLY -> stringResource(R.string.frequency_weekly)
    Frequency.FORTNIGHTLY -> stringResource(R.string.frequency_fortnightly)
    Frequency.MONTHLY -> stringResource(R.string.frequency_monthly)
    Frequency.CUSTOM -> {
        val days = DayOfWeek.entries
            .filter { Weekdays.contains(habit.selectedWeekdays, it) }
            .joinToString(stringResource(R.string.weekday_separator)) { it.getDisplayName(TextStyle.SHORT, locale) }
        stringResource(R.string.schedule_custom_days, days)
    }
}
