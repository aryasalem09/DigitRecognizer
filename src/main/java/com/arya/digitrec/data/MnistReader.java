package com.arya.digitrec.data;

import com.arya.digitrec.util.AppPaths;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class MnistReader {

    private static final int IMAGE_MAGIC = 2_051;
    private static final int LABEL_MAGIC = 2_049;

    private MnistReader() {
    }

    public static Dataset loadTrainingSet() throws IOException {
        return load(AppPaths.TRAIN_IMAGES, AppPaths.TRAIN_LABELS);
    }

    public static Dataset loadTestSet() throws IOException {
        return load(AppPaths.TEST_IMAGES, AppPaths.TEST_LABELS);
    }

    public static Dataset load(Path imagePath, Path labelPath) throws IOException {
        ensureFileExists(imagePath);
        ensureFileExists(labelPath);

        try (DataInputStream imageStream = new DataInputStream(new BufferedInputStream(Files.newInputStream(imagePath)));
             DataInputStream labelStream = new DataInputStream(new BufferedInputStream(Files.newInputStream(labelPath)))) {

            int imageMagic = imageStream.readInt();
            int labelMagic = labelStream.readInt();
            if (imageMagic != IMAGE_MAGIC) {
                throw new IOException("Unexpected image magic number in " + imagePath + ". Expected " + IMAGE_MAGIC + " but found " + imageMagic + ".");
            }
            if (labelMagic != LABEL_MAGIC) {
                throw new IOException("Unexpected label magic number in " + labelPath + ". Expected " + LABEL_MAGIC + " but found " + labelMagic + ".");
            }

            int imageCount = imageStream.readInt();
            int labelCount = labelStream.readInt();
            if (imageCount != labelCount) {
                throw new IOException("Image/label count mismatch. Images: " + imageCount + ", labels: " + labelCount + ".");
            }

            int rows = imageStream.readInt();
            int columns = imageStream.readInt();
            int inputSize = rows * columns;

            List<DigitSample> samples = new ArrayList<>(imageCount);

            // IDX stores unsigned bytes in big-endian order. DataInputStream handles the big-endian ints,
            // while the raw pixels and labels still need unsigned conversion sample by sample.
            for (int sampleIndex = 0; sampleIndex < imageCount; sampleIndex++) {
                float[] input = new float[inputSize];
                for (int pixelIndex = 0; pixelIndex < inputSize; pixelIndex++) {
                    int unsignedPixel = imageStream.readUnsignedByte();
                    input[pixelIndex] = unsignedPixel / 255.0f;
                }

                int label = labelStream.readUnsignedByte();
                samples.add(new DigitSample(input, label));
            }

            return new Dataset(samples, rows, columns);
        } catch (IOException exception) {
            throw new IOException("Failed to read MNIST IDX files from " + imagePath + " and " + labelPath + ": " + exception.getMessage(), exception);
        }
    }

    private static void ensureFileExists(Path path) throws IOException {
        if (!Files.exists(path)) {
            throw new IOException("""
                    Missing MNIST file: %s
                    Expected files under the local data/ directory:
                      - train-images-idx3-ubyte
                      - train-labels-idx1-ubyte
                      - t10k-images-idx3-ubyte
                      - t10k-labels-idx1-ubyte
                    """.formatted(path));
        }
    }
}
