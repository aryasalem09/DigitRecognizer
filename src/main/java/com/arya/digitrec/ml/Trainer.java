package com.arya.digitrec.ml;

import com.arya.digitrec.data.Dataset;
import com.arya.digitrec.data.DigitSample;
import com.arya.digitrec.model.ModelIO;
import com.arya.digitrec.recognition.SymbolLabelMap;
import com.arya.digitrec.util.TrainProgressLogger;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class Trainer {

    private static final double IMPROVEMENT_EPSILON = 1e-6;

    private final TrainingConfig config;
    private final TrainProgressLogger logger;

    public Trainer(TrainingConfig config, TrainProgressLogger logger) {
        this.config = config;
        this.logger = logger;
    }

    public NeuralNetwork train(
            String runLabel,
            NeuralNetwork network,
            Dataset trainingSet,
            Dataset validationSet,
            Dataset testSet,
            Path outputModelPath,
            SymbolLabelMap labelMap
    ) throws IOException {
        Random shuffleRandom = new Random(config.seed());
        List<DigitSample> shuffled = new ArrayList<>(trainingSet.samples());

        logger.logConfiguration(runLabel, config, trainingSet, validationSet, testSet, outputModelPath, labelMap);

        NeuralNetwork bestNetwork = network.copy();
        double bestValidationAccuracy = Double.NEGATIVE_INFINITY;
        int bestEpoch = 0;
        int staleEpochs = 0;

        for (int epoch = 1; epoch <= config.epochs(); epoch++) {
            logger.startEpoch(epoch, config.epochs());
            Collections.shuffle(shuffled, shuffleRandom);

            double trainLossSum = 0.0;
            int trainCorrect = 0;

            for (int start = 0; start < shuffled.size(); start += config.batchSize()) {
                int end = Math.min(shuffled.size(), start + config.batchSize());
                BatchTrainingResult batchResult = network.trainBatch(shuffled, start, end, config.learningRate());
                trainLossSum += batchResult.totalLoss();
                trainCorrect += batchResult.correctCount();
            }

            double trainLoss = trainLossSum / trainingSet.size();
            double trainAccuracy = (double) trainCorrect / trainingSet.size();
            EvaluationResult validationResult = network.evaluate(validationSet);

            boolean improved = validationResult.accuracy() > bestValidationAccuracy + IMPROVEMENT_EPSILON;
            if (improved) {
                bestValidationAccuracy = validationResult.accuracy();
                bestEpoch = epoch;
                staleEpochs = 0;
                bestNetwork = network.copy();
                ModelIO.save(bestNetwork, labelMap, outputModelPath);
            } else {
                staleEpochs++;
            }

            logger.logEpochMetrics(trainLoss, trainAccuracy, validationResult, improved, staleEpochs);

            if (epoch >= config.minimumEpochsBeforeStopping() && staleEpochs >= config.earlyStoppingPatience()) {
                logger.logEarlyStopping(epoch, bestEpoch, bestValidationAccuracy);
                break;
            }
        }

        EvaluationResult testResult = bestNetwork.evaluate(testSet);
        logger.logFinalTestResults(testResult, labelMap);
        return bestNetwork;
    }
}
