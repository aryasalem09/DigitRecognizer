package com.arya.digitrec.recognition;

public record SegmentationConfig(
        double threshold,
        int minPixelCount,
        int minBoundingBoxArea,
        int maxSymbols,
        double paddingRatio
) {

    public static final SegmentationConfig DEFAULT = new SegmentationConfig(0.08, 28, 72, 6, 0.12);

    public SegmentationConfig {
        if (threshold <= 0.0 || threshold >= 1.0) {
            throw new IllegalArgumentException("Segmentation threshold must be between 0 and 1.");
        }
        if (minPixelCount <= 0) {
            throw new IllegalArgumentException("Minimum pixel count must be positive.");
        }
        if (minBoundingBoxArea <= 0) {
            throw new IllegalArgumentException("Minimum bounding box area must be positive.");
        }
        if (maxSymbols <= 0) {
            throw new IllegalArgumentException("Maximum symbol count must be positive.");
        }
        if (paddingRatio < 0.0) {
            throw new IllegalArgumentException("Padding ratio must not be negative.");
        }
    }
}
