# Digit Recognizer V2 (Java 21 + Maven)

Digit Recognizer V2 upgrades the original single-digit MNIST demo into a multi-symbol handwritten recognition app written entirely in Java.

It now supports:

- digit-only recognition for single or multiple handwritten digits on the same canvas
- reconstruction of 2-digit, 3-digit, and 4-digit integers such as `42`, `314`, `2026`, and `0007`
- optional arithmetic symbol recognition for `+`, `-`, `*`, and `x`
- evaluation of simple expressions such as `12+8`, `45-19`, `6*7`, and `24x3`
- manual connected-component segmentation for 1 to 6 symbols
- an upgraded Swing GUI with segmented-symbol previews, per-symbol confidence bars, processed 28x28 previews, a bounding-box overlay toggle, and a demo-expression loader

The entire pipeline remains local and framework-free:

- no Python
- no OpenCV
- no OCR engines
- no external ML APIs

## What's New In V2

- Multi-symbol segmentation from a single drawing canvas
- Left-to-right symbol ordering
- Integer reconstruction from digit sequences
- Simple arithmetic parsing and evaluation
- Extended classifier workflow for digits plus operators
- Synthetic operator dataset generation written in Java
- Automatic preference for the extended model in the GUI when it exists
- Segmented thumbnail gallery with per-symbol confidence bars
- Verification utility for parsing and segmentation

## Project Modes

The project now supports two model workflows.

### 1. Digit-Only Mode

This is the original MNIST-style classifier:

- classes: `0 1 2 3 4 5 6 7 8 9`
- default output model: `models/mnist-digit-model.drm`
- useful when you only want handwritten number recognition

### 2. Extended Symbol Mode

This adds arithmetic symbols:

- classes: `0 1 2 3 4 5 6 7 8 9 + - * x`
- default output model: `models/mnist-symbol-model.drm`
- useful for handwritten expressions such as `12+8` or `24x3`

The GUI tries to load `models/mnist-symbol-model.drm` first. If it does not exist, it falls back to `models/mnist-digit-model.drm`.

## Requirements

- Java 21+
- Maven 3.9+

Check your setup with:

```bash
java -version
mvn -version
```

## Project Structure

```text
digit-recognizer/
  pom.xml
  README.md
  data/
  models/
  src/main/java/com/arya/digitrec/...
```

## MNIST Dataset Setup

Download the standard MNIST IDX files from a common mirror such as:

- https://storage.googleapis.com/cvdf-datasets/mnist/

Place the uncompressed files under `data/` with these exact names:

- `train-images-idx3-ubyte`
- `train-labels-idx1-ubyte`
- `t10k-images-idx3-ubyte`
- `t10k-labels-idx1-ubyte`

## Build

Compile the project:

```bash
mvn clean compile
```

Package it:

```bash
mvn clean package
```

## How Segmentation Works

The multi-symbol recognition path uses a manual segmentation pipeline:

1. Capture the current drawing canvas as an image.
2. Convert the canvas to grayscale.
3. Threshold the image into a foreground mask.
4. Run 8-connected component analysis over foreground pixels.
5. Ignore tiny components using configurable minimum pixel-count and area thresholds.
6. Sort surviving symbol components from left to right.
7. Expand each bounding box with padding.
8. Crop each symbol independently.
9. Normalize each crop into a 28x28 MNIST-style input:
   - preserve aspect ratio
   - fit inside a 20x20 inner box
   - center on a 28x28 canvas
   - shift by center of mass
   - flatten to the network input vector

This works well for spaced handwritten symbols. It is intentionally simple and deterministic.

## How Operator Training Data Is Generated

The extended model uses:

- real MNIST digit samples for classes `0-9`
- synthetic Java-generated samples for `+`, `-`, `*`, and `x`

Operator samples are generated entirely in Java and kept in memory during training.

For each operator class, the generator creates many variants by changing:

- font family: `SansSerif`, `Serif`, `Monospaced`, `Dialog`, `DialogInput`
- font style: plain or bold
- stroke thickness for geometric symbols
- scale
- translation
- small rotation
- small shear
- rendering style:
  - geometric line-based operator drawing
  - text/font-based operator drawing

Each synthetic sample is rendered on a larger black canvas, then passed through the same normalization pipeline used for handwritten input so the final training examples match the 28x28 network input format.

## How To Train Digit-Only Model

Train the original MNIST digit recognizer:

```bash
mvn exec:java -Dexec.mainClass="com.arya.digitrec.TrainApp" -Dexec.args="--mode=digits --model=models/mnist-digit-model.drm"
```

Example with custom hyperparameters:

