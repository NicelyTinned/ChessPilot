package com.chesspilot.ui.calibration

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import android.media.projection.MediaProjectionManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.chesspilot.calibration.BoardCorners
import com.chesspilot.calibration.BoardOrientation
import com.chesspilot.calibration.BoardPerspectiveTransform
import com.chesspilot.calibration.CalibrationProfile
import com.chesspilot.calibration.CalibrationRepository
import com.chesspilot.calibration.NormalizedPoint
import com.chesspilot.capture.ScreenCaptureContract
import com.chesspilot.capture.ScreenCaptureService
import com.chesspilot.session.SessionRepository
import com.chesspilot.recognition.BoardRecognitionResult
import com.chesspilot.recognition.PieceBoardRecognizer
import com.chesspilot.ui.recognition.RecognitionPanel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    onBack: () -> Unit,
    confidenceThreshold: Float,
    onAnalyzePosition: (String) -> Unit,
) {
    val context = LocalContext.current
    val profileRepository = remember(context) { CalibrationRepository(context.applicationContext) }

    var screenshot by remember { mutableStateOf<Bitmap?>(null) }
    var rectifiedPreview by remember { mutableStateOf<Bitmap?>(null) }
    var recognitionResult by remember { mutableStateOf<BoardRecognitionResult?>(null) }
    var corners by remember { mutableStateOf(BoardCorners.default()) }
    var boardOrientation by rememberSaveable { mutableStateOf(BoardOrientation.WHITE_AT_BOTTOM) }
    var profileName by rememberSaveable { mutableStateOf("My chessboard") }
    var profiles by remember { mutableStateOf(profileRepository.loadProfiles()) }
    var isCapturing by remember { mutableStateOf(false) }
    var isGenerating by remember { mutableStateOf(false) }
    var isRecognizing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Capture the screen that contains your chessboard.") }

    val scope = rememberCoroutineScope()
    val projectionManager = remember(context) {
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }

    val captureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK || result.data == null) {
            isCapturing = false
            statusMessage = "Screen capture was cancelled. Nothing was captured."
        } else {
            isCapturing = true
            statusMessage = "Capture permission granted. Keep the target chessboard visible; one frame will be saved shortly."
            val receiver = ScreenCaptureContract.receiver { code, data ->
                isCapturing = false
                if (code == ScreenCaptureContract.RESULT_CAPTURED) {
                    val path = data?.getString(ScreenCaptureContract.RESULT_FILE_PATH)
                    if (path == null) {
                        statusMessage = "The capture service did not return an image path. Capture the screen again."
                    } else {
                        SessionRepository(context.applicationContext).captureCompleted()
                        scope.launch {
                            val decoded = withContext(Dispatchers.IO) {
                                runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                                    .also { File(path).delete() }
                            }
                            if (decoded != null) {
                                screenshot = decoded
                                rectifiedPreview = null
                                recognitionResult = null
                                statusMessage = "Screenshot captured. Drag the four handles onto the board corners."
                            } else {
                                statusMessage = "The screenshot could not be opened. Capture the screen again."
                            }
                        }
                    }
                } else {
                    statusMessage = data?.getString(ScreenCaptureContract.RESULT_MESSAGE)
                        ?: "Screen capture failed. Please try again."
                }
            }
            val serviceIntent = Intent(context, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureContract.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureContract.EXTRA_RESULT_DATA, result.data)
                putExtra(ScreenCaptureContract.EXTRA_RECEIVER, receiver)
            }
            runCatching { ContextCompat.startForegroundService(context, serviceIntent) }
                .onFailure { error ->
                    isCapturing = false
                    statusMessage = "Could not start the capture service: ${error.message ?: "unknown error"}"
                }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            captureLauncher.launch(projectionManager.createScreenCaptureIntent())
        } else {
            statusMessage = "ChessPilot needs notification permission to show the capture Stop action. Enable notifications for ChessPilot, then try again."
        }
    }
    val onCaptureClick = {
        val notificationPermissionGranted = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (notificationPermissionGranted && notificationsEnabled) {
            captureLauncher.launch(projectionManager.createScreenCaptureIntent())
        } else if (!notificationPermissionGranted && Build.VERSION.SDK_INT >= 33) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            statusMessage = "Enable ChessPilot notifications in Android Settings so the screen-capture Stop action is visible, then try again."
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Board calibration") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Capture and mark the board",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "ChessPilot requests Android's screen-capture permission each time. It saves one frame locally, then stops capture automatically.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                enabled = !isCapturing,
                onClick = onCaptureClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isCapturing) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                }
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text(if (isCapturing) "Waiting for screenshot…" else "Capture screen")
            }
            Text(
                "After approving Android’s prompt, choose the game window when that option is offered. If you choose the entire display, switch to the chessboard promptly. ChessPilot waits about 6 seconds, captures one frame, and ends the session. A visible Android notification includes a Stop action.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(statusMessage, style = MaterialTheme.typography.bodyMedium)

            screenshot?.let { bitmap ->
                Text("Adjust board corners", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Drag the four green handles so they sit on the outside corners of the 8×8 board. The grid preview below is corrected to a square.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CalibrationEditor(
                    bitmap = bitmap,
                    corners = corners,
                    onCornersChange = {
                        corners = it
                        rectifiedPreview = null
                        recognitionResult = null
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = corners.isValid() && !isGenerating,
                        onClick = {
                            isGenerating = true
                            statusMessage = "Generating the perspective-corrected grid…"
                            scope.launch {
                                val result = withContext(Dispatchers.Default) {
                                    runCatching { BoardPerspectiveTransform.rectifyWithGrid(bitmap, corners) }
                                }
                                isGenerating = false
                                result.onSuccess { preview ->
                                    rectifiedPreview = preview
                                    recognitionResult = null
                                    statusMessage = "8×8 perspective-corrected grid generated."
                                }.onFailure { error ->
                                    statusMessage = error.message ?: "Could not rectify the board."
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(Icons.Default.GridOn, contentDescription = null)
                        }
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        Text(if (isGenerating) "Generating…" else "Generate grid")
                    }
                    OutlinedButton(
                        onClick = {
                            corners = BoardCorners.default()
                            rectifiedPreview = null
                            recognitionResult = null
                        },
                    ) { Text("Reset corners") }
                }
                rectifiedPreview?.let { preview ->
                    Text("Perspective-corrected 8×8 preview", style = MaterialTheme.typography.titleMedium)
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "Perspective-corrected chessboard with an eight by eight grid",
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        contentScale = ContentScale.FillBounds,
                    )
                }
                Button(
                    enabled = rectifiedPreview != null && !isRecognizing,
                    onClick = {
                        isRecognizing = true
                        recognitionResult = null
                        statusMessage = "Classifying the 64 board squares on this device…"
                        scope.launch {
                            val result = withContext(Dispatchers.Default) {
                                runCatching {
                                    val cleanBoard = BoardPerspectiveTransform.rectifyBoard(bitmap, corners)
                                    try {
                                        PieceBoardRecognizer(context).recognize(
                                            rectifiedBoard = cleanBoard,
                                            orientation = boardOrientation,
                                            confidenceThreshold = confidenceThreshold,
                                        )
                                    } finally {
                                        cleanBoard.recycle()
                                    }
                                }
                            }
                            isRecognizing = false
                            result.onSuccess { recognized ->
                                recognitionResult = recognized
                                statusMessage = "Recognition finished. Review uncertain squares before using the position."
                            }.onFailure { error ->
                                statusMessage = error.message ?: "Piece recognition failed."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isRecognizing) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.Default.GridOn, contentDescription = null)
                    }
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text(if (isRecognizing) "Recognizing…" else "Recognize pieces")
                }
                Text(
                    "Recognition confidence threshold: ${(confidenceThreshold * 100).toInt()}%. Change it in Settings → Recognition.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                recognitionResult?.let { result ->
                    RecognitionPanel(
                        result = result,
                        onResultChange = { updated ->
                            recognitionResult = updated
                            statusMessage = "Square correction applied. Review the updated board position."
                        },
                        onAnalyzePosition = onAnalyzePosition,
                        onCopyPlacement = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("ChessPilot piece-placement FEN", result.placementFen))
                            Toast.makeText(context, "Piece-placement FEN copied", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
                Text("Board orientation", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Choose which color starts nearest the bottom edge of the captured board. This is saved with the calibration for later square-to-chess-coordinate mapping.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = boardOrientation == BoardOrientation.WHITE_AT_BOTTOM,
                        onClick = { boardOrientation = BoardOrientation.WHITE_AT_BOTTOM; recognitionResult = null },
                    )
                    Text(BoardOrientation.WHITE_AT_BOTTOM.label)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = boardOrientation == BoardOrientation.BLACK_AT_BOTTOM,
                        onClick = { boardOrientation = BoardOrientation.BLACK_AT_BOTTOM; recognitionResult = null },
                    )
                    Text(BoardOrientation.BLACK_AT_BOTTOM.label)
                }
                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it.take(40) },
                    label = { Text("Calibration profile name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    enabled = corners.isValid() && profileName.isNotBlank(),
                    onClick = {
                        runCatching { profileRepository.saveProfile(profileName, corners, boardOrientation) }
                            .onSuccess {
                                profiles = profileRepository.loadProfiles()
                                statusMessage = "Saved calibration profile: ${profileName.trim()}"
                            }
                            .onFailure { statusMessage = it.message ?: "Could not save the profile." }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save calibration profile") }
            }

            if (profiles.isNotEmpty()) {
                Text("Saved calibration profiles", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Profiles store normalized corner coordinates and board orientation only. They do not store screenshots and may need adjustment for a different board layout.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                profiles.forEach { profile ->
                    SavedProfileRow(
                        profile = profile,
                        onUse = {
                            corners = profile.corners
                            rectifiedPreview = null
                            recognitionResult = null
                            profileName = profile.name
                            boardOrientation = profile.orientation
                            statusMessage = "Loaded ${profile.name} (${profile.orientation.label}). Capture a board image to apply these corners."
                        },
                        onDelete = {
                            profileRepository.deleteProfile(profile.name)
                            profiles = profileRepository.loadProfiles()
                            statusMessage = "Deleted profile: ${profile.name}"
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedProfileRow(
    profile: CalibrationProfile,
    onUse: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(profile.name, fontWeight = FontWeight.Medium)
                Text(profile.orientation.label, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = onUse) { Text("Use") }
            OutlinedButton(onClick = onDelete) { Text("Delete") }
        }
    }
}

@Composable
private fun CalibrationEditor(
    bitmap: Bitmap,
    corners: BoardCorners,
    onCornersChange: (BoardCorners) -> Unit,
) {
    val latestCorners by rememberUpdatedState(corners)
    val latestOnChange by rememberUpdatedState(onCornersChange)
    var draggingIndex by remember { mutableIntStateOf(-1) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(bitmap.width.toFloat() / bitmap.height.toFloat()),
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Captured screen used for board calibration",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(bitmap.width, bitmap.height) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val points = latestCorners.asList()
                        val nearest = points.indices.minByOrNull { index ->
                            val point = points[index]
                            val dx = point.x * size.width - down.position.x
                            val dy = point.y * size.height - down.position.y
                            dx * dx + dy * dy
                        } ?: -1
                        val handleRadius = 44.dp.toPx()
                        val isHandleTouch = if (nearest >= 0) {
                            val point = points[nearest]
                            val dx = point.x * size.width - down.position.x
                            val dy = point.y * size.height - down.position.y
                            dx * dx + dy * dy <= handleRadius * handleRadius
                        } else false

                        // Let the parent screen scroll normally unless a corner handle was touched.
                        if (isHandleTouch) {
                            draggingIndex = nearest
                            down.consume()
                            drag(down.id) { change ->
                                val delta = change.positionChange()
                                if (draggingIndex in 0..3 && delta != Offset.Zero) {
                                    val old = latestCorners
                                    val point = old.asList()[draggingIndex]
                                    val candidate = old.withPoint(
                                        draggingIndex,
                                        NormalizedPoint(
                                            (point.x + delta.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                            (point.y + delta.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                        ),
                                    )
                                    if (candidate.isValid()) latestOnChange(candidate)
                                    change.consume()
                                }
                            }
                            draggingIndex = -1
                        }
                    }
                },
        ) {
            val points = latestCorners.asList().map { Offset(it.x * size.width, it.y * size.height) }
            val outline = Path().apply {
                moveTo(points[0].x, points[0].y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            drawPath(outline, Color(0xFF39D98A), style = Stroke(width = 3.dp.toPx()))

            for (line in 1..7) {
                val fraction = line / 8f
                val left = lerp(points[0], points[3], fraction)
                val right = lerp(points[1], points[2], fraction)
                val top = lerp(points[0], points[1], fraction)
                val bottom = lerp(points[3], points[2], fraction)
                drawLine(Color(0xCC39D98A), left, right, strokeWidth = 1.2.dp.toPx())
                drawLine(Color(0xCC39D98A), top, bottom, strokeWidth = 1.2.dp.toPx())
            }
            points.forEach { point ->
                drawCircle(Color(0xFF0C6B43), radius = 17.dp.toPx(), center = point)
                drawCircle(Color.White, radius = 17.dp.toPx(), center = point, style = Stroke(width = 2.dp.toPx()))
                drawCircle(Color.White, radius = 4.dp.toPx(), center = point)
            }
        }
    }
}

private fun lerp(start: Offset, end: Offset, fraction: Float): Offset =
    Offset(
        x = start.x + (end.x - start.x) * fraction,
        y = start.y + (end.y - start.y) * fraction,
    )
