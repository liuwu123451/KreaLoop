package com.krealoop.loopsmith.ui.console

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.krealoop.loopsmith.ui.ConsoleViewModel
import com.krealoop.loopsmith.ui.components.EmptyHint
import com.krealoop.loopsmith.ui.components.ErrorBanner
import com.krealoop.loopsmith.ui.components.MonoBlock
import com.krealoop.loopsmith.ui.components.SelectableRow
import com.krealoop.loopsmith.ui.components.StatusChip
import com.krealoop.loopsmith.ui.design.BackCircle
import com.krealoop.loopsmith.ui.design.NetworkLoadingIndicator

/**
 * Interface debugging page: 44 interfaces are listed in groups. After selecting, send a `{}` request and see the HTTP status code and original response directly.
 * You can also preview the current request header and compare it with the sample in KreaVideo.txt.
 */
@Composable
fun ApiConsoleScreen(
    viewModel: ConsoleViewModel,
    modifier: Modifier = Modifier,
    useMockAttribution: Boolean = false,
    attributionPending: Boolean = false,
    onSelectAttribution: (Boolean) -> Unit = {},
    onRefreshAttribution: () -> Unit = {},
    onBack: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (onBack != null) {
            BackCircle(onClick = onBack)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("API Console", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "${state.endpoints.size} endpoints · POST + obfuscated headers",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.loading) {
                NetworkLoadingIndicator()
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Attribution",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AttributionModeChip(
                label = "AppsFlyer SDK",
                selected = !useMockAttribution,
                onClick = { onSelectAttribution(false) },
            )
            AttributionModeChip(
                label = "Mock API",
                selected = useMockAttribution,
                onClick = { onSelectAttribution(true) },
            )
            if (attributionPending) {
                NetworkLoadingIndicator()
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onRefreshAttribution) { Text("Refresh") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = viewModel::send,
                enabled = state.selected != null && !state.loading,
            ) {
                Text("Send request")
            }
            OutlinedButton(onClick = viewModel::showHeaders) { Text("Preview headers") }
        }

        state.selected?.let { endpoint ->
            Text(
                text = "POST /${endpoint.path}  ·  ${endpoint.title}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Box(Modifier.weight(0.9f)) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.endpoints.groupBy { it.group }.forEach { (group, endpoints) ->
                    item(key = "group-$group") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusChip(text = group)
                            Text(
                                text = " ${endpoints.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(items = endpoints, key = { it.path }) { endpoint ->
                        SelectableRow(
                            selected = state.selected?.path == endpoint.path,
                            onClick = { viewModel.select(endpoint) },
                        ) {
                            Column {
                                Text(endpoint.title, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "/${endpoint.path}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        state.headerPreview?.let { preview ->
            Column(Modifier.weight(0.70f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Current headers",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    TextButton(onClick = viewModel::dismissHeaders) { Text("Close") }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    MonoBlock(preview)
                }
            }
        }

        if (state.headerPreview == null) {
            Box(Modifier.weight(0.70f)) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.error?.let { ErrorBanner(it) }
                    val result = state.result
                    when {
                        state.loading -> Text(
                            "Sending…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        result != null -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusChip(
                                    text = "HTTP ${result.code}",
                                    container = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                StatusChip(text = "${result.durationMillis} ms")
                            }
                            Text(
                                text = result.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            MonoBlock(result.body)
                        }
                        else -> EmptyHint("Pick an endpoint and tap Send request to see the real response.")
                    }
                }
            }
        }
    }
}

/** A small capsule for attribution source switching. */
@Composable
private fun AttributionModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}