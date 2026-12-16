#!/usr/bin/env python3
"""Train ChessPilot's 13-class board-square classifier and export a float32 .tflite model.

Expected data layout:
  ml/dataset/
    empty/*.png
    white_pawn/*.png
    white_knight/*.png
    white_bishop/*.png
    white_rook/*.png
    white_queen/*.png
    white_king/*.png
    black_pawn/*.png
    black_knight/*.png
    black_bishop/*.png
    black_rook/*.png
    black_queen/*.png
    black_king/*.png

Images should be crops of complete board squares (including the square's background),
not isolated transparent piece cut-outs. Use images you own or are licensed to use.
"""

from __future__ import annotations

import argparse
import json
import shutil
from pathlib import Path

import numpy as np
import tensorflow as tf

CLASS_NAMES = [
    "empty",
    "white_pawn",
    "white_knight",
    "white_bishop",
    "white_rook",
    "white_queen",
    "white_king",
    "black_pawn",
    "black_knight",
    "black_bishop",
    "black_rook",
    "black_queen",
    "black_king",
]
IMAGE_SIZE = (128, 128)
BATCH_SIZE = 32
SEED = 2026


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--dataset-dir", type=Path, default=Path("ml/dataset"),
        help="Directory containing one subfolder per class (default: ml/dataset).",
    )
    parser.add_argument("--epochs", type=int, default=35)
    parser.add_argument("--batch-size", type=int, default=BATCH_SIZE)
    parser.add_argument(
        "--output-dir", type=Path, default=Path("ml/output"),
        help="Destination for the training model, report and TFLite export (default: ml/output).",
    )
    parser.add_argument(
        "--android-assets-dir", type=Path, default=Path("app/src/main/assets"),
        help="Destination for the Android model and class labels (default: app/src/main/assets).",
    )
    return parser.parse_args()


def validate_dataset(dataset_dir: Path) -> None:
    supported = {".jpg", ".jpeg", ".png", ".webp", ".bmp"}
    missing: list[str] = []
    low_count: list[str] = []
    for class_name in CLASS_NAMES:
        folder = dataset_dir / class_name
        if not folder.is_dir():
            missing.append(class_name)
            continue
        count = sum(1 for path in folder.rglob("*") if path.suffix.lower() in supported)
        if count < 5:
            low_count.append(f"{class_name} ({count})")
    if missing:
        raise SystemExit("Missing class folders: " + ", ".join(missing))
    if low_count:
        raise SystemExit(
            "Each class needs at least 5 images before training. Insufficient: "
            + ", ".join(low_count)
        )


def build_model() -> tf.keras.Model:
    inputs = tf.keras.Input(shape=(IMAGE_SIZE[0], IMAGE_SIZE[1], 3), dtype=tf.float32, name="rgb_square")
    x = tf.keras.layers.Rescaling(1.0 / 255.0, name="normalize_0_1")(inputs)
    x = tf.keras.layers.RandomContrast(0.12, name="augment_contrast")(x)
    x = tf.keras.layers.RandomTranslation(0.04, 0.04, fill_mode="reflect", name="augment_translation")(x)

    for filters in (32, 64, 96, 128):
        x = tf.keras.layers.Conv2D(filters, 3, padding="same", use_bias=False)(x)
        x = tf.keras.layers.BatchNormalization()(x)
        x = tf.keras.layers.Activation("relu")(x)
        x = tf.keras.layers.MaxPooling2D(pool_size=2)(x)

    x = tf.keras.layers.GlobalAveragePooling2D()(x)
    x = tf.keras.layers.Dropout(0.30)(x)
    x = tf.keras.layers.Dense(128, activation="relu")(x)
    outputs = tf.keras.layers.Dense(len(CLASS_NAMES), activation="softmax", name="class_probabilities")(x)

    model = tf.keras.Model(inputs=inputs, outputs=outputs, name="chesspilot_piece_classifier")
    model.compile(
        optimizer=tf.keras.optimizers.Adam(learning_rate=1e-3),
        loss="categorical_crossentropy",
        metrics=["accuracy"],
    )
    return model


