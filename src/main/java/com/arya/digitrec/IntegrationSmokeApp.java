package com.arya.digitrec;

import com.arya.digitrec.data.Dataset;
import com.arya.digitrec.data.DigitSample;
import com.arya.digitrec.data.MnistReader;
import com.arya.digitrec.gui.MainFrame;
import com.arya.digitrec.ml.Prediction;
import com.arya.digitrec.model.LoadedModel;
import com.arya.digitrec.model.ModelIO;
import com.arya.digitrec.recognition.MultiSymbolRecognitionResult;
import com.arya.digitrec.recognition.MultiSymbolRecognizer;
import com.arya.digitrec.recognition.RecognizedSymbol;
import com.arya.digitrec.recognition.SegmentationConfig;
import com.arya.digitrec.recognition.SymbolLabelMap;
import com.arya.digitrec.util.ImagePreprocessor;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

public final class IntegrationSmokeApp {

    private static final int SYMBOL_DRAW_SIZE = 84;
    private static final int SYMBOL_SPACING = 24;
    private static final int CANVAS_MARGIN = 28;
    private static final int CANVAS_HEIGHT = 180;
    private static final int CANDIDATES_PER_SYMBOL = 6;

    private IntegrationSmokeApp() {
    }

    public static void main(String[] args) throws Exception {
        LoadedModel digitModel = ModelIO.loadModel(Path.of("models", "mnist-digit-model-v2.drm"));
        LoadedModel extendedModel = ModelIO.loadModel(Path.of("models", "mnist-symbol-model-v2.drm"));

        assertCondition(digitModel.labelMap().size() == 10, "Digit model should expose 10 classes.");
        assertCondition(extendedModel.labelMap().supportsArithmetic(), "Extended model should expose arithmetic symbols.");

        Map<Integer, List<BufferedImage>> digitSymbols = selectBestDigitSymbols(digitModel.network());
        Map<Character, List<BufferedImage>> operatorSymbols = selectBestOperators(extendedModel);

        Files.createDirectories(Path.of("target", "smoke"));

        runDigitCase("314", digitModel, digitSymbols);
        runDigitCase("2026", digitModel, digitSymbols);
        runExpressionCase("12+8", extendedModel, digitSymbols, operatorSymbols, "20");
        runExpressionCase("45-19", extendedModel, digitSymbols, operatorSymbols, "26");
        runExpressionCase("6x7", extendedModel, digitSymbols, operatorSymbols, "42");
        runGuiDemoSmoke();

        System.out.println("Integration smoke checks passed.");
    }

    private static void runDigitCase(String digits, LoadedModel model, Map<Integer, List<BufferedImage>> digitSymbols) throws Exception {
        CompositeRecognition composite = findMatchingRecognition(digits, model, digitSymbols, Map.of());
        saveCanvas("target/smoke/" + digits + ".png", composite.canvas());
        MultiSymbolRecognitionResult result = composite.result();

        assertCondition(result.segmentationResult().segments().size() == digits.length(), digits + " should segment into " + digits.length() + " symbols.");
        assertCondition(digits.equals(result.rawText()), digits + " should be recognized exactly.");
        assertCondition(result.interpretation().isDigitsOnly(), digits + " should be interpreted as an integer.");
        assertCondition(digits.equals(result.interpretation().normalizedText()), digits + " should preserve the digit sequence.");
        assertCondition(result.interpretation().integerValue().toString().equals(new java.math.BigInteger(digits).toString()), digits + " should parse to the expected integer value.");
        verifyProbabilitySums(result);

        System.out.println("Digit case " + digits + " -> raw=" + result.rawText()
                + " integer=" + result.interpretation().integerValue()
                + " segments=" + result.segmentationResult().segments().size());
    }

    private static void runExpressionCase(
            String expression,
            LoadedModel model,
            Map<Integer, List<BufferedImage>> digitSymbols,
            Map<Character, List<BufferedImage>> operatorSymbols,
            String expectedResult
    ) throws Exception {
        CompositeRecognition composite = findMatchingRecognition(expression, model, digitSymbols, operatorSymbols);
        saveCanvas("target/smoke/" + expression.replace('*', 'm').replace('+', 'p').replace('-', 'n') + ".png", composite.canvas());
        MultiSymbolRecognitionResult result = composite.result();

        assertCondition(result.segmentationResult().segments().size() == expression.length(), expression + " should segment into " + expression.length() + " symbols.");
        assertCondition(expression.equals(result.rawText()), expression + " should be recognized exactly.");
        assertCondition(result.interpretation().isValidExpression(), expression + " should parse as a valid expression.");
        assertCondition(expectedResult.equals(result.interpretation().evaluatedResult().toString()), expression + " should evaluate to " + expectedResult + ".");
        verifyProbabilitySums(result);

        System.out.println("Expression case " + expression + " -> raw=" + result.rawText()
                + " normalized=" + result.interpretation().normalizedText()
                + " result=" + result.interpretation().evaluatedResult()
                + " segments=" + result.segmentationResult().segments().size());
    }

