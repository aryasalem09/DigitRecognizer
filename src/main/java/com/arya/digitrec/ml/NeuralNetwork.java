package com.arya.digitrec.ml;

import com.arya.digitrec.data.Dataset;
import com.arya.digitrec.data.DigitSample;
import com.arya.digitrec.util.MathUtils;

import java.util.List;
import java.util.Random;

public class NeuralNetwork {

    private final int inputSize;
    private final int[] hiddenSizes;
    private final int outputSize;
    private final double[][][] weights;
    private final double[][] biases;

    public NeuralNetwork(int inputSize, int[] hiddenSizes, int outputSize, long seed) {
        validateArchitecture(inputSize, hiddenSizes, outputSize);
        this.inputSize = inputSize;
        this.hiddenSizes = hiddenSizes.clone();
        this.outputSize = outputSize;

        int[] layerSizes = buildLayerSizes(inputSize, hiddenSizes, outputSize);
        this.weights = new double[layerSizes.length - 1][][];
        this.biases = new double[layerSizes.length - 1][];

        Random random = new Random(seed);
        for (int layer = 0; layer < weights.length; layer++) {
            int fanIn = layerSizes[layer];
            int fanOut = layerSizes[layer + 1];
            weights[layer] = new double[fanOut][fanIn];
            biases[layer] = new double[fanOut];

            double stdDev = layer == weights.length - 1
                    ? Math.sqrt(1.0 / fanIn)
                    : Math.sqrt(2.0 / fanIn);

            for (int neuron = 0; neuron < fanOut; neuron++) {
                for (int input = 0; input < fanIn; input++) {
                    weights[layer][neuron][input] = random.nextGaussian() * stdDev;
                }
            }
        }
    }

    public NeuralNetwork(int inputSize, int[] hiddenSizes, int outputSize, double[][][] weights, double[][] biases) {
        validateArchitecture(inputSize, hiddenSizes, outputSize);
        if (weights.length != hiddenSizes.length + 1 || biases.length != hiddenSizes.length + 1) {
            throw new IllegalArgumentException("Weight and bias arrays do not match the declared network depth.");
        }
        this.inputSize = inputSize;
        this.hiddenSizes = hiddenSizes.clone();
        this.outputSize = outputSize;
        this.weights = MathUtils.deepCopy3D(weights);
        this.biases = MathUtils.deepCopy2D(biases);
    }

    public BatchTrainingResult trainBatch(List<DigitSample> samples, int startInclusive, int endExclusive, double learningRate) {
        double[][][] weightGradients = zeroLike(weights);
        double[][] biasGradients = zeroLike(biases);
        double totalLoss = 0.0;
        int correctCount = 0;
        int batchSize = endExclusive - startInclusive;

        for (int sampleIndex = startInclusive; sampleIndex < endExclusive; sampleIndex++) {
            DigitSample sample = samples.get(sampleIndex);
            ForwardPass forwardPass = forward(sample.input());
            double[] probabilities = forwardPass.outputProbabilities();
            int predicted = MathUtils.argMax(probabilities);
            if (predicted == sample.label()) {
                correctCount++;
            }

            totalLoss += -Math.log(MathUtils.clipProbability(probabilities[sample.label()]));

            double[][] deltas = new double[weights.length][];
            int outputLayerIndex = weights.length - 1;
            deltas[outputLayerIndex] = probabilities.clone();
            deltas[outputLayerIndex][sample.label()] -= 1.0;

            double[] previousActivation = activationForLayer(forwardPass, outputLayerIndex);
            accumulateGradients(weightGradients[outputLayerIndex], biasGradients[outputLayerIndex], deltas[outputLayerIndex], previousActivation);

            // The hidden layer deltas pull the downstream error back through the weight matrix
            // and then mask out any neuron that was inactive under ReLU.
            for (int layer = weights.length - 2; layer >= 0; layer--) {
                double[] nextDelta = deltas[layer + 1];
                double[] layerDelta = new double[weights[layer].length];
                for (int neuron = 0; neuron < weights[layer].length; neuron++) {
                    double downstreamSum = 0.0;
                    for (int nextNeuron = 0; nextNeuron < weights[layer + 1].length; nextNeuron++) {
                        downstreamSum += weights[layer + 1][nextNeuron][neuron] * nextDelta[nextNeuron];
                    }
                    layerDelta[neuron] = downstreamSum * MathUtils.reluDerivative(forwardPass.preActivations()[layer][neuron]);
                }
                deltas[layer] = layerDelta;

                previousActivation = activationForLayer(forwardPass, layer);
                accumulateGradients(weightGradients[layer], biasGradients[layer], layerDelta, previousActivation);
            }
        }

        double scale = learningRate / batchSize;
        applyGradients(weightGradients, biasGradients, scale);
        return new BatchTrainingResult(totalLoss, correctCount, batchSize);
    }

    public Prediction predict(float[] input) {
        double[] probabilities = predictProbabilities(input);
        int predictedIndex = MathUtils.argMax(probabilities);
        return new Prediction(predictedIndex, probabilities[predictedIndex], probabilities);
    }

    public double[] predictProbabilities(float[] input) {
        return forward(input).outputProbabilities();
    }

