package com.arya.digitrec.recognition;

import com.arya.digitrec.ml.NeuralNetwork;
import com.arya.digitrec.ml.Prediction;
import com.arya.digitrec.util.ImagePreprocessor;
import com.arya.digitrec.util.PreprocessingResult;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

public final class MultiSymbolRecognizer {

    private MultiSymbolRecognizer() {
    }

    public static SymbolSegmentationResult segment(BufferedImage canvas, SegmentationConfig config) {
        ConnectedComponentFinder.ComponentAnalysis analysis = ConnectedComponentFinder.findComponents(canvas, config);
        if (analysis.foregroundPixelCount() == 0 || analysis.components().isEmpty()) {
            throw new IllegalStateException("No symbols were detected on the canvas.");
        }

        List<SymbolSegment> segments = new ArrayList<>(analysis.components().size());
        for (int index = 0; index < analysis.components().size(); index++) {
            ConnectedComponentFinder.Component component = analysis.components().get(index);
            BoundingBox paddedBounds = component.bounds().expandByRatio(canvas.getWidth(), canvas.getHeight(), config.paddingRatio());
            BufferedImage cropped = ImagePreprocessor.cropToImage(canvas, paddedBounds);
            PreprocessingResult preprocessingResult = ImagePreprocessor.preprocess(canvas, component.bounds(), config.paddingRatio());
            segments.add(new SymbolSegment(index, paddedBounds, component.pixelCount(), cropped, preprocessingResult));
        }

        return new SymbolSegmentationResult(segments, analysis.rejectedComponents().size(), analysis.foregroundPixelCount());
    }

    public static MultiSymbolRecognitionResult recognize(
            BufferedImage canvas,
            NeuralNetwork network,
            SymbolLabelMap labelMap,
            SegmentationConfig config
    ) {
        if (network.outputSize() != labelMap.size()) {
            throw new IllegalArgumentException("Model output size does not match the loaded label map.");
        }

        SymbolSegmentationResult segmentationResult = segment(canvas, config);
        List<RecognizedSymbol> recognizedSymbols = new ArrayList<>(segmentationResult.segments().size());
        StringBuilder rawText = new StringBuilder();

        for (SymbolSegment segment : segmentationResult.segments()) {
            Prediction prediction = network.predict(segment.preprocessingResult().inputVector());
            String label = labelMap.labelForIndex(prediction.predictedIndex());
            recognizedSymbols.add(new RecognizedSymbol(segment, label, prediction));
            rawText.append(label);
        }

        ExpressionEvaluationResult interpretation = ExpressionParser.interpret(rawText.toString());
        return new MultiSymbolRecognitionResult(recognizedSymbols, rawText.toString(), interpretation, segmentationResult);
    }
}
