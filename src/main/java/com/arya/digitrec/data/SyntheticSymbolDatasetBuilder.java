package com.arya.digitrec.data;

import com.arya.digitrec.recognition.SymbolLabelMap;
import com.arya.digitrec.util.ImagePreprocessor;
import com.arya.digitrec.util.PreprocessingResult;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class SyntheticSymbolDatasetBuilder {

    private static final int CANVAS_SIZE = 96;
    private static final String[] FONT_FAMILIES = {"SansSerif", "Serif", "Monospaced", "Dialog", "DialogInput"};

    private SyntheticSymbolDatasetBuilder() {
    }

    public static DatasetBundle buildExtendedDatasets(
            Dataset digitTrainingSet,
            Dataset digitTestSet,
            SymbolLabelMap labelMap,
            int operatorTrainingSamplesPerClass,
            int operatorTestSamplesPerClass,
            long seed
    ) {
        Dataset operatorTrainingSet = buildOperatorDataset(labelMap, operatorTrainingSamplesPerClass, seed + 17);
        Dataset operatorTestSet = buildOperatorDataset(labelMap, operatorTestSamplesPerClass, seed + 43);
        return new DatasetBundle(
                merge(digitTrainingSet, operatorTrainingSet),
                merge(digitTestSet, operatorTestSet),
                operatorTrainingSet,
                operatorTestSet
        );
    }

    public static Dataset buildOperatorDataset(SymbolLabelMap labelMap, int samplesPerClass, long seed) {
        if (samplesPerClass <= 0) {
            throw new IllegalArgumentException("Samples per class must be positive.");
        }

        List<DigitSample> samples = new ArrayList<>();
        Random random = new Random(seed);
        for (String symbol : labelMap.operatorLabels()) {
            int labelIndex = labelMap.indexOf(symbol);
            for (int sampleIndex = 0; sampleIndex < samplesPerClass; sampleIndex++) {
                BufferedImage rendered = renderOperatorSample(symbol, random);
                PreprocessingResult processed = ImagePreprocessor.preprocess(rendered);
                samples.add(new DigitSample(processed.inputVector(), labelIndex));
            }
        }

        return new Dataset(samples, ImagePreprocessor.TARGET_SIZE, ImagePreprocessor.TARGET_SIZE);
    }

    private static Dataset merge(Dataset left, Dataset right) {
        List<DigitSample> samples = new ArrayList<>(left.size() + right.size());
        samples.addAll(left.samples());
        samples.addAll(right.samples());
        return new Dataset(samples, left.rows(), left.columns());
    }

    private static BufferedImage renderOperatorSample(String symbol, Random random) {
        BufferedImage canvas = new BufferedImage(CANVAS_SIZE, CANVAS_SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = canvas.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, CANVAS_SIZE, CANVAS_SIZE);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            graphics.setColor(Color.WHITE);

            if (random.nextDouble() < 0.60) {
                drawGeometricOperator(graphics, symbol, random);
            } else {
                drawFontOperator(graphics, symbol, random);
            }
        } finally {
            graphics.dispose();
        }
        return canvas;
    }

    private static void drawGeometricOperator(Graphics2D graphics, String symbol, Random random) {
        AffineTransform originalTransform = graphics.getTransform();
        try {
            graphics.translate(
                    CANVAS_SIZE / 2.0 + randomOffset(random, 10.0),
                    CANVAS_SIZE / 2.0 + randomOffset(random, 10.0)
            );
            graphics.rotate(randomOffset(random, 0.30));
            graphics.scale(0.85 + random.nextDouble() * 0.35, 0.85 + random.nextDouble() * 0.35);
            graphics.setStroke(new BasicStroke(
                    7.0f + random.nextFloat() * 8.0f,
                    BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND
            ));

            int length = 34 + random.nextInt(20);
            switch (symbol) {
                case "+" -> {
                    graphics.drawLine(-length, 0, length, 0);
                    graphics.drawLine(0, -length, 0, length);
                }
                case "-" -> graphics.drawLine(-length, 0, length, 0);
                case "x" -> {
                    graphics.drawLine(-length, -length, length, length);
                    graphics.drawLine(-length, length, length, -length);
                }
                case "*" -> {
                    graphics.drawLine(-length, 0, length, 0);
                    graphics.drawLine(0, -length, 0, length);
                    graphics.drawLine((int) (-length * 0.78), (int) (-length * 0.78), (int) (length * 0.78), (int) (length * 0.78));
                    graphics.drawLine((int) (-length * 0.78), (int) (length * 0.78), (int) (length * 0.78), (int) (-length * 0.78));
                }
                default -> throw new IllegalArgumentException("Unsupported operator for synthetic rendering: " + symbol);
            }
        } finally {
            graphics.setTransform(originalTransform);
        }
    }

    private static void drawFontOperator(Graphics2D graphics, String symbol, Random random) {
        String glyph = "x".equals(symbol) && random.nextBoolean() ? "X" : symbol;
        int style = random.nextBoolean() ? Font.BOLD : Font.PLAIN;
        Font font = new Font(FONT_FAMILIES[random.nextInt(FONT_FAMILIES.length)], style, 48 + random.nextInt(24));

        AffineTransform originalTransform = graphics.getTransform();
        Font originalFont = graphics.getFont();
        try {
            graphics.translate(
                    CANVAS_SIZE / 2.0 + randomOffset(random, 10.0),
                    CANVAS_SIZE / 2.0 + randomOffset(random, 10.0)
            );
            graphics.rotate(randomOffset(random, 0.25));
            graphics.scale(0.90 + random.nextDouble() * 0.30, 0.90 + random.nextDouble() * 0.30);
            graphics.shear(randomOffset(random, 0.08), randomOffset(random, 0.04));
            graphics.setFont(font);

            FontMetrics metrics = graphics.getFontMetrics(font);
            int drawX = -metrics.stringWidth(glyph) / 2;
            int drawY = (metrics.getAscent() - metrics.getDescent()) / 2;
            graphics.drawString(glyph, drawX, drawY);
        } finally {
            graphics.setTransform(originalTransform);
            graphics.setFont(originalFont);
        }
    }

    private static double randomOffset(Random random, double magnitude) {
        return (random.nextDouble() * 2.0 - 1.0) * magnitude;
    }

    public record DatasetBundle(
            Dataset trainingSet,
            Dataset testSet,
            Dataset operatorTrainingSet,
            Dataset operatorTestSet
    ) {
    }
}
