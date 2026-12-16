package com.chesspilot.engine

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import java.io.BufferedWriter
import java.io.Closeable
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.Locale

class StockfishUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class EngineInfo(
    val depth: Int?,
    val scoreCentipawns: Int?,
    val mateIn: Int?,
    val principalVariation: List<String>,
    val multiPv: Int = 1,
)

data class EngineAnalysis(
    val bestMove: String?,
    val info: EngineInfo?,
    val variations: List<EngineInfo> = listOfNotNull(info),
    val engineName: String = "Stockfish",
)

/**
 * Small UCI process adapter for the Stockfish executable produced by the repository's CI build.
 * It never performs screen interaction or plays a move automatically; it only returns analysis.
 */
class StockfishUciEngine(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private val output = Channel<String>(Channel.UNLIMITED)
    private val readerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var process: Process? = null
    private var writer: BufferedWriter? = null
    private var readerJob: Job? = null
    private var initialized = false

    suspend fun analyze(
        positionCommand: String,
        depth: Int = 16,
        moveTimeMs: Int = 1_000,
        skillLevel: Int = 20,
        multiPv: Int = 1,
    ): EngineAnalysis = mutex.withLock {
        require(depth in 1..40) { "Search depth must be between 1 and 40." }
        require(moveTimeMs in 100..30_000) { "Thinking time must be between 100 and 30,000 milliseconds." }
        require(skillLevel in 0..20) { "Engine skill must be between 0 and 20." }
        require(multiPv in 1..5) { "Multi-PV must be between 1 and 5." }
        require(positionCommand.startsWith("position fen ") || positionCommand.startsWith("position startpos")) {
            "Stockfish requires a valid UCI position command."
        }
        require('\n' !in positionCommand && '\r' !in positionCommand) { "Position command must be a single line." }

        ensureStarted()
        send("setoption name Skill Level value $skillLevel")
        send("setoption name MultiPV value $multiPv")
        send("isready")
        awaitLine("readyok", STARTUP_TIMEOUT_MS)
        send("ucinewgame")
        send("isready")
        awaitLine("readyok", STARTUP_TIMEOUT_MS)
        send(positionCommand)
        send("go depth $depth movetime $moveTimeMs")

        val latestInfos = mutableMapOf<Int, EngineInfo>()
        var bestMove: String? = null
        var receivedBestMove = false
        try {
            withTimeout(ANALYSIS_TIMEOUT_MS) {
                while (!receivedBestMove) {
                    val line = output.receive().trim()
                    if (line.startsWith("info ")) {
                        parseStockfishInfoLine(line)?.let { parsed ->
                            if (parsed.scoreCentipawns != null || parsed.mateIn != null) {
                                val previous = latestInfos[parsed.multiPv]
                                if (previous == null || (parsed.depth ?: 0) >= (previous.depth ?: 0)) {
                                    latestInfos[parsed.multiPv] = parsed
                                }
                            }
                        }
                    } else if (line.startsWith("bestmove ")) {
                        val token = line.split(Regex("\\s+")).getOrNull(1)
                            ?: throw StockfishUnavailableException("Stockfish returned an invalid bestmove response.")
                        bestMove = token.takeUnless { it == "(none)" || it == "0000" }
                        receivedBestMove = true
                    }
                }
            }
        } catch (timeout: TimeoutCancellationException) {
            runCatching { send("stop") }
            throw StockfishUnavailableException("Stockfish analysis exceeded the 120-second safety limit.", timeout)
        } catch (cancelled: CancellationException) {
            runCatching { send("stop") }
            throw cancelled
        }
        val variations = latestInfos.values.sortedBy { it.multiPv }
        EngineAnalysis(bestMove = bestMove, info = variations.firstOrNull(), variations = variations)
    }

    private suspend fun ensureStarted() {
        if (process?.isAlive == true && initialized) return
        stopProcess()

        if (Build.VERSION.SDK_INT < ENGINE_MIN_ANDROID_API) {
            throw StockfishUnavailableException(
                "This Stockfish build requires Android 10 (API 29) or newer. Chessboard calibration and local move validation remain available on older supported Android versions.",
            )
        }
        val executable = File(appContext.applicationInfo.nativeLibraryDir, ENGINE_LIBRARY_NAME)
        if (!executable.isFile || !executable.canExecute()) {
            throw StockfishUnavailableException(
                "The Stockfish executable is not installed for this device ABI. Build the APK with the Android Build GitHub Actions workflow; supported engine ABIs are arm64-v8a and armeabi-v7a (ARMv7 with NEON). Android selects the matching native library automatically.",
            )
        }
        ensureArm32NeonSupport()
        val network = withContext(Dispatchers.IO) { installNetwork() }
        val started = try {
            withContext(Dispatchers.IO) {
                ProcessBuilder(executable.absolutePath)
                    .directory(network.parentFile)
                    .redirectErrorStream(true)
                    .start()
            }
        } catch (error: Exception) {
            throw StockfishUnavailableException(
                "Stockfish could not start on this Android device. Engine execution may be unavailable for this device or Android build.",
                error,
            )
        }
        process = started
        writer = BufferedWriter(OutputStreamWriter(started.outputStream, Charsets.UTF_8))
        val reader = InputStreamReader(started.inputStream, Charsets.UTF_8).buffered()
        readerJob = readerScope.launch {
            try {
                while (isActive) {
                    val line = reader.readLine() ?: break
                    output.trySend(line)
                }
            } catch (_: Exception) {
                // Process shutdown closes the stream; the next request reports the process exit.
            }
        }

        send("uci")
        awaitLine("uciok", STARTUP_TIMEOUT_MS)
        // Android 10+ blocks execve() from writable app data directories. The executable is
        // installed by Android in nativeLibraryDir; only the non-executable NNUE data is copied.
        send("setoption name EvalFile value ${network.absolutePath}")
        send("setoption name Threads value 1")
        send("setoption name Hash value 64")
        send("isready")
        awaitLine("readyok", STARTUP_TIMEOUT_MS)
        initialized = true
    }

    private fun ensureArm32NeonSupport() {
        if (android.os.Process.is64Bit() || Build.SUPPORTED_ABIS.none { it == "armeabi-v7a" }) return

        // The packaged ARMv7 engine uses NEON. If /proc/cpuinfo is readable and explicitly
        // reports no NEON/ASIMD feature, fail with a useful message instead of starting a
        // process that would terminate on an unsupported instruction.
        val cpuInfo = runCatching { File("/proc/cpuinfo").readText() }.getOrNull() ?: return
        if (armNeonSupportFromCpuInfo(cpuInfo) == false) {
            throw StockfishUnavailableException(
                "The 32-bit Stockfish build requires an ARMv7 processor with NEON support. Local chess rules remain available on this device.",
            )
        }
    }

    private suspend fun installNetwork(): File {
        val networkName = try {
            appContext.assets.open(NETWORK_NAME_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText().trim() }
        } catch (error: Exception) {
            throw StockfishUnavailableException(
                "The Stockfish NNUE network is missing from this build. Build with the repository GitHub Actions workflow.",
                error,
            )
        }
        if (!networkName.matches(Regex("nn-[a-f0-9]{12}\\.nnue"))) {
            throw StockfishUnavailableException("The bundled Stockfish network manifest is invalid.")
        }

        val directory = File(appContext.noBackupFilesDir, "chesspilot-engine").apply { mkdirs() }
        val destination = File(directory, networkName)
        if (!destination.isFile || destination.length() == 0L) {
            val temporary = File(directory, "$networkName.part")
            try {
                temporary.delete()
                appContext.assets.open("engines/nnue/$networkName").use { input ->
                    temporary.outputStream().use { outputStream -> input.copyTo(outputStream) }
                }
                if (!temporary.isFile || temporary.length() == 0L) {
                    throw StockfishUnavailableException("The Stockfish NNUE data file is empty.")
                }
                if (destination.exists() && !destination.delete()) {
                    throw StockfishUnavailableException("The previous NNUE data file could not be replaced.")
                }
                if (!temporary.renameTo(destination)) {
                    temporary.copyTo(destination, overwrite = true)
                    temporary.delete()
                }
            } catch (error: Exception) {
                temporary.delete()
                if (error is StockfishUnavailableException) throw error
                throw StockfishUnavailableException("The Stockfish NNUE data file could not be installed.", error)
            }
        }
        if (!destination.isFile || destination.length() == 0L) {
            throw StockfishUnavailableException("The Stockfish NNUE data file is empty.")
        }
        return destination
    }

    private suspend fun awaitLine(expected: String, timeoutMs: Long) {
        withTimeout(timeoutMs) {
            while (true) {
                if (output.receive().trim() == expected) return@withTimeout
            }
        }
    }

    private fun send(command: String) {
        val current = writer ?: throw StockfishUnavailableException("Stockfish input stream is not available.")
        try {
            current.write(command)
            current.newLine()
            current.flush()
        } catch (error: Exception) {
            throw StockfishUnavailableException("Could not send a command to Stockfish.", error)
        }
    }


    private fun stopProcess() {
        runCatching {
            writer?.write("quit\n")
            writer?.flush()
        }
        runCatching { process?.destroy() }
        runCatching { process?.destroyForcibly() }
        runCatching { writer?.close() }
        writer = null
        process = null
        initialized = false
        readerJob?.cancel()
        readerJob = null
        while (output.tryReceive().isSuccess) Unit
    }

    override fun close() {
        stopProcess()
        output.close()
        readerScope.cancel()
    }

    companion object {
        private const val STARTUP_TIMEOUT_MS = 30_000L
        private const val ANALYSIS_TIMEOUT_MS = 120_000L
        private const val ENGINE_LIBRARY_NAME = "libstockfish.so"
        private const val NETWORK_NAME_ASSET = "engines/nnue/default-network.txt"
        private const val ENGINE_MIN_ANDROID_API = 29

        fun formatEvaluation(info: EngineInfo?): String {
            info ?: return "No evaluation received"
            info.mateIn?.let { return "Mate in $it (side to move perspective)" }
            info.scoreCentipawns?.let {
                val pawns = it / 100.0
                return String.format(Locale.US, "%+.2f pawns (side to move perspective)", pawns)
            }
            return "Evaluation unavailable"
        }
    }
}

