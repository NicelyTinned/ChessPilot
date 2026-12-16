package com.chesspilot.ui.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.chesspilot.chess.ChessFen
import com.chesspilot.chess.ChessGameSession
import com.chesspilot.chess.ChessGameStatus
import com.chesspilot.chess.ChessPositionSnapshot
import com.chesspilot.engine.EngineAnalysis
import com.chesspilot.engine.StockfishUciEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChessAnalysisScreen(
    initialPlacementFen: String?,
    initialSearchDepth: Int,
    thinkTimeMs: Int,
    engineSkill: Int,
    multiPv: Int,
    showEvaluation: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember(context) { StockfishUciEngine(context.applicationContext) }
    DisposableEffect(engine) { onDispose { engine.close() } }

    var placement by rememberSaveable(initialPlacementFen) {
        mutableStateOf(initialPlacementFen?.takeIf { it.isNotBlank() } ?: ChessFen.START_PLACEMENT)
    }
    val isImportedRecognition = !initialPlacementFen.isNullOrBlank()
    var sideToMove by rememberSaveable(initialPlacementFen) { mutableStateOf(if (isImportedRecognition) "" else "w") }
    var castling by rememberSaveable(initialPlacementFen) { mutableStateOf(if (isImportedRecognition) "" else "KQkq") }
    var enPassant by rememberSaveable(initialPlacementFen) { mutableStateOf(if (isImportedRecognition) "" else "-") }
    var halfmove by rememberSaveable(initialPlacementFen) { mutableStateOf(if (isImportedRecognition) "" else "0") }
    var fullmove by rememberSaveable(initialPlacementFen) { mutableStateOf(if (isImportedRecognition) "" else "1") }
    var depth by rememberSaveable(initialSearchDepth) { mutableStateOf(initialSearchDepth.toString()) }

    var session by remember { mutableStateOf<ChessGameSession?>(null) }
    var position by remember { mutableStateOf<ChessPositionSnapshot?>(null) }
    var engineResult by remember { mutableStateOf<EngineAnalysis?>(null) }
    var isLoadingPosition by remember { mutableStateOf(false) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var message by remember {
        mutableStateOf(
            if (initialPlacementFen.isNullOrBlank()) "Load a position or use the standard starting position."
            else "Recognized piece placement loaded. Confirm every unknown game-state field before validating."
        )
    }

    fun invalidatePosition() {
        session = null
        position = null
        engineResult = null
        message = "Game-state fields changed. Validate the position again before analyzing."
    }

    fun loadPosition() {
        isLoadingPosition = true
        engineResult = null
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val fen = ChessFen.compose(
                        placement = placement.trim(),
                        sideToMove = sideToMove,
                        castlingRights = castling.trim(),
                        enPassant = enPassant.trim(),
                        halfmoveClock = halfmove.toInt(),
                        fullmoveNumber = fullmove.toInt(),
                    )
                    ChessGameSession(fen)
                }
            }
            isLoadingPosition = false
            result.onSuccess { created ->
                session = created
                position = created.snapshot()
                message = "Position validated. ${created.snapshot().legalMoves.size} legal moves available."
            }.onFailure { error ->
                session = null
                position = null
                message = error.message ?: "The position could not be validated."
            }
        }
    }

    fun applyMove(uci: String) {
        val current = session ?: return
        runCatching { current.playUci(uci) }
            .onSuccess {
                position = it
                engineResult = null
                message = "Move $uci applied to the local analysis position."
            }
            .onFailure { message = it.message ?: "Move could not be applied." }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Chess logic & analysis") },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        androidx.compose.material3.Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 10.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Complete the game state",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "Piece recognition only identifies the pieces. It cannot infer whose turn it is, castling rights, en passant or move counters from one screenshot. Confirm these fields using the game history before loading the position.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = placement,
                onValueChange = { placement = it; invalidatePosition() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoadingPosition && !isAnalyzing,
                label = { Text("Piece-placement FEN") },
                supportingText = { Text("Eight ranks, for example ${ChessFen.START_PLACEMENT}") },
                minLines = 2,
                maxLines = 3,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Side to move:", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = sideToMove == "w", onClick = { sideToMove = "w"; invalidatePosition() }, enabled = !isLoadingPosition && !isAnalyzing)
                    Text("White")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = sideToMove == "b", onClick = { sideToMove = "b"; invalidatePosition() }, enabled = !isLoadingPosition && !isAnalyzing)
                    Text("Black")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = castling,
                    onValueChange = { castling = it; invalidatePosition() },
                    modifier = Modifier.weight(1f),
                    label = { Text("Castling") },
                    supportingText = { Text("KQkq or - (confirm)") },
                    singleLine = true,
                    enabled = !isLoadingPosition && !isAnalyzing,
                )
                OutlinedTextField(
                    value = enPassant,
                    onValueChange = { enPassant = it; invalidatePosition() },
                    modifier = Modifier.weight(1f),
                    label = { Text("En passant") },
                    supportingText = { Text("Square or - (confirm)") },
                    singleLine = true,
                    enabled = !isLoadingPosition && !isAnalyzing,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = halfmove,
                    onValueChange = { halfmove = it.filter(Char::isDigit); invalidatePosition() },
                    modifier = Modifier.weight(1f),
                    label = { Text("Halfmove clock") },
                    supportingText = { Text("Confirm") },
                    singleLine = true,
                    enabled = !isLoadingPosition && !isAnalyzing,
                )
                OutlinedTextField(
                    value = fullmove,
                    onValueChange = { fullmove = it.filter(Char::isDigit); invalidatePosition() },
                    modifier = Modifier.weight(1f),
                    label = { Text("Fullmove number") },
                    supportingText = { Text("Confirm") },
                    singleLine = true,
                    enabled = !isLoadingPosition && !isAnalyzing,
                )
                OutlinedTextField(
                    value = depth,
                    onValueChange = { depth = it.filter(Char::isDigit).take(2) },
                    modifier = Modifier.weight(0.8f),
                    label = { Text("Depth") },
                    singleLine = true,
                    enabled = !isLoadingPosition && !isAnalyzing,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { loadPosition() }, enabled = !isLoadingPosition && !isAnalyzing, modifier = Modifier.weight(1f)) {
                    if (isLoadingPosition) CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp), strokeWidth = 2.dp)
                    Text("Validate position")
                }
                OutlinedButton(
                    enabled = !isLoadingPosition && !isAnalyzing,
                    onClick = {
                        placement = ChessFen.START_PLACEMENT
                        sideToMove = "w"
                        castling = "KQkq"
                        enPassant = "-"
                        halfmove = "0"
                        fullmove = "1"
                        session = null
                        position = null
                        engineResult = null
                        message = "Standard starting position loaded into the form."
                    },
                ) {
                    androidx.compose.material3.Icon(Icons.Default.RestartAlt, contentDescription = null)
                    Text(" Start")
                }
            }
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            position?.let { current ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Validated position", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("${current.sideToMove} to move · ${current.legalMoves.size} legal moves · ${current.moveCount} moves in this session")
                        Text(statusLabel(current), fontWeight = FontWeight.SemiBold, color = if (current.isInCheck) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        FenBoardPreview(current.fen.substringBefore(' '))
                        Text(current.fen, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                session?.let { position = it.undo(); engineResult = null; message = "Last local move undone." }
                            }, enabled = current.moveCount > 0 && !isAnalyzing) { Text("Undo") }
                            OutlinedButton(onClick = {
                                session?.let { position = it.reset(); engineResult = null; message = "Returned to the imported position." }
                            }, enabled = current.moveCount > 0 && !isAnalyzing) { Text("Reset") }
                        }
                    }
                }

                Text("Legal moves (tap to apply locally)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 76.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(current.legalMoves, key = { it }) { move ->
                        OutlinedButton(onClick = { applyMove(move) }, enabled = !isAnalyzing, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
                            Text(move, fontSize = 12.sp)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            val currentSession = session ?: return@Button
                            val searchDepth = depth.toIntOrNull()?.coerceIn(1, 40) ?: initialSearchDepth
                            isAnalyzing = true
                            engineResult = null
                            message = "Stockfish is analyzing locally…"
                            scope.launch {
                                val analysis = runCatching {
                                    engine.analyze(
                                        positionCommand = currentSession.uciPositionCommand(),
                                        depth = searchDepth,
                                        moveTimeMs = thinkTimeMs,
                                        skillLevel = engineSkill,
                                        multiPv = multiPv,
                                    )
                                }
                                isAnalyzing = false
                                analysis.onSuccess {
                                    engineResult = it
                                    message = if (it.bestMove == null) "Engine found no legal move for this position." else "Analysis complete. Review the suggestion before applying it."
                                }.onFailure {
                                    message = it.message ?: "Stockfish analysis failed."
                                }
                            }
                        },
                        enabled = !isAnalyzing && current.legalMoves.isNotEmpty(),
                    ) {
                        if (isAnalyzing) CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp), strokeWidth = 2.dp)
                        else androidx.compose.material3.Icon(Icons.Default.Analytics, contentDescription = null)
                        Text(if (isAnalyzing) "Analyzing…" else "Analyze with Stockfish")
                    }
                }
                engineResult?.let { result ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Stockfish suggestion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Best move: ${result.bestMove ?: "No move"}", style = MaterialTheme.typography.titleLarge)
                            if (showEvaluation) Text(StockfishUciEngine.formatEvaluation(result.info))
                            Text("Depth: ${result.info?.depth ?: "—"} · Skill: $engineSkill/20 · Time limit: ${thinkTimeMs} ms")
                            if (result.variations.isNotEmpty()) {
                                Text(if (result.variations.size > 1) "Top engine lines" else "Principal variation", fontWeight = FontWeight.SemiBold)
                                result.variations.forEach { line ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${line.multiPv}. ${if (showEvaluation) StockfishUciEngine.formatEvaluation(line) else "Variation"} · depth ${line.depth ?: "—"}", style = MaterialTheme.typography.bodySmall)
                                        if (line.principalVariation.isNotEmpty()) {
                                            Text(line.principalVariation.take(8).joinToString(" "), style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                            if (result.bestMove != null) {
                                OutlinedButton(onClick = { applyMove(result.bestMove) }) { Text("Apply suggestion to local board") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FenBoardPreview(placement: String) {
    val cells = remember(placement) { parsePlacement(placement) }
    if (cells.size != 64) return
    LazyVerticalGrid(
        columns = GridCells.Fixed(8),
        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
        userScrollEnabled = false,
    ) {
        items(cells.indices.toList()) { index ->
            val row = index / 8
            val column = index % 8
            val piece = cells[index]
            val light = (row + column) % 2 == 0
            Box(
                Modifier.aspectRatio(1f).background(if (light) Color(0xFFE8DCC8) else Color(0xFF718878)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    pieceGlyph(piece),
                    fontSize = 22.sp,
                    color = when {
                        piece == null -> Color.Transparent
                        piece.isUpperCase() -> Color(0xFFFFFCF3)
                        else -> Color(0xFF171717)
                    },
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun parsePlacement(placement: String): List<Char?> {
    val result = mutableListOf<Char?>()
    placement.split('/').forEach { rank ->
        rank.forEach { token ->
            if (token in '1'..'8') repeat(token.digitToInt()) { result += null }
            else result += token
        }
    }
    return result
}

private fun pieceGlyph(piece: Char?): String = when (piece) {
    'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
    'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
    else -> ""
}

private fun statusLabel(position: ChessPositionSnapshot): String = when (position.status) {
    ChessGameStatus.ACTIVE -> "Position active"
    ChessGameStatus.CHECK -> "Check"
    ChessGameStatus.CHECKMATE -> "Checkmate"
    ChessGameStatus.STALEMATE -> "Stalemate"
    ChessGameStatus.DRAW -> "Draw"
}
