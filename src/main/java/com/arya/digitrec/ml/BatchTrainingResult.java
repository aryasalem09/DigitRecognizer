package com.arya.digitrec.ml;

public record BatchTrainingResult(double totalLoss, int correctCount, int sampleCount) {
}
