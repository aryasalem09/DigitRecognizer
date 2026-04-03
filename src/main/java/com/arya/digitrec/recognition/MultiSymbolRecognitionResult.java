package com.arya.digitrec.recognition;

import java.util.List;

public record MultiSymbolRecognitionResult(
        List<RecognizedSymbol> symbols,
        String rawText,
        ExpressionEvaluationResult interpretation,
        SymbolSegmentationResult segmentationResult
) {

    public MultiSymbolRecognitionResult {
        if (symbols == null) {
            throw new IllegalArgumentException("Symbols must not be null.");
        }
        if (rawText == null) {
            rawText = "";
        }
        if (interpretation == null) {
            throw new IllegalArgumentException("Interpretation must not be null.");
        }
        if (segmentationResult == null) {
            throw new IllegalArgumentException("Segmentation result must not be null.");
        }
        symbols = List.copyOf(symbols);
    }
}
