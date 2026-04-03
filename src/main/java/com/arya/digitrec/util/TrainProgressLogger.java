package com.arya.digitrec.util;

import com.arya.digitrec.data.Dataset;
import com.arya.digitrec.ml.EvaluationResult;
import com.arya.digitrec.ml.TrainingConfig;
import com.arya.digitrec.recognition.SymbolLabelMap;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;

public class TrainProgressLogger {

    private Instant epochStart;

    public void logConfiguration(
            String runLabel,
            TrainingConfig config,
            Dataset trainingSet,
            Dataset validationSet,
            Dataset testSet,
            Path modelPath,
            SymbolLabelMap labelMap
    ) {
        System.out.println("Training " + runLabel);
        System.out.println("  train samples: " + trainingSet.size());
        System.out.println("  validation samples: " + validationSet.size());
        System.out.println("  test samples: " + testSet.size());
        System.out.println("  hidden layers: " + Arrays.toString(config.hiddenLayerSizes()));
        System.out.println("  learning rate: " + config.learningRate());
        System.out.println("  batch size: " + config.batchSize());
        System.out.println("  epochs: " + config.epochs());
        System.out.println("  early stopping patience: " + config.earlyStoppingPatience());
        System.out.println("  seed: " + config.seed());
        System.out.println("  output model: " + modelPath.toAbsolutePath());
        System.out.println("  labels: " + labelMap.summary());
        System.out.println("  train class counts: " + formatClassCounts(trainingSet, labelMap));
        System.out.println("  validation class counts: " + formatClassCounts(validationSet, labelMap));
        System.out.println("  test class counts: " + formatClassCounts(testSet, labelMap));
        System.out.println();
    }

    public void startEpoch(int epoch, int totalEpochs) {
        epochStart = Instant.now();
        System.out.printf("Epoch %d/%d%n", epoch, totalEpochs);
    }

    public void logEpochMetrics(double trainLoss, double trainAccuracy, EvaluationResult validationResult, boolean improved, int staleEpochs) {
        Duration duration = Duration.between(epochStart, Instant.now());
        System.out.printf("  train loss: %.5f | train acc: %s%n", trainLoss, MathUtils.formatPercent(trainAccuracy));
        System.out.printf("  val loss:   %.5f | val acc:   %s%n", validationResult.averageLoss(), MathUtils.formatPercent(validationResult.accuracy()));
        System.out.printf("  best model: %s | stale epochs: %d | epoch time: %.1fs%n",
                improved ? "updated" : "unchanged",
                staleEpochs,
                duration.toMillis() / 1_000.0);
        System.out.println();
    }

    public void logEarlyStopping(int epoch, int bestEpoch, double bestValidationAccuracy) {
        System.out.printf("Early stopping triggered at epoch %d. Best validation accuracy was %s at epoch %d.%n%n",
                epoch,
                MathUtils.formatPercent(bestValidationAccuracy),
                bestEpoch);
    }

    public void logFinalTestResults(EvaluationResult result, SymbolLabelMap labelMap) {
        System.out.println("Final test evaluation");
        System.out.printf("  samples: %d%n", result.sampleCount());
        System.out.printf("  loss: %.5f%n", result.averageLoss());
        System.out.printf("  accuracy: %s%n", MathUtils.formatPercent(result.accuracy()));
        System.out.println();
        System.out.println("Confusion matrix (rows = actual, cols = predicted)");
        printConfusionMatrix(result.confusionMatrix(), labelMap);
        System.out.println();
        System.out.println("Per-class accuracy");
        double[] perClassAccuracy = result.perClassAccuracy();
        for (int classIndex = 0; classIndex < perClassAccuracy.length; classIndex++) {
            System.out.printf("  %s -> %s%n", labelMap.labelForIndex(classIndex), MathUtils.formatPercent(perClassAccuracy[classIndex]));
        }
        System.out.println();
    }

    private String formatClassCounts(Dataset dataset, SymbolLabelMap labelMap) {
        int[] counts = new int[labelMap.size()];
        dataset.samples().forEach(sample -> counts[sample.label()]++);
        StringBuilder builder = new StringBuilder();
        for (int index = 0; index < counts.length; index++) {
            if (index > 0) {
                builder.append(" | ");
            }
            builder.append(labelMap.labelForIndex(index)).append('=').append(counts[index]);
        }
        return builder.toString();
    }

    private void printConfusionMatrix(int[][] confusionMatrix, SymbolLabelMap labelMap) {
        System.out.print("        ");
        for (int predicted = 0; predicted < confusionMatrix.length; predicted++) {
            System.out.printf("%7s", labelMap.labelForIndex(predicted));
        }
        System.out.println();

        for (int actual = 0; actual < confusionMatrix.length; actual++) {
            System.out.printf("%6s |", labelMap.labelForIndex(actual));
            for (int predicted = 0; predicted < confusionMatrix[actual].length; predicted++) {
                System.out.printf("%7d", confusionMatrix[actual][predicted]);
            }
            System.out.println();
        }
    }
}
