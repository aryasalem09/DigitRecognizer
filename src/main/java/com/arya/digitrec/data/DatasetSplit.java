package com.arya.digitrec.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public record DatasetSplit(Dataset training, Dataset validation) {

    public static DatasetSplit from(Dataset dataset, double validationFraction, Random random) {
        if (validationFraction <= 0.0 || validationFraction >= 1.0) {
            throw new IllegalArgumentException("Validation fraction must be between 0 and 1.");
        }

        List<DigitSample> shuffled = new ArrayList<>(dataset.samples());
        Collections.shuffle(shuffled, random);

        int validationSize = Math.max(1, (int) Math.round(dataset.size() * validationFraction));
        if (validationSize >= shuffled.size()) {
            throw new IllegalArgumentException("Validation split leaves no training data.");
        }

        List<DigitSample> validationSamples = new ArrayList<>(shuffled.subList(0, validationSize));
        List<DigitSample> trainingSamples = new ArrayList<>(shuffled.subList(validationSize, shuffled.size()));

        return new DatasetSplit(
                new Dataset(trainingSamples, dataset.rows(), dataset.columns()),
                new Dataset(validationSamples, dataset.rows(), dataset.columns())
        );
    }
}
