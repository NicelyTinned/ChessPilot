# ChessPilot architecture

## Layers (single `app` module for now; package-by-feature, split into Gradle modules if build times demand)
ui (Compose, ViewModels) -> domain (chess, recognition, engine interfaces; pure Kotlin) -> data (Room, DataStore, TFLite, Stockfish process, MediaProjection).
Dependencies point inward; Android types never leak into `chess/` so it is JVM-unit-testable.

## Gaps found in the spec (decisions needed / proposed)
1. **Stockfish distribution**: GPLv3. Shipping it makes the app GPL. Proposal: bundle prebuilt arm64-v8a/armeabi-v7a/x86_64 binaries as native libs (`jniLibs/*/libstockfish.so`, run via ProcessBuilder from `nativeLibraryDir`, since Android 10+ blocks exec from app data dirs). NNUE net file in assets, copied to filesDir.
2. **Chess rules library**: no maintained Android-ready Kotlin one is guaranteed; options: `bhlangonijr/chesslib` (Java, MIT) or own move generator. Proposal: chesslib behind a `ChessRules` interface, with perft tests.
3. **Training data**: no dataset ships with the spec. Proposal: synthetic generation from multiple open-licensed piece sets x board themes x highlight overlays, plus real screenshots from the target game. Model quality can't be promised until measured on a held-out set.
4. **Foreground service**: MediaProjection on Android 10+ requires a foreground service of type `mediaProjection`; Android 14+ requires fresh consent per capture session and a `FOREGROUND_SERVICE_MEDIA_PROJECTION` permission. Android 15 adds the status-bar capture chip (must not be hidden).
5. **Gesture dispatch**: AccessibilityService `dispatchGesture` taps need `canPerformGestures`; Play Store policy restricts non-accessibility uses of this API. APK sideload is the realistic distribution path; document this.
6. **FLAG_SECURE**: some apps block capture; surface "unsupported" rather than work around it.
7. **Side-to-move / castling / en passant** cannot come from pixels: proposal = infer from move diff between consecutive scans, otherwise ask the user.
8. **Fair play**: state clearly in-app that use is for consenting private games; do not market for rated/online play.
9. Missing from spec: logging, crash reporting (local only), localization, signing-key handling, CI, ProGuard rules for TFLite, min/target SDK policy (chosen: min 26, target 35).

## Dependency plan (added per phase, not before)
P2: OpenCV (Android SDK module/maven), CameraX not needed. P3: LiteRT/TensorFlow Lite + support lib. P4: chesslib. P5: Stockfish binaries. P3/P4: Room (+ KSP).

## Checklist
- [x] P1 project skeleton, version catalog, theme, nav, Home, Settings (DataStore), About, unit test (written, unbuilt)
- [ ] P1 verify: sync, build, run tests on a real SDK machine
- [ ] P2 capture service + consent flow, calibration UI (4 handles), perspective warp, grid, Room profiles
- [ ] P3 dataset generator, training, TFLite export, preprocessing, confidence gating UI
- [ ] P4 board model, FEN, rules, history, state inference, perft/FEN tests
- [ ] P5 Stockfish process + UCI client, analysis screen
- [ ] P6 overlay service, pause/resume/stop, accessibility confirm-to-move
- [ ] P7 device matrix testing, battery/memory profiling
- [ ] P8 signing, release build, docs
