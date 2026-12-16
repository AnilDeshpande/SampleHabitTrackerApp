package com.codetutor.samplehabittrackerapp.feature.retirement

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.unit.dp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import kotlinx.coroutines.delay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codetutor.samplehabittrackerapp.R

@Composable
fun RetireHabitRoute(onClose: () -> Unit, viewModel: RetireHabitViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.close.collect { onClose() } }
    RetireHabitDialog(state, onClose, viewModel::retryRead, viewModel::confirm)
}

@Composable
fun RetireHabitDialog(state: RetirementState, onCancel: () -> Unit, onRetry: () -> Unit, onConfirm: () -> Unit) {
    val maxDialogHeight = with(LocalDensity.current) {
        (LocalWindowInfo.current.containerSize.height.toDp() - 64.dp).coerceAtLeast(0.dp)
    }
    Surface(
        Modifier.heightIn(max = maxDialogHeight),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
    ) {
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (state is RetirementState.Confirm) {
                    Text(stringResource(R.string.retire_title, state.name), style = MaterialTheme.typography.headlineSmall)
                }
                when (state) {
                    RetirementState.Loading -> {
                        var visible by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) { delay(300); visible = true }
                        if (visible) CircularProgressIndicator()
                    }
                    RetirementState.ReadError -> Text(stringResource(R.string.overview_read_error))
                    is RetirementState.Confirm -> {
                        Text(stringResource(R.string.retire_body))
                        if (state.failed) Text(stringResource(R.string.retire_confirm_failed), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.form_cancel)) }
                when (state) {
                    RetirementState.ReadError -> TextButton(onClick = onRetry) { Text(stringResource(R.string.form_retry)) }
                    is RetirementState.Confirm -> TextButton(onClick = onConfirm, enabled = !state.busy) {
                        Text(stringResource(R.string.retire_confirm), color = MaterialTheme.colorScheme.error)
                    }
                    RetirementState.Loading -> Unit
                }
            }
        }
    }
}