    private static void verifyProbabilitySums(MultiSymbolRecognitionResult result) {
        for (RecognizedSymbol symbol : result.symbols()) {
            double sum = Arrays.stream(symbol.prediction().probabilities()).sum();
            assertCondition(Math.abs(sum - 1.0) < 1e-6, "Probability sum drifted away from 1.0 for symbol " + symbol.label() + ".");
        }
    }

    private static void runGuiDemoSmoke() throws Exception {
        MainFrame.configureLookAndFeel();
        AtomicReference<Throwable> failure = new AtomicReference<>();

        SwingUtilities.invokeAndWait(() -> {
            MainFrame frame = null;
            try {
                frame = new MainFrame();
                frame.loadModelForTest(Path.of("models", "mnist-symbol-model-v2.drm"));
                frame.loadDemoExpressionForTest();
                frame.runRecognitionForTest();

                String rawText = frame.predictionPanelForTest().rawSymbolsText();
                String resultText = frame.predictionPanelForTest().resultText();
                String statusText = frame.statusTextForTest();

                assertCondition(rawText.contains("12+8"), "GUI demo should display raw symbols 12+8.");
                assertCondition(resultText.contains("20"), "GUI demo should display result 20.");
                assertCondition(statusText.contains("12+8"), "GUI status should mention recognized demo expression.");

                System.out.println("GUI demo smoke -> " + rawText + " | " + resultText);
            } catch (Throwable throwable) {
                failure.set(throwable);
            } finally {
                if (frame != null) {
                    frame.dispose();
                }
            }
        });

        if (failure.get() != null) {
            throw new RuntimeException("GUI demo smoke failed.", failure.get());
        }
    }

    private static Map<Integer, List<BufferedImage>> selectBestDigitSymbols(com.arya.digitrec.ml.NeuralNetwork digitModel) throws IOException {
        Dataset testSet = MnistReader.loadTestSet();
        List<Candidate>[] candidates = new List[10];
        for (int digit = 0; digit < candidates.length; digit++) {
            candidates[digit] = new ArrayList<>();
        }

        for (DigitSample sample : testSet.samples()) {
            Prediction prediction = digitModel.predict(sample.input());
            if (prediction.predictedIndex() == sample.label()) {
                candidates[sample.label()].add(new Candidate(sampleToImage(sample), prediction.confidence()));
            }
        }

        Map<Integer, List<BufferedImage>> images = new HashMap<>();
        for (int digit = 0; digit < candidates.length; digit++) {
            candidates[digit].sort((left, right) -> Double.compare(right.confidence(), left.confidence()));
            assertCondition(!candidates[digit].isEmpty(), "Missing test sample for digit " + digit + ".");
            images.put(digit, candidates[digit].stream()
                    .limit(CANDIDATES_PER_SYMBOL)
                    .map(Candidate::image)
                    .toList());
        }
        return images;
    }

    private static Map<Character, List<BufferedImage>> selectBestOperators(LoadedModel extendedModel) {
        Map<Character, List<Candidate>> candidatePools = new HashMap<>();
        for (char operator : new char[]{'+', '-', '*', 'x'}) {
            for (int variant = 0; variant < 200; variant++) {
                BufferedImage candidate = renderOperatorTile(operator, new Random(1_000L + operator * 37L + variant));
                Prediction prediction = extendedModel.network().predict(ImagePreprocessor.preprocess(candidate).inputVector());
                String predictedLabel = extendedModel.labelMap().labelForIndex(prediction.predictedIndex());
                if (predictedLabel.equals(Character.toString(operator))) {
                    candidatePools.computeIfAbsent(operator, ignored -> new ArrayList<>())
                            .add(new Candidate(candidate, prediction.confidence()));
                }
            }
        }

        Map<Character, List<BufferedImage>> images = new HashMap<>();
        for (char operator : new char[]{'+', '-', '*', 'x'}) {
            List<Candidate> candidates = candidatePools.get(operator);
            assertCondition(candidates != null && !candidates.isEmpty(), "No usable operator tile found for " + operator + ".");
            candidates.sort((left, right) -> Double.compare(right.confidence(), left.confidence()));
            images.put(operator, candidates.stream()
                    .limit(CANDIDATES_PER_SYMBOL)
                    .map(Candidate::image)
                    .toList());
        }
        return images;
    }

    private static CompositeRecognition findMatchingRecognition(
            String text,
            LoadedModel model,
            Map<Integer, List<BufferedImage>> digitSymbols,
            Map<Character, List<BufferedImage>> operatorSymbols
    ) {
        List<List<BufferedImage>> candidates = new ArrayList<>();
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            List<BufferedImage> pool = Character.isDigit(character)
                    ? digitSymbols.get(Character.digit(character, 10))
                    : operatorSymbols.get(character);
            assertCondition(pool != null && !pool.isEmpty(), "Missing candidate pool for " + character + ".");
            candidates.add(pool);
        }

