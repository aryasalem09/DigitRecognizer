package com.arya.digitrec;

import com.arya.digitrec.data.Dataset;
import com.arya.digitrec.data.DatasetSplit;
import com.arya.digitrec.data.MnistReader;
import com.arya.digitrec.data.SyntheticSymbolDatasetBuilder;
import com.arya.digitrec.ml.NeuralNetwork;
import com.arya.digitrec.ml.Trainer;
import com.arya.digitrec.ml.TrainingConfig;
import com.arya.digitrec.recognition.SymbolLabelMap;
import com.arya.digitrec.util.AppPaths;
import com.arya.digitrec.util.TrainProgressLogger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

public final class TrainApp {

    private static final double DEFAULT_LEARNING_RATE = 0.01;
    private static final int DEFAULT_BATCH_SIZE = 64;
    private static final int DEFAULT_EPOCHS = 18;
    private static final int DEFAULT_HIDDEN_1 = 128;
    private static final boolean DEFAULT_USE_SECOND_HIDDEN_LAYER = true;
    private static final int DEFAULT_HIDDEN_2 = 64;
    private static final long DEFAULT_SEED = 42L;
    private static final double DEFAULT_VALIDATION_SPLIT = 0.10;
    private static final int DEFAULT_EARLY_STOPPING_PATIENCE = 4;
    private static final int DEFAULT_MINIMUM_EPOCHS = 6;
    private static final int DEFAULT_OPERATOR_TRAIN_PER_CLASS = 3_500;
    private static final int DEFAULT_OPERATOR_TEST_PER_CLASS = 700;

    private TrainApp() {
    }

    public static void main(String[] args) {
        try {
            TrainingOptions options = parseArguments(args);
            Files.createDirectories(AppPaths.MODELS_DIR);

            Dataset mnistTrainingSet = MnistReader.loadTrainingSet();
            Dataset mnistTestSet = MnistReader.loadTestSet();

            Dataset fullTrainingSet;
            Dataset testSet;
            SymbolLabelMap labelMap;
            String runLabel;

            if (options.mode() == TrainingMode.EXTENDED) {
                labelMap = SymbolLabelMap.extended();
                SyntheticSymbolDatasetBuilder.DatasetBundle bundle = SyntheticSymbolDatasetBuilder.buildExtendedDatasets(
                        mnistTrainingSet,
                        mnistTestSet,
                        labelMap,
                        options.operatorTrainingSamplesPerClass(),
                        options.operatorTestSamplesPerClass(),
                        options.config().seed()
                );
                fullTrainingSet = bundle.trainingSet();
                testSet = bundle.testSet();
                runLabel = "extended symbol recognizer";
            } else {
                labelMap = SymbolLabelMap.digitOnly();
                fullTrainingSet = mnistTrainingSet;
                testSet = mnistTestSet;
                runLabel = "digit-only recognizer";
            }

            DatasetSplit split = DatasetSplit.from(fullTrainingSet, options.config().validationSplit(), new Random(options.config().seed()));

            NeuralNetwork network = new NeuralNetwork(
                    split.training().inputSize(),
                    options.config().hiddenLayerSizes(),
                    labelMap.size(),
                    options.config().seed()
            );

            Trainer trainer = new Trainer(options.config(), new TrainProgressLogger());
            trainer.train(runLabel, network, split.training(), split.validation(), testSet, options.modelPath(), labelMap);

            System.out.println("Best model saved to " + options.modelPath().toAbsolutePath());
        } catch (IllegalArgumentException exception) {
            System.err.println("Invalid training argument: " + exception.getMessage());
            printUsage();
            System.exit(1);
        } catch (IOException exception) {
            System.err.println("Training failed: " + exception.getMessage());
            System.exit(1);
        } catch (Exception exception) {
            System.err.println("Unexpected training failure: " + exception.getMessage());
            exception.printStackTrace(System.err);
            System.exit(1);
        }
    }

