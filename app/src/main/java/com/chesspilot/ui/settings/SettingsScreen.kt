package com.chesspilot.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chesspilot.preferences.AppSettings
import com.chesspilot.preferences.ThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(s: AppSettings, update: ((AppSettings) -> AppSettings) -> Unit, onBack: () -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text("Settings") }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        })
    }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            Section("Engine")
            IntSlider("Search depth", s.searchDepth, 1..40) { v -> update { it.copy(searchDepth = v) } }
            IntSlider("Thinking time (ms)", s.thinkTimeMs, 100..30_000, step = 100) { v -> update { it.copy(thinkTimeMs = v) } }
            IntSlider("Engine strength (skill)", s.engineSkill, 0..20) { v -> update { it.copy(engineSkill = v) } }
            IntSlider("Multi-PV lines", s.multiPv, 1..5) { v -> update { it.copy(multiPv = v) } }
            Toggle("Show evaluation", s.showEvaluation) { v -> update { it.copy(showEvaluation = v) } }

            Section("Recognition")
            Text("Confidence threshold: ${(s.confidenceThreshold * 100).roundToInt()}%")
            Slider(s.confidenceThreshold, { v -> update { it.copy(confidenceThreshold = v) } }, valueRange = 0.5f..0.99f)

            Section("Interaction")
            Toggle("Confirm before executing a move", s.confirmBeforeMove) { v -> update { it.copy(confirmBeforeMove = v) } }

            Section("General")
            Text("Theme")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { i, m ->
                    SegmentedButton(
                        selected = s.theme == m, onClick = { update { it.copy(theme = m) } },
                        shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                    ) { Text(m.name.lowercase().replaceFirstChar(Char::uppercase)) }
                }
            }
            Toggle("Haptic feedback", s.haptics) { v -> update { it.copy(haptics = v) } }
            Toggle("Debug mode", s.debugMode) { v -> update { it.copy(debugMode = v) } }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable private fun Section(t: String) {
    Text(t, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
}

@Composable private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f)); Switch(value, onChange)
    }
}

@Composable private fun IntSlider(label: String, value: Int, range: IntRange, step: Int = 1, onChange: (Int) -> Unit) {
    Text("$label: $value")
    val steps = ((range.last - range.first) / step - 1).coerceAtLeast(0)
    Slider(value.toFloat(), { onChange((it / step).roundToInt() * step) },
        valueRange = range.first.toFloat()..range.last.toFloat(), steps = steps)
}
