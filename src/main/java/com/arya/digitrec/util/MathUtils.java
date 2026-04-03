package com.arya.digitrec.util;

public final class MathUtils {

    private MathUtils() {
    }

    public static double relu(double value) {
        return Math.max(0.0, value);
    }

    public static double reluDerivative(double preActivation) {
        return preActivation > 0.0 ? 1.0 : 0.0;
    }

    public static double[] softmax(double[] logits) {
        double max = Double.NEGATIVE_INFINITY;
        for (double value : logits) {
            if (value > max) {
                max = value;
            }
        }

        double sum = 0.0;
        double[] exps = new double[logits.length];
        for (int i = 0; i < logits.length; i++) {
            exps[i] = Math.exp(logits[i] - max);
            sum += exps[i];
        }

        for (int i = 0; i < exps.length; i++) {
            exps[i] /= sum;
        }
        return exps;
    }

    public static int argMax(double[] values) {
        int bestIndex = 0;
        double bestValue = values[0];
        for (int i = 1; i < values.length; i++) {
            if (values[i] > bestValue) {
                bestValue = values[i];
                bestIndex = i;
            }
        }
        return bestIndex;
    }

    public static double clipProbability(double probability) {
        return Math.max(1e-12, Math.min(1.0 - 1e-12, probability));
    }

    public static double[][][] deepCopy3D(double[][][] source) {
        double[][][] copy = new double[source.length][][];
        for (int i = 0; i < source.length; i++) {
            copy[i] = deepCopy2D(source[i]);
        }
        return copy;
    }

    public static double[][] deepCopy2D(double[][] source) {
        double[][] copy = new double[source.length][];
        for (int i = 0; i < source.length; i++) {
            copy[i] = source[i].clone();
        }
        return copy;
    }

    public static String formatPercent(double value) {
        return String.format("%.2f%%", value * 100.0);
    }
}
