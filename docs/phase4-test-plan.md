# Phase 4 test plan: chess rules and Stockfish analysis

## Automated unit tests

- Complete FEN composition and validation.
- Exactly one king per color.
- All eight FEN ranks describe exactly eight squares.
- Castling rights ordering and en-passant-square validation.
- Standard initial position has 20 legal moves.
- Illegal UCI moves are rejected.
- Apply and undo preserve the full FEN state.
- Fool's mate is detected as checkmate.
- A known king-and-queen position is detected as stalemate.
- Both castling directions are generated when rights and occupancy allow them.
- All four promotion choices are generated.
- Stockfish UCI centipawn scores, mate scores, principal variations and MultiPV indexes are parsed.
- ARM CPU feature parsing recognizes NEON/ASIMD and rejects an explicitly unsupported 32-bit processor.

## Android device tests

1. Install an APK produced by the Android Build workflow on an `arm64-v8a` device. Confirm Android selected the 64-bit `libstockfish.so` under the app's native library directory and the NNUE network is installed into app-private storage on first analysis.
2. Install the same APK on a 32-bit `armeabi-v7a` Android 10+ device with NEON support. Confirm Android selected the 32-bit `libstockfish.so` and Stockfish completes a short analysis.
3. Open Chess Logic & Analysis and load the standard starting position.
4. Confirm the app reports 20 legal moves.
5. Apply `e2e4`, verify side-to-move changes to Black and en-passant state is represented in FEN.
6. Undo and verify the original FEN is restored.
7. Configure search depth, time limit, Skill Level and MultiPV in Settings; analyze the start position and confirm the requested values reach Stockfish and the UI displays returned variations.
8. Apply the suggested move only through the app's explicit local confirmation button.
9. Test Fool's mate, stalemate, castling and promotion FENs.
10. Try an unsupported ABI, an ARMv7 CPU without NEON, and an Android 9-or-older device; verify the app explains that Stockfish is unavailable instead of crashing, while local chess rules remain usable.
11. Verify the APK works on a 16 KB page-size Android device, if one is available.
12. Press Back during analysis and verify the Stockfish process is stopped.

## Known limitations

- A still screenshot supplies piece placement only. Side to move, castling rights, en-passant state and move counters must be confirmed by the user.
- Imported screenshot positions begin a new local move history. Repetition information from before the screenshot is unknowable unless the moves are entered separately.
- Phase 4 performs local rules validation and engine analysis. It does not interact with another application's board or execute screen taps.
- The CI build bundles Stockfish for `arm64-v8a` and `armeabi-v7a` (ARMv7 with NEON). Other ABIs and ARMv7 CPUs without NEON do not have engine support.
- Process execution and CPU usage must be tested on physical Android devices. The executable is now packaged through `jniLibs` and launched from Android's `nativeLibraryDir`, rather than from writable app data. A passing host-side unit test does not prove that every vendor build accepts the executable.
- The model weights from Phase 3 are still not included; the recognition feature requires a separately trained `piece_classifier.tflite` asset.
