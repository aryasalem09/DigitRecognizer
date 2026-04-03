package com.arya.digitrec.ml;

public record Prediction(int predictedIndex, double confidence, double[] probabilities) {
}
