# ChessPilot architecture

## Current module boundaries

- `ui`: Compose screens and navigation.
- `preferences`: app settings stored using DataStore.
- `capture`: MediaProjection intent contract and one-shot foreground capture service.
- `calibration`: normalized quadrilateral model, validation, profile persistence, and perspective rectification.
- `recognition`: 13-class square classification, coordinate mapping, confidence review, and piece-placement FEN generation.

## Phase 2 data flow

1. `CalibrationScreen` launches `MediaProjectionManager.createScreenCaptureIntent()` through the Activity Result API.
2. After the user consents, the Activity starts `ScreenCaptureService` with the result code, consent data, and a `ResultReceiver`.
3. The service enters foreground with a visible notification.
4. One captured frame is saved under app-private cache; the receiver returns the local file path, capture then stops and resources are released.
5. The user adjusts a normalized `BoardCorners` quadrilateral. `BoardPerspectiveTransform.rectifyBoard` creates a clean rectified board; `rectifyWithGrid` adds only a visual grid for the calibration preview.
6. The user selects White-at-bottom or Black-at-bottom orientation. `CalibrationRepository` stores the profile name, normalized corner coordinates, and orientation in app-private preferences.

## Phase 3 recognition data flow

1. The user taps **Recognize pieces** after calibration. No background or continuous capture is performed.
2. `BoardPerspectiveTransform.rectifyBoard` recreates the calibrated board without the preview grid lines so those lines do not contaminate the classifier input.
3. `PieceBoardRecognizer` divides the 768×768 image into 64 square crops, applies a configurable inset, and classifies each crop with `PieceClassifier`.
4. `PieceClassifier` runs the bundled `piece_classifier.tflite` model locally through the LiteRT Interpreter API. Its expected input is float32 `[1,128,128,3]` RGB values in the 0..255 range. Its expected output is float32 `[1,13]` softmax values.
5. `PieceClass.modelOrder` is a fixed contract shared with `ml/training/train_piece_classifier.py` and `piece_classifier_labels.txt`.
6. `BoardSquareCoordinates` converts image row/column coordinates to algebraic squares using the selected board orientation.
7. `BoardPositionBuilder` outputs only the FEN piece-placement field. It reports missing/duplicate kings and below-threshold cells. It does not invent side-to-move, castling, en-passant, or move counters.
8. The Compose `RecognitionPanel` highlights uncertain squares and lets the user manually correct any cell. Corrections rebuild the placement field. The user can copy that field to the clipboard.

## Training assets

The model training pipeline lives under `ml/training`. It requires an appropriately licensed dataset in the 13 `ml/dataset/<class>/` folders. No trained weights are checked in by default: without the training dataset there is no honest way to claim model accuracy. Training exports `app/src/main/assets/piece_classifier.tflite`, the label order, and a validation report. If the model asset is absent, the app displays a setup error rather than fake detections.

## Geometry

Corner order is clockwise: top-left, top-right, bottom-right, bottom-left. `BoardCorners.isValid()` rejects out-of-bounds points, crossed/concave geometry, tiny area, and near-zero edges. Normalized points let profiles survive resolution changes, but the user may need to re-adjust them when the board moves or changes aspect ratio.

## Lifecycle and privacy constraints

- A fresh user consent result is required for each capture session.
- Capture remains one-shot and visible to the user.
- Board processing and inference run locally; the app does not upload screenshots.
- The model processes only the calibrated board crop, not unrelated screen content.
- Low-confidence predictions are surfaced for review and are not silently treated as ground truth.
- No continuous screen polling or automatic move execution is part of Phases 1–3.
