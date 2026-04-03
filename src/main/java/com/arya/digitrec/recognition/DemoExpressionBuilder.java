package com.arya.digitrec.recognition;

import com.arya.digitrec.data.Dataset;
import com.arya.digitrec.data.DigitSample;
import com.arya.digitrec.data.MnistReader;
import com.arya.digitrec.ml.NeuralNetwork;
import com.arya.digitrec.ml.Prediction;
import com.arya.digitrec.util.ImagePreprocessor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class DemoExpressionBuilder {

    private static final int SYMBOL_DRAW_SIZE = 84;
    private static final int SYMBOL_SPACING = 24;
    private static final int CANVAS_MARGIN = 28;
    private static final int CANVAS_HEIGHT = 180;
    private static final int CANDIDATES_PER_SYMBOL = 6;

    private DemoExpressionBuilder() {
    }

    public static BufferedImage buildDemoExpression(String expression, NeuralNetwork model, SymbolLabelMap labelMap) throws IOException {
        if (expression == null || expression.isBlank()) {
            throw new IllegalArgumentException("Expression must not be blank.");
        }

        Map<Integer, List<BufferedImage>> digitSymbols = selectBestDigitSymbols(model, requiredDigits(expression));
        Map<Character, List<BufferedImage>> operatorSymbols = selectBestOperators(model, labelMap, requiredOperators(expression));

        List<List<BufferedImage>> candidatePools = new ArrayList<>();
        for (int index = 0; index < expression.length(); index++) {
            char character = expression.charAt(index);
            List<BufferedImage> pool = Character.isDigit(character)
                    ? digitSymbols.get(Character.digit(character, 10))
                    : operatorSymbols.get(character);
            if (pool == null || pool.isEmpty()) {
                throw new IllegalStateException("Missing demo candidate pool for " + character + ".");
            }
            candidatePools.add(pool);
        }

        BufferedImage[] chosen = new BufferedImage[expression.length()];
        BufferedImage composite = searchComposite(expression, model, labelMap, candidatePools, chosen, 0);
        if (composite == null) {
            throw new IllegalStateException("Could not construct a recognizable demo canvas for " + expression + ".");
        }
        return composite;
    }

    private static Set<Integer> requiredDigits(String text) {
        return text.chars()
                .filter(Character::isDigit)
                .map(character -> Character.digit(character, 10))
                .boxed()
                .collect(java.util.stream.Collectors.toSet());
    }

    private static Set<Character> requiredOperators(String text) {
        return text.chars()
                .filter(character -> !Character.isDigit(character))
                .mapToObj(character -> (char) character)
                .collect(java.util.stream.Collectors.toSet());
    }

    private static Map<Integer, List<BufferedImage>> selectBestDigitSymbols(NeuralNetwork model, Set<Integer> digitsNeeded) throws IOException {
        Dataset testSet = MnistReader.loadTestSet();
        Map<Integer, List<Candidate>> candidates = new HashMap<>();

        for (DigitSample sample : testSet.samples()) {
            if (!digitsNeeded.contains(sample.label())) {
                continue;
            }
            Prediction prediction = model.predict(sample.input());
            if (prediction.predictedIndex() == sample.label()) {
                candidates.computeIfAbsent(sample.label(), ignored -> new ArrayList<>())
                        .add(new Candidate(sampleToImage(sample), prediction.confidence()));
            }
        }

        Map<Integer, List<BufferedImage>> selected = new HashMap<>();
        for (int digit : digitsNeeded) {
            List<Candidate> digitCandidates = candidates.get(digit);
            if (digitCandidates == null || digitCandidates.isEmpty()) {
                throw new IllegalStateException("No usable MNIST demo sample found for digit " + digit + ".");
            }
            digitCandidates.sort((left, right) -> Double.compare(right.confidence(), left.confidence()));
            selected.put(digit, digitCandidates.stream()
                    .limit(CANDIDATES_PER_SYMBOL)
                    .map(Candidate::image)
                    .toList());
        }
        return selected;
    }

    private static Map<Character, List<BufferedImage>> selectBestOperators(
            NeuralNetwork model,
            SymbolLabelMap labelMap,
            Set<Character> operatorsNeeded
    ) {
        Map<Character, List<Candidate>> candidates = new HashMap<>();
        for (char operator : operatorsNeeded) {
            if (!labelMap.labels().contains(Character.toString(operator))) {
                throw new IllegalStateException("Loaded model does not support operator " + operator + ".");
            }
            for (int variant = 0; variant < 200; variant++) {
                BufferedImage image = renderOperatorTile(operator, new Random(10_000L + operator * 53L + variant));
                Prediction prediction = model.predict(ImagePreprocessor.preprocess(image).inputVector());
                if (labelMap.labelForIndex(prediction.predictedIndex()).equals(Character.toString(operator))) {
                    candidates.computeIfAbsent(operator, ignored -> new ArrayList<>())
                            .add(new Candidate(image, prediction.confidence()));
                }
            }
        }

        Map<Character, List<BufferedImage>> selected = new HashMap<>();
        for (char operator : operatorsNeeded) {
            List<Candidate> operatorCandidates = candidates.get(operator);
            if (operatorCandidates == null || operatorCandidates.isEmpty()) {
                throw new IllegalStateException("No usable demo sample found for operator " + operator + ".");
            }
            operatorCandidates.sort((left, right) -> Double.compare(right.confidence(), left.confidence()));
            selected.put(operator, operatorCandidates.stream()
                    .limit(CANDIDATES_PER_SYMBOL)
                    .map(Candidate::image)
                    .toList());
        }
        return selected;
    }

    private static BufferedImage searchComposite(
            String expectedText,
            NeuralNetwork model,
            SymbolLabelMap labelMap,
            List<List<BufferedImage>> candidatePools,
            BufferedImage[] chosen,
            int index
    ) {
        if (index == candidatePools.size()) {
            BufferedImage canvas = renderComposite(chosen);
            try {
                MultiSymbolRecognitionResult result = MultiSymbolRecognizer.recognize(canvas, model, labelMap, SegmentationConfig.DEFAULT);
                if (expectedText.equals(result.rawText())) {
                    return canvas;
                }
            } catch (Exception ignored) {
            }
            return null;
        }

        for (BufferedImage candidate : candidatePools.get(index)) {
            chosen[index] = candidate;
            BufferedImage composite = searchComposite(expectedText, model, labelMap, candidatePools, chosen, index + 1);
            if (composite != null) {
                return composite;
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
            graphics.setStroke(new BasicStroke(10.0f + random.nextFloat() * 6.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            graphics.translate(canvas.getWidth() / 2.0 + (random.nextDouble() * 10.0 - 5.0),
                    canvas.getHeight() / 2.0 + (random.nextDouble() * 10.0 - 5.0));
            graphics.rotate((random.nextDouble() * 2.0 - 1.0) * 0.18);

            int length = 30 + random.nextInt(16);
            switch (operator) {
                case '+' -> {
                    graphics.drawLine(-length, 0, length, 0);
                    graphics.drawLine(0, -length, 0, length);
                }
                case '-' -> graphics.drawLine(-length, 0, length, 0);
                case '*' -> {
                    graphics.drawLine(-length, 0, length, 0);
                    graphics.drawLine(0, -length, 0, length);
                    graphics.drawLine((int) (-length * 0.75), (int) (-length * 0.75), (int) (length * 0.75), (int) (length * 0.75));
                    graphics.drawLine((int) (-length * 0.75), (int) (length * 0.75), (int) (length * 0.75), (int) (-length * 0.75));
                }
                case 'x' -> {
                    graphics.drawLine(-length, -length, length, length);
                    graphics.drawLine(-length, length, length, -length);
                }
                default -> throw new IllegalArgumentException("Unsupported demo operator: " + operator);
            }
        } finally {
            graphics.dispose();
        }
        return canvas;
    }

    private record Candidate(BufferedImage image, double confidence) {
    }
}