    private static TrainingOptions parseArguments(String[] args) {
        double learningRate = DEFAULT_LEARNING_RATE;
        int batchSize = DEFAULT_BATCH_SIZE;
        int epochs = DEFAULT_EPOCHS;
        int hidden1 = DEFAULT_HIDDEN_1;
        boolean useSecondHiddenLayer = DEFAULT_USE_SECOND_HIDDEN_LAYER;
        int hidden2 = DEFAULT_HIDDEN_2;
        long seed = DEFAULT_SEED;
        double validationSplit = DEFAULT_VALIDATION_SPLIT;
        int patience = DEFAULT_EARLY_STOPPING_PATIENCE;
        int minimumEpochs = DEFAULT_MINIMUM_EPOCHS;
        TrainingMode mode = TrainingMode.DIGITS;
        int operatorTrainingSamplesPerClass = DEFAULT_OPERATOR_TRAIN_PER_CLASS;
        int operatorTestSamplesPerClass = DEFAULT_OPERATOR_TEST_PER_CLASS;
        Path modelPath = null;

        for (String argument : args) {
            if ("--help".equals(argument) || "-h".equals(argument)) {
                printUsage();
                System.exit(0);
            } else if ("--singleHidden".equals(argument)) {
                useSecondHiddenLayer = false;
            } else if (argument.startsWith("--learningRate=")) {
                learningRate = Double.parseDouble(argument.substring("--learningRate=".length()));
            } else if (argument.startsWith("--batchSize=")) {
                batchSize = Integer.parseInt(argument.substring("--batchSize=".length()));
            } else if (argument.startsWith("--epochs=")) {
                epochs = Integer.parseInt(argument.substring("--epochs=".length()));
            } else if (argument.startsWith("--hidden1=")) {
                hidden1 = Integer.parseInt(argument.substring("--hidden1=".length()));
            } else if (argument.startsWith("--hidden2=")) {
                hidden2 = Integer.parseInt(argument.substring("--hidden2=".length()));
                useSecondHiddenLayer = hidden2 > 0;
            } else if (argument.startsWith("--seed=")) {
                seed = Long.parseLong(argument.substring("--seed=".length()));
            } else if (argument.startsWith("--validationSplit=")) {
                validationSplit = Double.parseDouble(argument.substring("--validationSplit=".length()));
            } else if (argument.startsWith("--patience=")) {
                patience = Integer.parseInt(argument.substring("--patience=".length()));
            } else if (argument.startsWith("--minEpochs=")) {
                minimumEpochs = Integer.parseInt(argument.substring("--minEpochs=".length()));
            } else if (argument.startsWith("--mode=")) {
                mode = TrainingMode.parse(argument.substring("--mode=".length()));
            } else if (argument.startsWith("--operatorTrainPerClass=")) {
                operatorTrainingSamplesPerClass = Integer.parseInt(argument.substring("--operatorTrainPerClass=".length()));
            } else if (argument.startsWith("--operatorTestPerClass=")) {
                operatorTestSamplesPerClass = Integer.parseInt(argument.substring("--operatorTestPerClass=".length()));
            } else if (argument.startsWith("--model=")) {
                modelPath = Path.of(argument.substring("--model=".length()));
            } else {
                throw new IllegalArgumentException("Unknown argument: " + argument);
            }
        }

        if (modelPath == null) {
            modelPath = mode == TrainingMode.EXTENDED ? AppPaths.DEFAULT_EXTENDED_MODEL : AppPaths.DEFAULT_MODEL;
        }

        int[] hiddenSizes = useSecondHiddenLayer ? new int[]{hidden1, hidden2} : new int[]{hidden1};
        TrainingConfig config = new TrainingConfig(
                learningRate,
                batchSize,
                epochs,
                hiddenSizes,
                seed,
                validationSplit,
                patience,
                minimumEpochs
        );
        return new TrainingOptions(config, modelPath, mode, operatorTrainingSamplesPerClass, operatorTestSamplesPerClass);
    }

    private static void printUsage() {
        System.out.println("Usage: mvn exec:java -Dexec.mainClass=\"com.arya.digitrec.TrainApp\" -Dexec.args=\"[options]\"");
        System.out.println("Options:");
        System.out.println("  --mode=digits|extended");
        System.out.println("  --epochs=18");
        System.out.println("  --learningRate=0.01");
        System.out.println("  --batchSize=64");
        System.out.println("  --hidden1=128");
        System.out.println("  --hidden2=64");
        System.out.println("  --singleHidden");
        System.out.println("  --seed=42");
        System.out.println("  --validationSplit=0.10");
        System.out.println("  --patience=4");
        System.out.println("  --minEpochs=6");
        System.out.println("  --operatorTrainPerClass=3500");
        System.out.println("  --operatorTestPerClass=700");
        System.out.println("  --model=models/mnist-digit-model.drm");
        System.out.println("Defaults:");
        System.out.println("  hidden layers = " + Arrays.toString(DEFAULT_USE_SECOND_HIDDEN_LAYER
                ? new int[]{DEFAULT_HIDDEN_1, DEFAULT_HIDDEN_2}
                : new int[]{DEFAULT_HIDDEN_1}));
        System.out.println("Examples:");
        System.out.println("  Digit-only:   --mode=digits --model=models/mnist-digit-model.drm");
        System.out.println("  Extended:     --mode=extended --model=models/mnist-symbol-model.drm");
    }

    private record TrainingOptions(
            TrainingConfig config,
            Path modelPath,
            TrainingMode mode,
            int operatorTrainingSamplesPerClass,
            int operatorTestSamplesPerClass
    ) {
    }

    private enum TrainingMode {
        DIGITS,
        EXTENDED;

        static TrainingMode parse(String value) {
            return switch (value.toLowerCase()) {
                case "digits", "digit", "mnist" -> DIGITS;
                case "extended", "symbols", "arithmetic" -> EXTENDED;
                default -> throw new IllegalArgumentException("Unknown training mode: " + value);
            };
        }
    }
}
