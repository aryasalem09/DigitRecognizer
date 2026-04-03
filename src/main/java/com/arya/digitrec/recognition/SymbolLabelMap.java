package com.arya.digitrec.recognition;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class SymbolLabelMap {

    private static final List<String> DIGIT_LABELS = List.of("0", "1", "2", "3", "4", "5", "6", "7", "8", "9");
    private static final List<String> EXTENDED_LABELS = List.of("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "+", "-", "*", "x");

    private final List<String> labels;

    public SymbolLabelMap(List<String> labels) {
        if (labels == null || labels.isEmpty()) {
            throw new IllegalArgumentException("Label map must contain at least one label.");
        }
        this.labels = List.copyOf(labels);
    }

    public static SymbolLabelMap digitOnly() {
        return new SymbolLabelMap(DIGIT_LABELS);
    }

    public static SymbolLabelMap extended() {
        return new SymbolLabelMap(EXTENDED_LABELS);
    }

    public static SymbolLabelMap inferFromOutputSize(int outputSize) {
        if (outputSize == DIGIT_LABELS.size()) {
            return digitOnly();
        }
        if (outputSize == EXTENDED_LABELS.size()) {
            return extended();
        }

        List<String> labels = new ArrayList<>(outputSize);
        for (int index = 0; index < outputSize; index++) {
            labels.add("class-" + index);
        }
        return new SymbolLabelMap(labels);
    }

    public static SymbolLabelMap parse(String serialized) {
        if (serialized == null || serialized.isBlank()) {
            throw new IllegalArgumentException("Serialized labels must not be blank.");
        }
        return new SymbolLabelMap(Arrays.stream(serialized.split(","))
                .map(String::trim)
                .toList());
    }

    public List<String> labels() {
        return labels;
    }

    public int size() {
        return labels.size();
    }

    public String labelForIndex(int index) {
        if (index < 0 || index >= labels.size()) {
            throw new IllegalArgumentException("Label index out of range: " + index);
        }
        return labels.get(index);
    }

    public int indexOf(String label) {
        int index = labels.indexOf(label);
        if (index < 0) {
            throw new IllegalArgumentException("Unknown label: " + label);
        }
        return index;
    }

    public boolean supportsArithmetic() {
        return labels.contains("+") && labels.contains("-") && (labels.contains("*") || labels.contains("x"));
    }

    public List<String> operatorLabels() {
        return labels.stream()
                .filter(label -> !Character.isDigit(label.charAt(0)))
                .toList();
    }

    public String serialize() {
        return String.join(",", labels);
    }

    public String summary() {
        return String.join(" ", labels);
    }
}
