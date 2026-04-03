package com.arya.digitrec.ml;

public record TrainingConfig(
        double learningRate,
        int batchSize,
        int epochs,
        int[] hiddenLayerSizes,
        long seed,
        double validationSplit,
        int earlyStoppingPatience,
        int minimumEpochsBeforeStopping
) {

    public TrainingConfig {
        if (learningRate <= 0.0) {
            throw new IllegalArgumentException("Learning rate must be positive.");
        }
        if (batchSize <= 0) {
            throw new IllegalArgumentException("Batch size must be positive.");
        }
        if (epochs <= 0) {
            throw new IllegalArgumentException("Epoch count must be positive.");
        }
        if (hiddenLayerSizes == null || hiddenLayerSizes.length == 0 || hiddenLayerSizes.length > 2) {
            throw new IllegalArgumentException("Provide one or two hidden layer sizes.");
        }
        for (int size : hiddenLayerSizes) {
            if (size <= 0) {
                throw new IllegalArgumentException("Hidden layer sizes must be positive.");
            }
        }
        if (validationSplit <= 0.0 || validationSplit >= 1.0) {
            throw new IllegalArgumentException("Validation split must be between 0 and 1.");
        }
        if (earlyStoppingPatience <= 0) {
            throw new IllegalArgumentException("Early stopping patience must be positive.");
        }
        if (minimumEpochsBeforeStopping <= 0) {
            throw new IllegalArgumentException("Minimum epoch count must be positive.");
        }
    }

    public String hiddenLayerSummary() {
        if (hiddenLayerSizes.length == 1) {
            return Integer.toString(hiddenLayerSizes[0]);
        }
        return hiddenLayerSizes[0] + " -> " + hiddenLayerSizes[1];
    }
}
