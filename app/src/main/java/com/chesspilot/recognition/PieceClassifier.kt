package com.chesspilot.recognition

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PieceModelUnavailableException(message: String) : IllegalStateException(message)
class PieceModelFormatException(message: String) : IllegalStateException(message)

data class PiecePrediction(val piece: PieceClass, val confidence: Float)

/**
 * CPU-only LiteRT Interpreter wrapper for the ChessPilot 13-class model.
 * Model contract: float32 [1,128,128,3] RGB input in the 0..255 range;
 * float32 [1,13] softmax output in PieceClass.modelOrder.
 */
class PieceClassifier(context: Context) : AutoCloseable {
    private val interpreter: Interpreter

    init {
        val modelBytes = try {
            context.applicationContext.assets.open(MODEL_ASSET).use { input -> input.readBytes() }
        } catch (_: java.io.FileNotFoundException) {
            throw PieceModelUnavailableException(
                "The piece model is not installed. Train it using ml/training/train_piece_classifier.py, " +
                    "then copy piece_classifier.tflite into app/src/main/assets/."
            )
        }
        if (modelBytes.isEmpty()) throw PieceModelFormatException("The piece model asset is empty.")
        val modelBuffer = ByteBuffer.allocateDirect(modelBytes.size).order(ByteOrder.nativeOrder())
        modelBuffer.put(modelBytes)
        modelBuffer.rewind()

        interpreter = try {
            Interpreter(modelBuffer, Interpreter.Options().setNumThreads(4))
        } catch (error: Exception) {
            throw PieceModelFormatException("Could not open the piece model: ${error.message ?: error.javaClass.simpleName}")
        }

        val inputShape = interpreter.getInputTensor(0).shape()
        val outputShape = interpreter.getOutputTensor(0).shape()
        if (!inputShape.contentEquals(intArrayOf(1, INPUT_SIZE, INPUT_SIZE, 3))) {
            interpreter.close()
            throw PieceModelFormatException("Unexpected model input shape ${inputShape.contentToString()}; expected [1,128,128,3].")
        }
        if (!outputShape.contentEquals(intArrayOf(1, PieceClass.modelOrder.size))) {
            interpreter.close()
            throw PieceModelFormatException("Unexpected model output shape ${outputShape.contentToString()}; expected [1,13].")
        }
        if (interpreter.getInputTensor(0).dataType() != org.tensorflow.lite.DataType.FLOAT32 ||
            interpreter.getOutputTensor(0).dataType() != org.tensorflow.lite.DataType.FLOAT32
        ) {
            interpreter.close()
            throw PieceModelFormatException("The model must use float32 input and output tensors.")
        }
    }

    @Synchronized
    fun classify(squareBitmap: Bitmap): PiecePrediction {
        val input = bitmapToInput(squareBitmap)
        val output = Array(1) { FloatArray(PieceClass.modelOrder.size) }
        interpreter.run(input, output)
        val scores = output[0]
        val bestIndex = scores.indices.maxByOrNull { scores[it] }
            ?: throw PieceModelFormatException("The model returned no class scores.")
        val confidence = scores[bestIndex].coerceIn(0f, 1f)
        return PiecePrediction(PieceClass.modelOrder[bestIndex], confidence)
    }

    private fun bitmapToInput(source: Bitmap): ByteBuffer {
        val resized = Bitmap.createScaledBitmap(source, INPUT_SIZE, INPUT_SIZE, true)
        try {
            val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
            resized.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
            val buffer = ByteBuffer.allocateDirect(INPUT_SIZE * INPUT_SIZE * 3 * 4)
                .order(ByteOrder.nativeOrder())
            pixels.forEach { pixel ->
                // Training embeds Rescaling(1/255), so feed RGB pixel values as 0..255 floats.
                buffer.putFloat(Color.red(pixel).toFloat())
                buffer.putFloat(Color.green(pixel).toFloat())
                buffer.putFloat(Color.blue(pixel).toFloat())
            }
            buffer.rewind()
            return buffer
        } finally {
            if (resized !== source && !resized.isRecycled) resized.recycle()
        }
    }

    override fun close() = interpreter.close()

    companion object {
        const val MODEL_ASSET = "piece_classifier.tflite"
        const val INPUT_SIZE = 128
    }
}
