package com.chesspilot.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.chesspilot.session.FloatingControlsService
import com.chesspilot.session.SessionRepository
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** Main dashboard. Only implemented features are enabled. */
@Composable
fun HomeScreen(
    onStartSession: () -> Unit,
    onSavedProfiles: () -> Unit,
    onOpenAnalysis: () -> Unit,
    onOpenSettings: () -> Unit,
    onAbout: () -> Unit,
) {
    val context = LocalContext.current
    val sessions = remember(context) { SessionRepository(context) }
    var activeStarted by remember { mutableStateOf(sessions.resume()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) activeStarted = sessions.resume() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var pendingNavigation by remember { mutableStateOf(false) }
    val overlayPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (pendingNavigation) {
            if (Settings.canDrawOverlays(context) && activeStarted != null) {
                ContextCompat.startForegroundService(context, Intent(context, FloatingControlsService::class.java))
            }
            pendingNavigation = false
            onStartSession()
        }
    }
    fun beginOrResumeSession() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(context)) {
            pendingNavigation = true
            overlayPermission.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
        } else {
            ContextCompat.startForegroundService(context, Intent(context, FloatingControlsService::class.java))
            onStartSession()
        }
    }
    Scaffold { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("ChessPilot", style = MaterialTheme.typography.headlineMedium)
            Text("Visual chess assistant", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Entry("Start New Session", "Start a visible session and capture with Android consent", Icons.Default.PlayArrow, true) {
                sessions.start(); activeStarted = sessions.resume(); beginOrResumeSession()
            }
            Entry("Resume Previous Session", if (activeStarted != null) "Session active • ${sessions.captureCount()} captures" else "No active session", Icons.Default.History, activeStarted != null) {
                beginOrResumeSession()
            }
            if (activeStarted != null) {
                OutlinedButton(onClick = { sessions.end(); activeStarted = null; context.stopService(Intent(context, FloatingControlsService::class.java)) }, modifier = Modifier.fillMaxWidth()) { Text("End current session") }
            }
            Entry("Saved Board Profiles", "Manage saved board corner profiles", Icons.Default.GridOn, true, onSavedProfiles)
            Entry("Chess Logic & Analysis", "Validate FEN, inspect legal moves and analyze with Stockfish", Icons.Default.Analytics, true, onOpenAnalysis)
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
