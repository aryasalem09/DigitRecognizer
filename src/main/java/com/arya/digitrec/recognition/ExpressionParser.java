package com.arya.digitrec.recognition;

import java.math.BigInteger;

public final class ExpressionParser {

    private ExpressionParser() {
    }

    public static ExpressionEvaluationResult interpret(String rawText) {
        String compact = rawText == null ? "" : rawText.replaceAll("\\s+", "");
        if (compact.isEmpty()) {
            return new ExpressionEvaluationResult("", "", null, null, null, "No symbols recognized.");
        }

        String normalized = compact.replace('x', '*').replace('X', '*');
        if (normalized.chars().allMatch(Character::isDigit)) {
            return new ExpressionEvaluationResult(
                    compact,
                    normalized,
                    null,
                    new BigInteger(normalized),
                    null,
                    "Recognized a digit sequence."
            );
        }

        int operatorIndex = -1;
        char operator = 0;
        int operatorCount = 0;
        for (int index = 0; index < normalized.length(); index++) {
            char current = normalized.charAt(index);
            if (current == '+' || current == '-' || current == '*') {
                operator = current;
                operatorIndex = index;
                operatorCount++;
            }
        }

        if (operatorCount == 0) {
            return new ExpressionEvaluationResult(
                    compact,
                    normalized,
                    null,
                    null,
                    null,
                    "Recognized symbols did not form a supported integer or arithmetic expression."
            );
        }

        if (operatorCount > 1) {
            return new ExpressionEvaluationResult(
                    compact,
                    normalized,
                    Character.toString(operator),
                    null,
                    null,
                    "Could not evaluate expression: only one operator between two nonnegative integers is supported."
            );
        }

        if (operatorIndex <= 0 || operatorIndex >= normalized.length() - 1) {
            return new ExpressionEvaluationResult(
                    compact,
                    normalized,
                    Character.toString(operator),
                    null,
                    null,
                    "Could not evaluate expression: digits are required on both sides of the operator."
            );
        }

        String leftText = normalized.substring(0, operatorIndex);
        String rightText = normalized.substring(operatorIndex + 1);
        if (!leftText.chars().allMatch(Character::isDigit) || !rightText.chars().allMatch(Character::isDigit)) {
            return new ExpressionEvaluationResult(
                    compact,
                    normalized,
                    Character.toString(operator),
                    null,
                    null,
                    "Could not evaluate expression: operands must contain digits only."
            );
        }

        BigInteger leftValue = new BigInteger(leftText);
        BigInteger rightValue = new BigInteger(rightText);
        BigInteger result = switch (operator) {
            case '+' -> leftValue.add(rightValue);
            case '-' -> leftValue.subtract(rightValue);
            case '*' -> leftValue.multiply(rightValue);
            default -> throw new IllegalStateException("Unexpected operator: " + operator);
        };

        return new ExpressionEvaluationResult(
                compact,
                normalized,
                Character.toString(operator),
                null,
                result,
                "Expression evaluated successfully."
        );
    }
}
