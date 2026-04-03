package com.arya.digitrec.model;

import com.arya.digitrec.ml.NeuralNetwork;
import com.arya.digitrec.recognition.SymbolLabelMap;

public record LoadedModel(NeuralNetwork network, SymbolLabelMap labelMap) {

    public LoadedModel {
        if (network == null) {
            throw new IllegalArgumentException("Network must not be null.");
        }
        if (labelMap == null) {
            throw new IllegalArgumentException("Label map must not be null.");
        }
        if (network.outputSize() != labelMap.size()) {
            throw new IllegalArgumentException("Network output size does not match label map size.");
        }
    }
}