    public EvaluationResult evaluate(Dataset dataset) {
        double totalLoss = 0.0;
        int correct = 0;
        int[][] confusionMatrix = new int[outputSize][outputSize];

        for (DigitSample sample : dataset.samples()) {
            double[] probabilities = predictProbabilities(sample.input());
            int predicted = MathUtils.argMax(probabilities);
            totalLoss += -Math.log(MathUtils.clipProbability(probabilities[sample.label()]));
            if (predicted == sample.label()) {
                correct++;
            }
            confusionMatrix[sample.label()][predicted]++;
        }

        double[] perClassAccuracy = new double[outputSize];
        for (int actual = 0; actual < outputSize; actual++) {
            int total = 0;
            for (int predicted = 0; predicted < outputSize; predicted++) {
                total += confusionMatrix[actual][predicted];
            }
            perClassAccuracy[actual] = total == 0 ? 0.0 : (double) confusionMatrix[actual][actual] / total;
        }

        double averageLoss = totalLoss / dataset.size();
        double accuracy = (double) correct / dataset.size();
        return new EvaluationResult(averageLoss, accuracy, confusionMatrix, perClassAccuracy, dataset.size());
    }

    public NeuralNetwork copy() {
        return new NeuralNetwork(inputSize, hiddenSizes, outputSize, weights, biases);
    }

    public int inputSize() {
        return inputSize;
    }

    public int[] hiddenSizes() {
        return hiddenSizes.clone();
    }

    public int outputSize() {
        return outputSize;
    }

    public double[][][] weights() {
        return weights;
    }

    public double[][] biases() {
        return biases;
    }

    private ForwardPass forward(float[] input) {
        if (input.length != inputSize) {
            throw new IllegalArgumentException("Expected input length " + inputSize + " but got " + input.length + ".");
        }

        double[][] activations = new double[hiddenSizes.length][];
        double[][] preActivations = new double[weights.length][];

        float[] currentInput = input;
        double[] currentActivation = null;

        for (int layer = 0; layer < weights.length; layer++) {
            double[] z = new double[weights[layer].length];
            for (int neuron = 0; neuron < weights[layer].length; neuron++) {
                double sum = biases[layer][neuron];
                if (layer == 0) {
                    for (int index = 0; index < weights[layer][neuron].length; index++) {
                        sum += weights[layer][neuron][index] * currentInput[index];
                    }
                } else {
                    for (int index = 0; index < weights[layer][neuron].length; index++) {
                        sum += weights[layer][neuron][index] * currentActivation[index];
                    }
                }
                z[neuron] = sum;
            }
            preActivations[layer] = z;

            if (layer == weights.length - 1) {
                return new ForwardPass(input, activations, preActivations, MathUtils.softmax(z));
            }

            double[] hiddenActivation = new double[z.length];
            for (int neuron = 0; neuron < z.length; neuron++) {
                hiddenActivation[neuron] = MathUtils.relu(z[neuron]);
            }
            activations[layer] = hiddenActivation;
            currentActivation = hiddenActivation;
        }

        throw new IllegalStateException("Network forward pass did not reach the output layer.");
    }

    private static int[] buildLayerSizes(int inputSize, int[] hiddenSizes, int outputSize) {
        int[] layerSizes = new int[hiddenSizes.length + 2];
        layerSizes[0] = inputSize;
        System.arraycopy(hiddenSizes, 0, layerSizes, 1, hiddenSizes.length);
        layerSizes[layerSizes.length - 1] = outputSize;
        return layerSizes;
    }

    private static void validateArchitecture(int inputSize, int[] hiddenSizes, int outputSize) {
        if (inputSize <= 0) {
            throw new IllegalArgumentException("Input size must be positive.");
        }
        if (outputSize <= 0) {
            throw new IllegalArgumentException("Output size must be positive.");
        }
        if (hiddenSizes == null || hiddenSizes.length == 0 || hiddenSizes.length > 2) {
            throw new IllegalArgumentException("Provide one or two hidden layers.");
        }
        for (int hiddenSize : hiddenSizes) {
            if (hiddenSize <= 0) {
                throw new IllegalArgumentException("Hidden layer sizes must be positive.");
            }
        }
    }

    private static void accumulateGradients(double[][] weightGradient, double[] biasGradient, double[] delta, double[] previousActivation) {
        for (int neuron = 0; neuron < delta.length; neuron++) {
            biasGradient[neuron] += delta[neuron];
            for (int input = 0; input < previousActivation.length; input++) {
                weightGradient[neuron][input] += delta[neuron] * previousActivation[input];
            }
        }
    }

    private static double[] activationForLayer(ForwardPass forwardPass, int layer) {
        if (layer == 0) {
            return toDoubleArray(forwardPass.input());
        }
        return forwardPass.hiddenActivations()[layer - 1];
    }

    private static double[] toDoubleArray(float[] input) {
        double[] converted = new double[input.length];
        for (int i = 0; i < input.length; i++) {
            converted[i] = input[i];
        }
        return converted;
    }

    private void applyGradients(double[][][] weightGradients, double[][] biasGradients, double scale) {
        for (int layer = 0; layer < weights.length; layer++) {
            for (int neuron = 0; neuron < weights[layer].length; neuron++) {
                biases[layer][neuron] -= scale * biasGradients[layer][neuron];
                for (int input = 0; input < weights[layer][neuron].length; input++) {
                    weights[layer][neuron][input] -= scale * weightGradients[layer][neuron][input];
                }
            }
        }
    }

    private static double[][][] zeroLike(double[][][] source) {
        double[][][] zeros = new double[source.length][][];
        for (int i = 0; i < source.length; i++) {
            zeros[i] = new double[source[i].length][source[i][0].length];
        }
        return zeros;
    }

    private static double[][] zeroLike(double[][] source) {
        double[][] zeros = new double[source.length][];
        for (int i = 0; i < source.length; i++) {
            zeros[i] = new double[source[i].length];
        }
        return zeros;
    }

    private record ForwardPass(float[] input, double[][] hiddenActivations, double[][] preActivations, double[] outputProbabilities) {
    }
}
