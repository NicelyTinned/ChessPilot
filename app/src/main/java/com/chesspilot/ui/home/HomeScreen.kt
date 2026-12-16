package com.chesspilot.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** Phase 1 dashboard. Entries for later phases are visible but disabled, never faked. */
@Composable
fun HomeScreen(onOpenSettings: () -> Unit, onAbout: () -> Unit) {
    Scaffold { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("ChessPilot", style = MaterialTheme.typography.headlineMedium)
            Text("Visual chess assistant", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Entry("Start New Session", "Available after Phase 2 (capture & calibration)", Icons.Default.PlayArrow, false) {}
            Entry("Resume Previous Session", "Available after Phase 4 (session history)", Icons.Default.History, false) {}
            Entry("Saved Board Profiles", "Available after Phase 2", Icons.Default.GridOn, false) {}
            Entry("Settings", "Engine, recognition, general", Icons.Default.Settings, true, onOpenSettings)
            Entry("Application Information", "Version and usage notes", Icons.Default.Info, true, onAbout)
        }
    }
}

@Composable
private fun Entry(title: String, subtitle: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(subtitle) },
            leadingContent = { Icon(icon, null) },
            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        )
    }
}