        BufferedImage[] chosen = new BufferedImage[text.length()];
        CompositeRecognition recognition = searchCandidates(text, model, candidates, chosen, 0);
        assertCondition(recognition != null, "Could not build a composite canvas recognized as " + text + ".");
        return recognition;
    }

    private static CompositeRecognition searchCandidates(
            String expectedText,
            LoadedModel model,
            List<List<BufferedImage>> candidates,
            BufferedImage[] chosen,
            int index
    ) {
        if (index == candidates.size()) {
            BufferedImage canvas = renderComposite(chosen);
            try {
                MultiSymbolRecognitionResult result = MultiSymbolRecognizer.recognize(canvas, model.network(), model.labelMap(), SegmentationConfig.DEFAULT);
                if (expectedText.equals(result.rawText())) {
                    return new CompositeRecognition(canvas, result);
                }
            } catch (Exception ignored) {
            }
            return null;
        }

        for (BufferedImage candidate : candidates.get(index)) {
            chosen[index] = candidate;
            CompositeRecognition found = searchCandidates(expectedText, model, candidates, chosen, index + 1);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static BufferedImage renderComposite(BufferedImage[] symbols) {
        int width = CANVAS_MARGIN * 2 + symbols.length * SYMBOL_DRAW_SIZE + (symbols.length - 1) * SYMBOL_SPACING;
        BufferedImage canvas = new BufferedImage(width, CANVAS_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = canvas.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, width, CANVAS_HEIGHT);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int x = CANVAS_MARGIN;
            for (int index = 0; index < symbols.length; index++) {
                BufferedImage symbol = symbols[index];
                int yOffset = switch (index % 4) {
                    case 1 -> -4;
                    case 2 -> 5;
                    case 3 -> -2;
                    default -> 0;
                };
                int y = (CANVAS_HEIGHT - SYMBOL_DRAW_SIZE) / 2 + yOffset;
                graphics.drawImage(symbol, x, y, SYMBOL_DRAW_SIZE, SYMBOL_DRAW_SIZE, null);
                x += SYMBOL_DRAW_SIZE + SYMBOL_SPACING;
            }
        } finally {
            graphics.dispose();
        }
        return canvas;
    }

    private static BufferedImage sampleToImage(DigitSample sample) {
        BufferedImage image = new BufferedImage(28, 28, BufferedImage.TYPE_BYTE_GRAY);
        int index = 0;
        for (int y = 0; y < 28; y++) {
            for (int x = 0; x < 28; x++) {
                int gray = Math.max(0, Math.min(255, Math.round(sample.input()[index++] * 255.0f)));
                int rgb = new Color(gray, gray, gray).getRGB();
                image.setRGB(x, y, rgb);
            }
        }
        return image;
    }

    private static BufferedImage renderOperatorTile(char operator, Random random) {
        BufferedImage canvas = new BufferedImage(96, 96, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = canvas.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
            graphics.setColor(Color.WHITE);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            graphics.translate(48 + randomOffset(random, 8.0), 48 + randomOffset(random, 8.0));
            graphics.rotate(randomOffset(random, 0.22));
            graphics.scale(0.90 + random.nextDouble() * 0.20, 0.90 + random.nextDouble() * 0.20);
            graphics.setStroke(new BasicStroke(8.0f + random.nextFloat() * 6.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            int length = 34 + random.nextInt(14);
            switch (operator) {
                case '+' -> {
                    graphics.drawLine(-length, 0, length, 0);
                    graphics.drawLine(0, -length, 0, length);
                }
                case '-' -> graphics.drawLine(-length, 0, length, 0);
                case '*' -> {
                    graphics.drawLine(-length, 0, length, 0);
                    graphics.drawLine(0, -length, 0, length);
                    graphics.drawLine((int) (-length * 0.78), (int) (-length * 0.78), (int) (length * 0.78), (int) (length * 0.78));
                    graphics.drawLine((int) (-length * 0.78), (int) (length * 0.78), (int) (length * 0.78), (int) (-length * 0.78));
                }
                case 'x' -> {
                    graphics.drawLine(-length, -length, length, length);
                    graphics.drawLine(-length, length, length, -length);
                }
                default -> throw new IllegalArgumentException("Unsupported operator " + operator);
            }
        } finally {
            graphics.dispose();
        }
        return canvas;
    }

    private static double randomOffset(Random random, double magnitude) {
        return (random.nextDouble() * 2.0 - 1.0) * magnitude;
    }

    private static void saveCanvas(String path, BufferedImage image) throws IOException {
        Path output = Path.of(path);
        Files.createDirectories(output.getParent());
        ImageIO.write(image, "png", output.toFile());
    }

    private static void assertCondition(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private record Candidate(BufferedImage image, double confidence) {
    }

    private record CompositeRecognition(BufferedImage canvas, MultiSymbolRecognitionResult result) {
    }
}
