package com.arya.digitrec.recognition;

public record BoundingBox(int minX, int minY, int maxX, int maxY) {

    public BoundingBox {
        if (minX < 0 || minY < 0) {
            throw new IllegalArgumentException("Bounding box coordinates must be non-negative.");
        }
        if (maxX < minX || maxY < minY) {
            throw new IllegalArgumentException("Bounding box max coordinates must be at least the min coordinates.");
        }
    }

    public int width() {
        return maxX - minX + 1;
    }

    public int height() {
        return maxY - minY + 1;
    }

    public int area() {
        return width() * height();
    }

    public BoundingBox expand(int limitWidth, int limitHeight, int padding) {
        int expandedMinX = Math.max(0, minX - padding);
        int expandedMinY = Math.max(0, minY - padding);
        int expandedMaxX = Math.min(limitWidth - 1, maxX + padding);
        int expandedMaxY = Math.min(limitHeight - 1, maxY + padding);
        return new BoundingBox(expandedMinX, expandedMinY, expandedMaxX, expandedMaxY);
    }

    public BoundingBox expandByRatio(int limitWidth, int limitHeight, double paddingRatio) {
        int padding = Math.max(2, (int) Math.round(Math.max(width(), height()) * paddingRatio));
        return expand(limitWidth, limitHeight, padding);
    }
}