/** Returns null when the CPU feature list is absent or unreadable in the supplied text. */
internal fun armNeonSupportFromCpuInfo(cpuInfo: String): Boolean? {
    val featureLine = cpuInfo.lineSequence().firstOrNull {
        it.substringBefore(':').trim().equals("Features", ignoreCase = true)
    } ?: return null
    return featureLine.substringAfter(':', "")
        .trim()
        .split(Regex("\\s+"))
        .any { it.equals("neon", ignoreCase = true) || it.equals("asimd", ignoreCase = true) }
}

/** Parses a Stockfish UCI info line into a testable value object. */
internal fun parseStockfishInfoLine(line: String): EngineInfo? {
    if (!line.startsWith("info ")) return null
    val tokens = line.trim().split(Regex("\\s+"))
    val depth = tokens.indexOf("depth").takeIf { it >= 0 }?.let { tokens.getOrNull(it + 1)?.toIntOrNull() }
    val multiPv = tokens.indexOf("multipv").takeIf { it >= 0 }?.let { tokens.getOrNull(it + 1)?.toIntOrNull() } ?: 1
    val scoreIndex = tokens.indexOf("score")
    var cp: Int? = null
    var mate: Int? = null
    if (scoreIndex >= 0) {
        val scoreType = tokens.getOrNull(scoreIndex + 1)
        val value = tokens.getOrNull(scoreIndex + 2)?.toIntOrNull()
        when (scoreType) {
            "cp" -> cp = value
            "mate" -> mate = value
        }
    }
    val pvIndex = tokens.indexOf("pv")
    val pv = if (pvIndex >= 0) tokens.drop(pvIndex + 1).filter {
        it.matches(Regex("[a-h][1-8][a-h][1-8][qrbn]?"))
    } else emptyList()
    if (depth == null && cp == null && mate == null && pv.isEmpty()) return null
    return EngineInfo(depth, cp, mate, pv, multiPv)
}
