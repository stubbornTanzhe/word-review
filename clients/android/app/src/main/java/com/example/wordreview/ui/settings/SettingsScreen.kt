package com.example.wordreview.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.wordreview.data.local.SettingsDataStore

@Composable
fun SettingsScreen() {
    val viewModel: SettingsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Section("服务地址") {
            OutlinedTextField(
                value = state.baseUrlInput,
                onValueChange = viewModel::editBaseUrl,
                label = { Text("Server Base URL") },
                placeholder = { Text(SettingsDataStore.DEFAULT_BASE_URL) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (state.savedTick) "已保存" else "当前: ${state.baseUrlSaved}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.savedTick) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                )
                Button(onClick = { viewModel.saveBaseUrl() }) { Text("保存") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { viewModel.ping() },
                    enabled = !state.pingInFlight,
                ) {
                    if (state.pingInFlight) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 8.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                    Text("测试连接")
                }
                when (val result = state.pingResult) {
                    is PingResult.Ok ->
                        Text(
                            "✅ server 可达 (${result.today})",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    is PingResult.Failed ->
                        Text(
                            "❌ ${result.message}",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    null -> {}
                }
            }
            Text(
                "服务端要先绑定到局域网口,例如 python3 server/app.py --lan",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }

        Section("语速") {
            Text(String.format("当前 %.2f ×", state.speechRate))
            Slider(
                value = state.speechRate,
                onValueChange = viewModel::setSpeechRate,
                valueRange = SettingsDataStore.MIN_RATE..SettingsDataStore.MAX_RATE,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("${SettingsDataStore.MIN_RATE}", style = MaterialTheme.typography.labelSmall)
                Text("${SettingsDataStore.MAX_RATE}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
        content()
    }
}
