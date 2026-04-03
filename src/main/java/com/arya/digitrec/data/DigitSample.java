package com.arya.digitrec.data;

public record DigitSample(float[] input, int label) {

    public DigitSample {
        if (input == null || input.length == 0) {
            throw new IllegalArgumentException("Input vector must not be null or empty.");
        }
        if (label < 0) {
            throw new IllegalArgumentException("Label must be non-negative.");
        }
    }
}
