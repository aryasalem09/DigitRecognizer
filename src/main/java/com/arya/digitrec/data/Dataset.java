package com.arya.digitrec.data;

import java.util.List;

public class Dataset {

    private final List<DigitSample> samples;
    private final int rows;
    private final int columns;

    public Dataset(List<DigitSample> samples, int rows, int columns) {
        if (samples == null || samples.isEmpty()) {
            throw new IllegalArgumentException("Dataset must contain at least one sample.");
        }
        this.samples = List.copyOf(samples);
        this.rows = rows;
        this.columns = columns;
    }

    public List<DigitSample> samples() {
        return samples;
    }

    public int size() {
        return samples.size();
    }

    public int rows() {
        return rows;
    }

    public int columns() {
        return columns;
    }

    public int inputSize() {
        return rows * columns;
    }
}
