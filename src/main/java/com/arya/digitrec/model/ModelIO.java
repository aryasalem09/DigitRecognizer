package com.arya.digitrec.model;

import com.arya.digitrec.ml.NeuralNetwork;
import com.arya.digitrec.recognition.SymbolLabelMap;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class ModelIO {

    private static final String HEADER = "DIGITREC_MODEL";
    private static final String VERSION_1 = "1";
    private static final String VERSION_2 = "2";

    private ModelIO() {
    }

    public static void save(NeuralNetwork network, Path path) throws IOException {
        save(network, SymbolLabelMap.inferFromOutputSize(network.outputSize()), path);
    }

    public static void save(NeuralNetwork network, SymbolLabelMap labelMap, Path path) throws IOException {
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            // The plain-text format is intentionally simple so a broken file can be inspected by hand.
            writer.write(HEADER);
            writer.newLine();
            writer.write("version=" + VERSION_2);
            writer.newLine();
            writer.write("inputSize=" + network.inputSize());
            writer.newLine();
            writer.write("hiddenSizes=" + joinInts(network.hiddenSizes()));
            writer.newLine();
            writer.write("outputSize=" + network.outputSize());
            writer.newLine();
            writer.write("labels=" + labelMap.serialize());
            writer.newLine();
            writer.newLine();

            double[][][] weights = network.weights();
            double[][] biases = network.biases();
            for (int layer = 0; layer < weights.length; layer++) {
                writer.write("[layer=" + layer + "]");
                writer.newLine();
                writer.write("rows=" + weights[layer].length);
                writer.newLine();
                writer.write("cols=" + weights[layer][0].length);
                writer.newLine();
                writer.write("weights");
                writer.newLine();
                for (double[] row : weights[layer]) {
                    writer.write(joinDoubles(row));
                    writer.newLine();
                }
                writer.write("biases");
                writer.newLine();
                writer.write(joinDoubles(biases[layer]));
                writer.newLine();
                writer.newLine();
            }
        }
    }

    public static NeuralNetwork load(Path path) throws IOException {
        return loadModel(path).network();
    }

    public static LoadedModel loadModel(Path path) throws IOException {
        if (!Files.exists(path)) {
            throw new IOException("Model file not found: " + path.toAbsolutePath());
        }

        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String header = reader.readLine();
            if (!HEADER.equals(header)) {
                throw new IOException("Model header mismatch in " + path + ". Expected " + HEADER + ".");
            }

            String versionLine = reader.readLine();
            if (versionLine == null || !versionLine.startsWith("version=")) {
                throw new IOException("Missing version line in " + path + ".");
            }
            String version = versionLine.substring("version=".length()).trim();
            if (!VERSION_1.equals(version) && !VERSION_2.equals(version)) {
                throw new IOException("Unsupported model version in " + path + ": " + versionLine);
            }

            int inputSize = parseIntValue(readRequiredLine(reader, "inputSize"), "inputSize");
            int[] hiddenSizes = parseIntArrayValue(readRequiredLine(reader, "hiddenSizes"), "hiddenSizes");
            int outputSize = parseIntValue(readRequiredLine(reader, "outputSize"), "outputSize");
            SymbolLabelMap labelMap = VERSION_2.equals(version)
                    ? parseLabelMap(readRequiredLine(reader, "labels"), outputSize)
                    : SymbolLabelMap.inferFromOutputSize(outputSize);

            int layerCount = hiddenSizes.length + 1;
            double[][][] weights = new double[layerCount][][];
            double[][] biases = new double[layerCount][];

            for (int layer = 0; layer < layerCount; layer++) {
                String sectionLine = nextNonBlank(reader);
                String expectedSection = "[layer=" + layer + "]";
                if (!expectedSection.equals(sectionLine)) {
                    throw new IOException("Expected " + expectedSection + " but found " + sectionLine + ".");
                }

                int rows = parseIntValue(readRequiredLine(reader, "rows"), "rows");
                int cols = parseIntValue(readRequiredLine(reader, "cols"), "cols");

                String weightsMarker = reader.readLine();
                if (!"weights".equals(weightsMarker)) {
                    throw new IOException("Expected weights marker in layer " + layer + " but found " + weightsMarker + ".");
                }

                weights[layer] = new double[rows][cols];
                for (int row = 0; row < rows; row++) {
                    weights[layer][row] = parseDoubleArray(reader.readLine(), cols, "weights row " + row + " in layer " + layer);
                }

                String biasMarker = reader.readLine();
                if (!"biases".equals(biasMarker)) {
                    throw new IOException("Expected biases marker in layer " + layer + " but found " + biasMarker + ".");
                }
                biases[layer] = parseDoubleArray(reader.readLine(), rows, "biases in layer " + layer);
            }

            validateLayerShapes(inputSize, hiddenSizes, outputSize, weights, biases);
            return new LoadedModel(new NeuralNetwork(inputSize, hiddenSizes, outputSize, weights, biases), labelMap);
        } catch (NumberFormatException exception) {
            throw new IOException("Model file contains malformed numeric data: " + exception.getMessage(), exception);
        }
    }

    private static void validateLayerShapes(int inputSize, int[] hiddenSizes, int outputSize, double[][][] weights, double[][] biases) throws IOException {
        int previousSize = inputSize;
        for (int layer = 0; layer < weights.length; layer++) {
            int expectedRows = layer == weights.length - 1 ? outputSize : hiddenSizes[layer];
            int expectedCols = previousSize;
            if (weights[layer].length != expectedRows) {
                throw new IOException("Layer " + layer + " row count mismatch. Expected " + expectedRows + " but found " + weights[layer].length + ".");
            }
            if (weights[layer][0].length != expectedCols) {
                throw new IOException("Layer " + layer + " column count mismatch. Expected " + expectedCols + " but found " + weights[layer][0].length + ".");
            }
            if (biases[layer].length != expectedRows) {
                throw new IOException("Layer " + layer + " bias count mismatch. Expected " + expectedRows + " but found " + biases[layer].length + ".");
            }
            previousSize = expectedRows;
        }
    }

    private static String readRequiredLine(BufferedReader reader, String key) throws IOException {
        String line = reader.readLine();
        if (line == null) {
            throw new IOException("Unexpected end of file while reading " + key + ".");
        }
        return line;
    }

    private static int parseIntValue(String line, String key) throws IOException {
        String[] parts = splitKeyValue(line, key);
        return Integer.parseInt(parts[1]);
    }

    private static int[] parseIntArrayValue(String line, String key) throws IOException {
        String[] parts = splitKeyValue(line, key);
        if (parts[1].isBlank()) {
            return new int[0];
        }
        return Arrays.stream(parts[1].split(","))
                .map(String::trim)
                .mapToInt(Integer::parseInt)
                .toArray();
    }

    private static SymbolLabelMap parseLabelMap(String line, int outputSize) throws IOException {
        String[] parts = splitKeyValue(line, "labels");
        SymbolLabelMap labelMap = SymbolLabelMap.parse(parts[1]);
        if (labelMap.size() != outputSize) {
            throw new IOException("Label count mismatch. Expected " + outputSize + " labels but found " + labelMap.size() + ".");
        }
        return labelMap;
    }

    private static String[] splitKeyValue(String line, String key) throws IOException {
        String prefix = key + "=";
        if (!line.startsWith(prefix)) {
            throw new IOException("Expected line starting with '" + prefix + "' but found '" + line + "'.");
        }
        return new String[]{key, line.substring(prefix.length()).trim()};
    }

    private static double[] parseDoubleArray(String line, int expectedSize, String label) throws IOException {
        if (line == null) {
            throw new IOException("Unexpected end of file while reading " + label + ".");
        }
        String[] parts = line.split(",");
        if (parts.length != expectedSize) {
            throw new IOException("Expected " + expectedSize + " values for " + label + " but found " + parts.length + ".");
        }
        double[] values = new double[expectedSize];
        for (int i = 0; i < expectedSize; i++) {
            values[i] = Double.parseDouble(parts[i].trim());
        }
        return values;
    }

    private static String nextNonBlank(BufferedReader reader) throws IOException {
        String line;
        while ((line = reader.readLine()) != null) {
            if (!line.isBlank()) {
                return line;
            }
        }
        throw new IOException("Unexpected end of model file while reading the next section.");
    }

    private static String joinInts(int[] values) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(values[i]);
        }
        return builder.toString();
    }

    private static String joinDoubles(double[] values) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(Double.toString(values[i]));
        }
        return builder.toString();
    }
}
