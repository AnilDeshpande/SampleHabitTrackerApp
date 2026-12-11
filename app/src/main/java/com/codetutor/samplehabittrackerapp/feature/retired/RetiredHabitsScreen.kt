package com.codetutor.samplehabittrackerapp.feature.retired

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codetutor.samplehabittrackerapp.R
import kotlinx.coroutines.delay

@Composable
fun RetiredHabitsRoute(onBack: () -> Unit, viewModel: RetiredHabitsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RetiredHabitsScreen(state, onBack, viewModel::retry)
}

/** Stateless. Retired habits are read-only history: this screen never offers tracking, editing or reactivation. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetiredHabitsScreen(state: RetiredHabitsUiState, onBack: () -> Unit, onRetry: () -> Unit) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.retired_title)) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) }
            },
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp)) {
            when (state) {
                RetiredHabitsUiState.Loading -> {
                    var show by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { delay(300); show = true }
                    val loadingDescription = stringResource(R.string.retired_loading)
                    if (show) {
                        CircularProgressIndicator(
                            Modifier.align(Alignment.CenterHorizontally).semantics { contentDescription = loadingDescription },
                        )
                    }
                }
                RetiredHabitsUiState.ReadError -> {
                    Text(stringResource(R.string.retired_read_error), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.action_try_again)) }
                }
                RetiredHabitsUiState.Empty -> MessageWithBack(
                    title = stringResource(R.string.retired_empty_title),
                    body = stringResource(R.string.retired_empty_body),
                    onBack = onBack,
                )
                RetiredHabitsUiState.RetainedListUnavailable -> MessageWithBack(
                    title = stringResource(R.string.retired_list_unavailable_title),
                    body = stringResource(R.string.retired_list_unavailable_body),
                    onBack = onBack,
                )
            }
        }
    }
}

@Composable
private fun MessageWithBack(title: String, body: String, onBack: () -> Unit) {
    Spacer(Modifier.height(48.dp))
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onBack) { Text(stringResource(R.string.retired_back_to_overview)) }
    }
}
