# Development checklist

## Kotlin / LiteRT compatibility
The Kotlin Android and Compose compiler plugins share the `kotlin` version in
`gradle/libs.versions.toml`. Keep them aligned. LiteRT 2.4.1 contains Kotlin
metadata 2.4.0, so this project uses Kotlin 2.4.21 or newer within the 2.4
release line; Kotlin 2.0.x cannot read that metadata. The current Kotlin Gradle
plugin version is compatible with this project's AGP 8.7.3 and Gradle 8.9.


## Phase 1 — Foundation
- [x] Kotlin / Compose project shell
- [x] MVVM settings state
- [x] Home, settings, and about screens
- [x] GitHub Actions debug build and signing-key generation workflows

## Phase 2 — Capture and calibration
- [x] MediaProjection permission launcher
- [x] MediaProjection foreground service and visible Stop notification
- [x] One-shot local screenshot capture
- [x] App-window resize callback for Android 14+
- [x] Draggable four-corner selector
- [x] Quadrilateral validity checks
- [x] Clean perspective transform and 8×8 visual preview
- [x] White-at-bottom / Black-at-bottom orientation metadata
- [x] Local calibration profile save/load/delete
- [ ] Build and test on a physical Android device
- [ ] Verify Android app-window capture and full-display capture across OEM variants

## Phase 3 — Piece recognition
- [x] Clean board rectification without overlaid grid lines
- [x] 13-class square-classifier interface (empty + 12 piece types)
- [x] LiteRT Interpreter integration with tensor-shape/type checks
- [x] Per-square RGB preprocessing and inference
- [x] Configurable confidence threshold from Settings
- [x] White-bottom / black-bottom algebraic square mapping
- [x] Piece-placement FEN generation
- [x] Missing/duplicate king and low-confidence warnings
- [x] Manual square correction and copy-to-clipboard
- [x] Dataset layout and reproducible TensorFlow training/export script
- [ ] Collect a licensed, representative dataset for all 13 classes
- [ ] Train and add `piece_classifier.tflite` to app assets
- [ ] Measure per-class precision/recall on held-out board themes and devices
- [ ] Build and test on physical Android devices with the trained model

## Phase 4 — Chess state and engine
- [ ] Recover or request side-to-move and special-state metadata
- [ ] Build complete FEN only when all required state fields are known
- [ ] Legal position validation
- [ ] Stockfish UCI integration

## Later phases
- [ ] Session history
- [ ] Floating controls and user-confirmed accessibility interaction, where supported and permitted
- [x] Signed release build workflow, one-secret key loading, signature verification, and release publishing
