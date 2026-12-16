# ChessPilot

ChessPilot is a native Android visual chess assistant for private chess games where all participants agree to engine assistance. Screen capture is user-initiated, one-shot, and local to the device.

## Current implementation status

### Phase 1 — Foundation
- Kotlin + Jetpack Compose app foundation.
- MVVM settings state and local preferences.
- Home, settings, and about screens.
- Gradle version catalog and GitHub Actions build/signing workflows.

### Phase 2 — Screen capture and board calibration
- Android MediaProjection consent flow.
- Dedicated media-projection foreground service with a visible notification and Stop action.
- One-shot screenshot saved in app cache; the service stops after the frame is saved.
- Android 14+ app-window capture resize callback.
- Draggable four-corner board calibration with validation against crossed/degenerate quadrilaterals.
- Native Android projective perspective correction and 8×8 grid preview.
- White-at-bottom / black-at-bottom orientation metadata.
- Up to 20 local calibration profiles; only normalized corner coordinates and orientation are stored, never screenshots.

### Phase 3 — Piece recognition (model training data still required)
- LiteRT Interpreter dependency and a fixed 13-class model contract.
- Clean perspective rectification, local 64-square inference, confidence thresholds, orientation-aware square naming, piece-placement FEN generation, and king-count warnings.
- Recognition grid with tap-to-correct cells and copy-to-clipboard.
- Reproducible TensorFlow training pipeline under `ml/training/`.

**Model weights are not included.** The app requires a trained `piece_classifier.tflite` file in `app/src/main/assets/`. No accuracy is claimed because the project does not include a licensed representative dataset. See `ml/README.md`. Until the asset is added, the app reports that the model is missing rather than fabricating detections.

A still image provides piece placement only. Side-to-move, castling rights, en-passant target and move counters must be tracked during play or confirmed by the user.

### Phase 4 — Chess logic and Stockfish analysis
- Complete six-field FEN composition and validation.
- Chesslib 1.3.7 integration for legal moves, checks, checkmate, stalemate, draws, castling, en passant and promotions.
- Local stateful move history with apply, undo, reset and UCI move export.
- Chess Logic & Analysis screen, including position confirmation, legal move list, local move application, undo and reset.
- Stockfish 19 UCI process adapter with configurable search depth, time limit, skill level and MultiPV, plus score, principal variations and best-move display. Suggestions are only applied to the local analysis board after a user tap.
- CI builds Stockfish 19 for `arm64-v8a` and 32-bit `armeabi-v7a` (ARMv7 with NEON) from the upstream `sf_19` tag. Both executables are packaged under `jniLibs`; Android automatically installs the matching ABI in the app native-library directory. The shared NNUE network is copied to app-private storage at engine startup.
- CI uploads the corresponding Stockfish source archive, GPLv3 license, network and checksums. See `docs/phase4-architecture.md` and `third_party/stockfish/README.md`.

**Not yet implemented:** trained recognition-model weights, automatic game-history capture, continuous board monitoring, or accessibility-based move interaction. ChessPilot currently analyzes locally and does not control another app.

### Phase 5 — Visible floating controls and session metadata
- Explicit session start, resume and end actions on the dashboard.
- Optional Android overlay permission opens a draggable floating panel with Open, Hide and End controls.
- A persistent foreground notification makes the floating-controls service visible while active.
- Session metadata (start time, active state and successful one-shot capture count) is stored locally in private app preferences. Screenshots and board contents are not added to session history.
- The floating panel does not inspect, click, drag, or otherwise control another app. Screen capture still requires Android's per-capture MediaProjection consent and remains one-shot.

The overlay is optional. If permission is declined, ChessPilot's in-app session and analysis flow remains usable. Hiding the panel stops the overlay service but leaves the session active so it can be resumed from the dashboard; End session closes the saved session. See `docs/phase5-test-plan.md` for device validation.

## Build locally

1. Open this directory in Android Studio with JDK 17 and Android SDK Platform 35 installed.
2. Allow Gradle sync to complete.
3. Run unit tests: `gradle testDebugUnitTest` (or `./gradlew testDebugUnitTest` after generating a wrapper).
4. Build the debug APK: `gradle assembleDebug`.

The project uses Android Gradle Plugin 8.7.3, paired with Gradle 8.9 and JDK 17. The GitHub workflow installs Android Platform 35, Build Tools 34.0.0, and NDK 28.2.13676358 explicitly. NDK r28 produces 16 KB-aligned native binaries by default.

**Important:** the workflow builds Stockfish and downloads the compatible NNUE network before the Gradle APK build. A plain local Gradle build without those generated files can compile the UI and rules code, but Stockfish analysis reports that the engine is not bundled. The engine targets `arm64-v8a` and `armeabi-v7a` (32-bit ARMv7 with NEON) on Android 10/API 29 or newer; Android automatically selects the binary matching the installed app ABI. Very old ARMv7 CPUs without NEON, other ABIs, and Android 9 or older do not have Stockfish support. The rest of the application retains its API 26 minimum, so local chess rules remain available on those devices.

## Phase 2 capture flow

1. Open **Start New Session**.
2. Tap **Capture screen** and approve Android's screen-sharing prompt.
3. Select the target game window where Android offers that choice. If you select the entire display, switch to the intended chessboard promptly after approval; ChessPilot waits about 6 seconds before taking one frame.
4. The foreground notification remains visible while capture is active and has a Stop action.
5. After the image loads, drag the four green corner handles to the outside corners of the chessboard.
6. Tap **Generate grid** to create a rectified square preview with an 8×8 overlay.
7. Choose whether White or Black is at the bottom, then name and save a calibration profile. Profiles store normalized coordinates and orientation in private app preferences.

Screen capture requires fresh user approval for every session. Android's system UI can stop projection at any time. The screenshot is written to the app's private cache; it is not uploaded.

## GitHub Actions

- **Android Build** runs unit tests and builds an unsigned debug APK on pushes to `main`/`master`, pull requests, or manual dispatch. It builds Stockfish 19 for `arm64-v8a` and `armeabi-v7a` (ARMv7 NEON), installs the matching NNUE asset, and uploads `chesspilot-debug-apk` plus the `chesspilot-stockfish-gpl-source` materials artifact.
- The same workflow builds and publishes a **signed APK and AAB** for pushed `vMAJOR.MINOR.PATCH` tags. It verifies signatures and publishes SHA-256 checksums with the GitHub Release.
- Release signing uses one GitHub Environment secret, `ANDROID_SIGNING_BUNDLE`, in the `android-release` environment. Generate the key once from **Actions → Generate Android Signing Key**, download and securely back up the `.p12`, delete the artifact, then save the JSON bundle as the environment secret. See [docs/release-signing.md](docs/release-signing.md) for the exact steps.

Signing keys and bundle files stay local until added as the single encrypted GitHub Actions secret. Do not commit them or upload them as workflow artifacts.

## Validation notes

Unit tests cover FEN formatting, move legality, apply/undo, checkmate, stalemate, castling, en passant, promotions, and Stockfish UCI score/MultiPV parsing. Source-level checks can be run locally, but this development environment does not have the Android SDK or Gradle executable installed, so a full Android compile and physical-device test have not been run here. Run the GitHub Actions build or Android Studio build before treating the APK as release-ready.