```bash
mvn exec:java -Dexec.mainClass="com.arya.digitrec.TrainApp" -Dexec.args="--mode=digits --epochs=18 --learningRate=0.01 --batchSize=64 --hidden1=128 --hidden2=64 --seed=42 --model=models/mnist-digit-model.drm"
```

## How To Train Extended Symbol Model

Train the mixed digit-plus-operator recognizer:

```bash
mvn exec:java -Dexec.mainClass="com.arya.digitrec.TrainApp" -Dexec.args="--mode=extended --model=models/mnist-symbol-model.drm"
```

Example with explicit synthetic operator sample counts:

```bash
mvn exec:java -Dexec.mainClass="com.arya.digitrec.TrainApp" -Dexec.args="--mode=extended --operatorTrainPerClass=3500 --operatorTestPerClass=700 --epochs=18 --learningRate=0.01 --batchSize=64 --hidden1=128 --hidden2=64 --seed=42 --model=models/mnist-symbol-model.drm"
```

Useful training flags:

- `--mode=digits|extended`
- `--epochs=18`
- `--learningRate=0.01`
- `--batchSize=64`
- `--hidden1=128`
- `--hidden2=64`
- `--singleHidden`
- `--seed=42`
- `--validationSplit=0.10`
- `--patience=4`
- `--minEpochs=6`
- `--operatorTrainPerClass=3500`
- `--operatorTestPerClass=700`
- `--model=models/custom-model.drm`

The training logs print:

- dataset sizes
- class mapping
- class counts
- per-epoch train/validation metrics
- final test metrics
- confusion matrix
- per-class accuracy

## How To Run The GUI

Start the Swing app:

```bash
mvn exec:java -Dexec.mainClass="com.arya.digitrec.App"
```

The GUI includes:

- drawing canvas
- `Recognize` button
- `Clear` button
- `Load Model` button
- `Load Demo Expression` button
- `Show bounding boxes` toggle
- recognition summary panel
- segmented-symbol thumbnail gallery
- per-symbol confidence bars
- processed 28x28 preview of the first detected symbol

## Example Inputs

Digit sequences:

- `42`
- `314`
- `2026`
- `0007`

Simple arithmetic:

- `12+8`
- `45-19`
- `6*7`
- `24x3`

The parser normalizes `x` to `*` internally for evaluation.

## Expression Parsing Rules

Supported evaluation format:

- `integer`
- `integer + integer`
- `integer - integer`
- `integer * integer`
- `integer x integer`

Supported behavior:

- if every recognized symbol is a digit, the app interprets the sequence as an integer
- if exactly one supported operator appears between two nonnegative integers, the app evaluates it
- otherwise the app still shows the raw recognized sequence and a friendly message instead of crashing

Unsupported examples:

- `1+2+3`
- unary minus such as `-12`
- overlapping multi-operator expressions
- parentheses

## Verification Utility

A lightweight verification entry point is included for parser and segmentation sanity checks:

```bash
mvn exec:java -Dexec.mainClass="com.arya.digitrec.VerificationApp"
```

It:

- checks parser behavior on valid and invalid examples
- renders a deterministic demo image for `12+8`
- runs segmentation on that demo
- saves the result to `target/verification-demo.png`

## Troubleshooting

### Maven says Java 21 is required

Set `JAVA_HOME` to a Java 21+ JDK and verify:

```bash
java -version
mvn -version
```

### Training fails because MNIST files are missing

Make sure these files exist under `data/`:

- `train-images-idx3-ubyte`
- `train-labels-idx1-ubyte`
- `t10k-images-idx3-ubyte`
- `t10k-labels-idx1-ubyte`

### The GUI says no model is loaded

Train a model first, or use `Load Model` to select a saved `.drm` file.

### Arithmetic does not work in the GUI

Make sure the loaded model is the extended symbol model:

- `models/mnist-symbol-model.drm`

If the GUI loads the digit-only model, arithmetic symbols are not part of the classifier output space.

### Recognition is weak on crowded handwriting

Try:

- writing symbols with visible spacing
- avoiding symbol overlap
- drawing medium-thick strokes
- keeping the expression roughly centered

### A saved model will not load

The model loader validates:

- file header
- version
- layer sizes
- weight row sizes
- label metadata

If the file is truncated or malformed, the error message should identify the failing section.

## Limitations

- Segmentation is based on connected components, so overlapping or fully touching symbols can merge into one component.
- The parser supports only one operator between two nonnegative integers.
- Division is not enabled in this build.
- Synthetic operator data is useful but still less diverse than a large real handwritten symbol dataset.
- The GUI preview and evaluation are only as good as the currently loaded model.

## Notes For Portfolio / Review

This project intentionally keeps the core logic explicit and readable:

- manual neural network implementation
- manual preprocessing
- manual connected-component segmentation
- manual arithmetic parsing and evaluation
- no external OCR or computer-vision libraries