def main() -> None:
    args = parse_args()
    if args.epochs < 1 or args.batch_size < 1:
        raise SystemExit("--epochs and --batch-size must be positive integers.")
    validate_dataset(args.dataset_dir)
    tf.keras.utils.set_random_seed(SEED)

    common = dict(
        directory=str(args.dataset_dir),
        labels="inferred",
        label_mode="categorical",
        class_names=CLASS_NAMES,
        image_size=IMAGE_SIZE,
        batch_size=args.batch_size,
        validation_split=0.20,
        seed=SEED,
    )
    train_ds = tf.keras.utils.image_dataset_from_directory(subset="training", **common)
    val_ds = tf.keras.utils.image_dataset_from_directory(subset="validation", shuffle=False, **common)
    autotune = tf.data.AUTOTUNE
    train_ds = train_ds.cache().shuffle(2048, seed=SEED).prefetch(autotune)
    val_ds = val_ds.cache().prefetch(autotune)

    model = build_model()
    args.output_dir.mkdir(parents=True, exist_ok=True)
    args.android_assets_dir.mkdir(parents=True, exist_ok=True)
    best_model_path = args.output_dir / "piece_classifier_best.keras"
    callbacks = [
        tf.keras.callbacks.ModelCheckpoint(
            filepath=str(best_model_path), monitor="val_accuracy", save_best_only=True,
        ),
        tf.keras.callbacks.EarlyStopping(
            monitor="val_accuracy", patience=6, restore_best_weights=True,
        ),
        tf.keras.callbacks.ReduceLROnPlateau(
            monitor="val_loss", factor=0.4, patience=3, min_lr=1e-5,
        ),
    ]
    model.fit(train_ds, validation_data=val_ds, epochs=args.epochs, callbacks=callbacks)
    metrics = model.evaluate(val_ds, return_dict=True, verbose=0)

    converter = tf.lite.TFLiteConverter.from_keras_model(model)
    tflite_model = converter.convert()
    model_path = args.output_dir / "piece_classifier.tflite"
    android_model_path = args.android_assets_dir / "piece_classifier.tflite"
    model_path.write_bytes(tflite_model)
    shutil.copy2(model_path, android_model_path)
    labels_text = "\n".join(CLASS_NAMES) + "\n"
    (args.output_dir / "piece_classifier_labels.txt").write_text(labels_text, encoding="utf-8")
    (args.android_assets_dir / "piece_classifier_labels.txt").write_text(labels_text, encoding="utf-8")
    report = {
        "model": model_path.name,
        "input": {"shape": [1, 128, 128, 3], "dtype": "float32", "range": "0..255 RGB"},
        "output": {"shape": [1, len(CLASS_NAMES)], "dtype": "float32", "activation": "softmax"},
        "class_order": CLASS_NAMES,
        "validation_metrics": {key: float(value) for key, value in metrics.items()},
        "tensorflow_version": tf.__version__,
    }
    # Build a class-by-class validation report, not just a single aggregate accuracy.
    confusion = np.zeros((len(CLASS_NAMES), len(CLASS_NAMES)), dtype=np.int64)
    for batch_images, batch_labels in val_ds:
        predicted = model(batch_images, training=False).numpy().argmax(axis=1)
        actual = batch_labels.numpy().argmax(axis=1)
        np.add.at(confusion, (actual, predicted), 1)
    class_report = {}
    for index, class_name in enumerate(CLASS_NAMES):
        true_positive = int(confusion[index, index])
        predicted_count = int(confusion[:, index].sum())
        actual_count = int(confusion[index, :].sum())
        class_report[class_name] = {
            "precision": true_positive / predicted_count if predicted_count else 0.0,
            "recall": true_positive / actual_count if actual_count else 0.0,
            "support": actual_count,
        }
    report["per_class"] = class_report
    report["confusion_matrix"] = confusion.tolist()
    report_path = args.output_dir / "piece_classifier_report.json"
    report_path.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")

    # Verify the exported model's tensor contract and that one inference can run.
    interpreter = tf.lite.Interpreter(model_content=tflite_model)
    interpreter.allocate_tensors()
    input_detail = interpreter.get_input_details()[0]
    output_detail = interpreter.get_output_details()[0]
    if input_detail["shape"].tolist() != [1, 128, 128, 3] or input_detail["dtype"] != "float32":
        raise RuntimeError(f"Unexpected TFLite input tensor: {input_detail}")
    if output_detail["shape"].tolist() != [1, len(CLASS_NAMES)] or output_detail["dtype"] != "float32":
        raise RuntimeError(f"Unexpected TFLite output tensor: {output_detail}")
    interpreter.set_tensor(input_detail["index"], tf.zeros([1, 128, 128, 3], dtype=tf.float32).numpy())
    interpreter.invoke()
    prediction = interpreter.get_tensor(output_detail["index"])[0]
    if prediction.shape[0] != len(CLASS_NAMES):
        raise RuntimeError("TFLite smoke test returned an invalid number of classes.")

    print(f"\nTraining export: {model_path}")
    print(f"Android asset: {android_model_path}")
    print(f"Model size: {android_model_path.stat().st_size:,} bytes")
    print(f"Validation metrics: {metrics}")
    print(f"Per-class report: {report_path}")
    print("TFLite input/output contract smoke test: PASS")
    print("Copy or commit the generated asset and rebuild the Android app.")


if __name__ == "__main__":
    main()
