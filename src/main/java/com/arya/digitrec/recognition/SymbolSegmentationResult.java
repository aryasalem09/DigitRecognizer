package com.arya.digitrec.recognition;

import java.util.List;

public record SymbolSegmentationResult(
        List<SymbolSegment> segments,
        int ignoredComponentCount,
        int foregroundPixelCount
) {

    public SymbolSegmentationResult {
        if (segments == null) {
            throw new IllegalArgumentException("Segments must not be null.");
        }
        if (ignoredComponentCount < 0) {
            throw new IllegalArgumentException("Ignored component count must not be negative.");
        }
        if (foregroundPixelCount < 0) {
            throw new IllegalArgumentException("Foreground pixel count must not be negative.");
        }
        segments = List.copyOf(segments);
    }
}
