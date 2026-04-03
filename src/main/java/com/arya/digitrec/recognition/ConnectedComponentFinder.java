package com.arya.digitrec.recognition;

import com.arya.digitrec.util.ImagePreprocessor;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ConnectedComponentFinder {

    private static final int[] NEIGHBOR_X = {-1, 0, 1, -1, 1, -1, 0, 1};
    private static final int[] NEIGHBOR_Y = {-1, -1, -1, 0, 0, 1, 1, 1};

    private ConnectedComponentFinder() {
    }

    public static ComponentAnalysis findComponents(BufferedImage source, SegmentationConfig config) {
        boolean[][] mask = ImagePreprocessor.toBinaryMask(source, config.threshold());
        int height = mask.length;
        int width = mask[0].length;
        boolean[][] visited = new boolean[height][width];
        int[] queue = new int[width * height];

        List<Component> kept = new ArrayList<>();
        List<Component> rejected = new ArrayList<>();
        int foregroundPixelCount = 0;

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (mask[y][x]) {
                    foregroundPixelCount++;
                }

                if (!mask[y][x] || visited[y][x]) {
                    continue;
                }

                int head = 0;
                int tail = 0;
                queue[tail++] = y * width + x;
                visited[y][x] = true;

                int minX = x;
                int minY = y;
                int maxX = x;
                int maxY = y;
                int pixelCount = 0;

                while (head < tail) {
                    int point = queue[head++];
                    int currentX = point % width;
                    int currentY = point / width;
                    pixelCount++;

                    minX = Math.min(minX, currentX);
                    minY = Math.min(minY, currentY);
                    maxX = Math.max(maxX, currentX);
                    maxY = Math.max(maxY, currentY);

                    for (int direction = 0; direction < NEIGHBOR_X.length; direction++) {
                        int nextX = currentX + NEIGHBOR_X[direction];
                        int nextY = currentY + NEIGHBOR_Y[direction];
                        if (nextX < 0 || nextX >= width || nextY < 0 || nextY >= height) {
                            continue;
                        }
                        if (!mask[nextY][nextX] || visited[nextY][nextX]) {
                            continue;
                        }
                        visited[nextY][nextX] = true;
                        queue[tail++] = nextY * width + nextX;
                    }
                }

                Component component = new Component(new BoundingBox(minX, minY, maxX, maxY), pixelCount);
                if (pixelCount >= config.minPixelCount() && component.bounds().area() >= config.minBoundingBoxArea()) {
                    kept.add(component);
                } else {
                    rejected.add(component);
                }
            }
        }

        kept.sort(Comparator
                .comparingInt((Component component) -> component.bounds().minX())
                .thenComparingInt(component -> component.bounds().minY()));

        if (kept.size() > config.maxSymbols()) {
            rejected.addAll(kept.subList(config.maxSymbols(), kept.size()));
            kept = new ArrayList<>(kept.subList(0, config.maxSymbols()));
        }

        return new ComponentAnalysis(List.copyOf(kept), List.copyOf(rejected), foregroundPixelCount);
    }

    public record Component(BoundingBox bounds, int pixelCount) {
    }

    public record ComponentAnalysis(List<Component> components, List<Component> rejectedComponents, int foregroundPixelCount) {
    }
}
