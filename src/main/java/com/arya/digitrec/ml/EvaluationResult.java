package com.arya.digitrec.ml;

public class EvaluationResult {

    private final double averageLoss;
    private final double accuracy;
    private final int[][] confusionMatrix;
    private final double[] perClassAccuracy;
    private final int sampleCount;

    public EvaluationResult(double averageLoss, double accuracy, int[][] confusionMatrix, double[] perClassAccuracy, int sampleCount) {
        this.averageLoss = averageLoss;
        this.accuracy = accuracy;
        this.confusionMatrix = confusionMatrix;
        this.perClassAccuracy = perClassAccuracy;
        this.sampleCount = sampleCount;
    }

    public double averageLoss() {
        return averageLoss;
    }

    public double accuracy() {
        return accuracy;
    }

    public int[][] confusionMatrix() {
        return confusionMatrix;
    }

    public double[] perClassAccuracy() {
        return perClassAccuracy;
    }

    public int sampleCount() {
        return sampleCount;
    }
}
