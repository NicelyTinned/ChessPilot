package com.chesspilot.ui.recognition

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesspilot.recognition.BoardPositionBuilder
import com.chesspilot.recognition.BoardRecognitionResult
import com.chesspilot.recognition.PieceClass
import com.chesspilot.recognition.SquarePrediction
import kotlin.math.roundToInt

@Composable
fun RecognitionPanel(
    result: BoardRecognitionResult,
    onResultChange: (BoardRecognitionResult) -> Unit,
    onAnalyzePosition: (String) -> Unit,
    onCopyPlacement: () -> Unit,
) {
    var selectedSquare by remember { mutableStateOf<String?>(null) }
    val selected = result.squares.firstOrNull { it.square == selectedSquare }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Piece recognition", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            "Tap any square to correct its classification. Low-confidence squares are highlighted; corrections update the piece-placement FEN.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(8),
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            userScrollEnabled = false,
        ) {
            items(result.squares, key = { it.square }) { square ->
                RecognitionSquare(square = square, threshold = result.confidenceThreshold, onClick = { selectedSquare = square.square })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Text(
                    "${result.lowConfidenceSquares.size} uncertain",
                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text(
                    "${result.squares.count { it.manuallyCorrected }} corrected",
                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Text("Piece-placement FEN", style = MaterialTheme.typography.titleSmall)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Text(
                result.placementFen,
                Modifier.fillMaxWidth().padding(12.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
        Text(
            "This is only the piece-placement field, not a complete FEN. Side to move, castling rights, en passant and move counters cannot be recovered from a still image alone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        result.warnings.forEach { warning ->
            Text("• $warning", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = { onAnalyzePosition(result.placementFen) }, modifier = Modifier.fillMaxWidth()) {
            Text("Continue to chess analysis")
        }
        OutlinedButton(onClick = onCopyPlacement, modifier = Modifier.fillMaxWidth()) {
            Text("Copy piece-placement FEN")
        }
    }

    if (selected != null) {
        AlertDialog(
            onDismissRequest = { selectedSquare = null },
            title = { Text("Correct ${selected.square}") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    PieceClass.modelOrder.forEach { piece ->
                        TextButton(
                            onClick = {
                                onResultChange(BoardPositionBuilder.correctSquare(result, selected.square, piece))
                                selectedSquare = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("${piece.glyph}   ${piece.displayName}", modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedSquare = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RecognitionSquare(square: SquarePrediction, threshold: Float, onClick: () -> Unit) {
    val isDark = (square.row + square.column) % 2 == 1
    val background = when {
        !square.manuallyCorrected && square.confidence < threshold -> MaterialTheme.colorScheme.tertiaryContainer
        square.manuallyCorrected -> MaterialTheme.colorScheme.secondaryContainer
        isDark -> Color(0xFF718878)
        else -> Color(0xFFE6DCC8)
    }
    val pieceColor = when (square.piece) {
        PieceClass.EMPTY -> if (isDark) Color(0xFFDCE7DD) else Color(0xFF67766A)
        in PieceClass.WHITE_PAWN..PieceClass.WHITE_KING -> Color(0xFFFFFCF3)
        else -> Color(0xFF15191A)
    }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .padding(1.dp)
            .background(background, MaterialTheme.shapes.extraSmall)
            .clickable(onClick = onClick)
            .padding(1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(square.square, fontSize = 7.sp, color = if (isDark) Color.White else Color.DarkGray, lineHeight = 8.sp)
            Text(square.piece.glyph, fontSize = 19.sp, color = pieceColor, lineHeight = 20.sp)
            Text(
                if (square.manuallyCorrected) "edit" else "${(square.confidence * 100).roundToInt()}%",
                fontSize = 6.sp,
                color = if (isDark) Color.White else Color.DarkGray,
                lineHeight = 7.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
