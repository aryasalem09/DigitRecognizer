package com.arya.digitrec.recognition;

import com.arya.digitrec.util.PreprocessingResult;

import java.awt.image.BufferedImage;

public record SymbolSegment(
        int index,
        BoundingBox bounds,
        int pixelCount,
        BufferedImage croppedImage,
        PreprocessingResult preprocessingResult
) {

    public SymbolSegment {
        if (index < 0) {
            throw new IllegalArgumentException("Index must be non-negative.");
        }
        if (bounds == null) {
            throw new IllegalArgumentException("Bounds must not be null.");
        }
        if (pixelCount <= 0) {
            throw new IllegalArgumentException("Pixel count must be positive.");
        }
        if (croppedImage == null) {
            throw new IllegalArgumentException("Cropped image must not be null.");
        }
        if (preprocessingResult == null) {
            throw new IllegalArgumentException("Preprocessing result must not be null.");
        }
    }
}
