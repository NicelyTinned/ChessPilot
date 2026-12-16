# Phase 4 architecture

## Rules and state

`com.chesspilot.chess.ChessFen` builds and validates six-field FEN values from Phase 3's placement-only FEN plus user-confirmed metadata. It verifies rank widths, piece symbols, exactly one king per side, castling-right ordering, en-passant square format, and move counters.

`ChessGameSession` wraps Chesslib 1.3.7. It owns a stateful board, returns snapshots with legal UCI moves and game status, and applies/undoes only moves returned by legal-move generation. UCI history from the current app session is retained for Stockfish's `position fen ... moves ...` command. Imported screenshots start a new local history because moves before the screenshot cannot be recovered from pixels.

Chesslib is licensed under Apache-2.0. The dependency is resolved from JitPack using version 1.3.7.

## Engine

`StockfishUciEngine` starts the separately compiled Stockfish 19 executable and speaks the text-based UCI protocol. It returns the best move, depth, score and principal variations. Search depth, move-time limit, Skill Level and MultiPV are passed from the app settings. It uses one thread and a 64 MB hash by default, and it does not interact with another app or execute moves there.

CI builds the engine from the official `sf_19` source tag using Android NDK 28.2.13676358. It produces `lib/arm64-v8a/libstockfish.so` using `ARCH=armv8` and `lib/armeabi-v7a/libstockfish.so` using `ARCH=armv7-neon`. The latter is 32-bit ARMv7 and requires a CPU with NEON support. Android automatically installs the matching native library into `ApplicationInfo.nativeLibraryDir`; the app then launches `libstockfish.so` from that directory without a manual ABI switch. The executable is not copied into writable app data, because Android 10+ blocks `execve()` from a writable app home directory for apps targeting API 29+. The non-executable NNUE network is shared by both builds, copied to app-private storage and supplied using Stockfish's UCI `EvalFile` option. NDK r28 supports 16 KB ELF alignment by default.

The CI job uploads the matching Stockfish source archive, upstream GPLv3 license, NNUE network, and SHA-256 checksums for both ABI executables and the network as `chesspilot-stockfish-gpl-source`. Preserve those materials with any distributed APK that includes the engine.

## UI flow

The Home screen opens Chess Logic & Analysis. The Calibration / Recognition screen can pass its piece-placement FEN into that screen. Users must confirm side to move, castling, en passant and counters. The screen validates the complete position, displays legal moves, allows local apply/undo, and displays Stockfish analysis. Suggestions are never sent to another app automatically.

## Known build/runtime scope

The GitHub workflow generates Stockfish assets before Gradle packages the APK. A local Gradle build without those generated assets can still compile the app, but Stockfish analysis reports that the engine/network is not bundled. The engine build targets `arm64-v8a` and `armeabi-v7a` (ARMv7 with NEON) using the upstream Stockfish Android NDK compiler target of API 29. Android chooses the ABI-specific library automatically. Stockfish analysis therefore requires Android 10/API 29+ and either a 64-bit ARM device or a 32-bit ARMv7 device with NEON. The rest of ChessPilot remains installable from API 26. Physical-device validation is still required for both packaged binaries, UCI startup, and CPU/battery behavior.
