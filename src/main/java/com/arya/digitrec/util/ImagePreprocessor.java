package com.arya.digitrec.util;

import com.arya.digitrec.recognition.BoundingBox;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

public final class ImagePreprocessor {

    public static final int TARGET_SIZE = 28;
    public static final int INNER_BOX = 20;
    public static final double DEFAULT_THRESHOLD = 0.08;
    public static final double DEFAULT_PADDING_RATIO = 0.12;

    private ImagePreprocessor() {
    }

    public static PreprocessingResult preprocess(BufferedImage source) {
        double[][] grayscale = toGrayscale(source);
        BoundingBox bounds = findBoundingBox(grayscale, DEFAULT_THRESHOLD);
        if (bounds == null) {
            throw new IllegalStateException("The canvas is blank. Draw a symbol before predicting.");
        }
        return preprocess(grayscale, bounds.expandByRatio(source.getWidth(), source.getHeight(), DEFAULT_PADDING_RATIO));
    }

    public static PreprocessingResult preprocess(BufferedImage source, BoundingBox bounds, double paddingRatio) {
        double[][] grayscale = toGrayscale(source);
        return preprocess(grayscale, bounds.expandByRatio(source.getWidth(), source.getHeight(), paddingRatio));
    }

    public static double[][] toGrayscale(BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        double[][] values = new double[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int rgb = source.getRGB(x, y);
                int red = (rgb >> 16) & 0xFF;
                int green = (rgb >> 8) & 0xFF;
                int blue = rgb & 0xFF;
                values[y][x] = (red + green + blue) / (255.0 * 3.0);
            }
        }
        return values;
    }

    public static boolean[][] toBinaryMask(BufferedImage source, double threshold) {
        return toBinaryMask(toGrayscale(source), threshold);
    }

    public static boolean[][] toBinaryMask(double[][] grayscale, double threshold) {
        boolean[][] mask = new boolean[grayscale.length][grayscale[0].length];
        for (int y = 0; y < grayscale.length; y++) {
            for (int x = 0; x < grayscale[y].length; x++) {
                mask[y][x] = grayscale[y][x] > threshold;
            }
        }
        return mask;
    }

    public static BoundingBox findBoundingBox(double[][] grayscale, double threshold) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;

        for (int y = 0; y < grayscale.length; y++) {
            for (int x = 0; x < grayscale[y].length; x++) {
                if (grayscale[y][x] > threshold) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }

        if (minX == Integer.MAX_VALUE) {
            return null;
        }
        return new BoundingBox(minX, minY, maxX, maxY);
    }

    public static BufferedImage cropToImage(BufferedImage source, BoundingBox bounds) {
        return cropToImage(toGrayscale(source), bounds);
    }

    public static BufferedImage cropToImage(double[][] grayscale, BoundingBox bounds) {
        int width = bounds.width();
        int height = bounds.height();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int gray = (int) Math.round(grayscale[bounds.minY() + y][bounds.minX() + x] * 255.0);
                int rgb = new Color(gray, gray, gray).getRGB();
                image.setRGB(x, y, rgb);
            }
        }
        return image;
    }

    private static PreprocessingResult preprocess(double[][] grayscale, BoundingBox bounds) {
        BufferedImage cropped = cropToImage(grayscale, bounds);
        double scale = Math.min((double) INNER_BOX / cropped.getWidth(), (double) INNER_BOX / cropped.getHeight());
        int scaledWidth = Math.max(1, (int) Math.round(cropped.getWidth() * scale));
        int scaledHeight = Math.max(1, (int) Math.round(cropped.getHeight() * scale));

        BufferedImage scaled = resize(cropped, scaledWidth, scaledHeight);
        BufferedImage placed = new BufferedImage(TARGET_SIZE, TARGET_SIZE, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D graphics = placed.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, TARGET_SIZE, TARGET_SIZE);
            graphics.drawImage(scaled, (TARGET_SIZE - scaledWidth) / 2, (TARGET_SIZE - scaledHeight) / 2, null);
        } finally {
            graphics.dispose();
        }

        BufferedImage centered = centerByMass(placed);
        float[] vector = flatten(centered);
        return new PreprocessingResult(vector, centered);
    }

    private static BufferedImage resize(BufferedImage source, int width, int height) {
        BufferedImage resized = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D graphics = resized.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return resized;
    }

    private static BufferedImage centerByMass(BufferedImage image) {
        double mass = 0.0;
        double weightedX = 0.0;
        double weightedY = 0.0;

        for (int y = 0; y < TARGET_SIZE; y++) {
            for (int x = 0; x < TARGET_SIZE; x++) {
                double value = grayAt(image, x, y);
                mass += value;
                weightedX += value * x;
                weightedY += value * y;
            }
        }

        if (mass <= 0.0) {
            return image;
        }

        double centerX = weightedX / mass;
        double centerY = weightedY / mass;
        int dx = (int) Math.round((TARGET_SIZE - 1) / 2.0 - centerX);
        int dy = (int) Math.round((TARGET_SIZE - 1) / 2.0 - centerY);

        BufferedImage shifted = new BufferedImage(TARGET_SIZE, TARGET_SIZE, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D graphics = shifted.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, TARGET_SIZE, TARGET_SIZE);
            graphics.drawImage(image, dx, dy, null);
        } finally {
            graphics.dispose();
        }
        return shifted;
    }

    private static float[] flatten(BufferedImage image) {
        float[] vector = new float[TARGET_SIZE * TARGET_SIZE];
        int index = 0;
        for (int y = 0; y < TARGET_SIZE; y++) {
            for (int x = 0; x < TARGET_SIZE; x++) {
                vector[index++] = (float) grayAt(image, x, y);
            }
        }
        return vector;
    }

    private static double grayAt(BufferedImage image, int x, int y) {
        int rgb = image.getRGB(x, y);
        int red = (rgb >> 16) & 0xFF;
        int green = (rgb >> 8) & 0xFF;
        int blue = rgb & 0xFF;
        return (red + green + blue) / (255.0 * 3.0);
    }
}
