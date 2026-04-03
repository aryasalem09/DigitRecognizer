package com.arya.digitrec.recognition;

import com.arya.digitrec.ml.Prediction;

public record RecognizedSymbol(SymbolSegment segment, String label, Prediction prediction) {

    public RecognizedSymbol {
        if (segment == null) {
            throw new IllegalArgumentException("Segment must not be null.");
        }
        if (label == null || label.isBlank()) {
            throw new IllegalArgumentException("Label must not be blank.");
        }
        if (prediction == null) {
            throw new IllegalArgumentException("Prediction must not be null.");
        }
    }

    public double confidence() {
        return prediction.confidence();
    }
}
