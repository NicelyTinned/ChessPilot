# ChessPilot piece recognition model

Phase 3 uses an on-device 13-class classifier. The training code is provided, but **no trained weights are included** because the project does not yet contain a licensed, representative chessboard image dataset. The Android UI intentionally reports a missing model rather than returning fabricated classifications.

## 1. Dataset layout

Create a folder for each exact class name under `ml/dataset/`:

```text
ml/dataset/
├── empty/
├── white_pawn/
├── white_knight/
├── white_bishop/
├── white_rook/
├── white_queen/
├── white_king/
├── black_pawn/
├── black_knight/
├── black_bishop/
├── black_rook/
├── black_queen/
└── black_king/
```

Put square crops in each folder. A crop should contain the complete square (piece plus its board-square background), with a small border around the piece. Do not use transparent cut-outs as the training examples. Include the board styles the app should recognize: several piece sets, both square colors, different screen sizes, lighting, highlights, selected squares, and empty squares. The empty class must include both light and dark square colors.

Use only images you created, captured with permission, or are otherwise licensed to use. Avoid a dataset where one class always has one background color or one visual theme; that creates shortcut learning instead of piece recognition. As a starting target, collect hundreds of varied examples per class. The script requires at least five images per class only to catch setup mistakes; that minimum is not enough for a reliable model.

## 2. Train

Use Python 3.11 in a virtual environment:

```bash
python3.11 -m venv .venv
source .venv/bin/activate
python -m pip install --upgrade pip
python -m pip install -r ml/training/requirements.txt
python ml/training/train_piece_classifier.py --dataset-dir ml/dataset --epochs 35
```

On Windows, activate with `.venv\\Scripts\\activate` instead.

The script trains a small CNN, uses a reproducible class order, reports aggregate and per-class validation metrics plus a confusion matrix, exports a float32 LiteRT/TFLite model, and runs a one-image interpreter smoke test. Outputs are written to `app/src/main/assets/`:

In `ml/output/`:
- `piece_classifier.tflite`
- `piece_classifier_labels.txt`
- `piece_classifier_report.json` (aggregate validation metrics, per-class precision/recall, and confusion matrix)
- `piece_classifier_best.keras`

The script also copies `piece_classifier.tflite` and `piece_classifier_labels.txt` into `app/src/main/assets/` so the Android app can load the trained model.

The app expects a float32 input tensor `[1,128,128,3]` with RGB values in the `0..255` range and a float32 `[1,13]` softmax output. `PieceClass.modelOrder` must remain identical to the order in the training script and labels file.

## 3. Test in the app

Rebuild/install the Android app, capture a chessboard, calibrate its four corners, generate the grid, and tap **Recognize pieces**. Review low-confidence cells and manually correct mistakes. Copying the result exports only the FEN piece-placement field.

A screenshot cannot prove side-to-move, castling availability, en-passant target, or move counters. Do not treat the piece-placement field as a complete FEN until those state fields are independently established.

## 4. Quality gate

Do not treat a low validation loss or a single successful screenshot as proof of general accuracy. Test on held-out board themes and devices that were not used to train the model. Track per-class precision/recall and the confusion matrix, especially `empty` versus piece classes and visually similar pieces. Increase the confidence threshold or require manual review if the test set reveals systematic mistakes.
