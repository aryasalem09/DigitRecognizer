package com.arya.digitrec.recognition;

import java.math.BigInteger;

public record ExpressionEvaluationResult(
        String rawText,
        String normalizedText,
        String operator,
        BigInteger integerValue,
        BigInteger evaluatedResult,
        String message
) {

    public ExpressionEvaluationResult {
        if (rawText == null) {
            rawText = "";
        }
        if (normalizedText == null) {
            normalizedText = "";
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Message must not be blank.");
        }
    }

    public boolean hasIntegerValue() {
        return integerValue != null;
    }

    public boolean hasEvaluatedResult() {
        return evaluatedResult != null;
    }

    public boolean isDigitsOnly() {
        return operator == null && integerValue != null;
    }

    public boolean isValidExpression() {
        return operator != null && evaluatedResult != null;
    }
}
