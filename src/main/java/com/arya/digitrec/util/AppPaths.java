package com.arya.digitrec.util;

import java.nio.file.Path;
import java.nio.file.Paths;

public final class AppPaths {

    public static final Path DATA_DIR = Paths.get("data");
    public static final Path MODELS_DIR = Paths.get("models");
    public static final Path DEFAULT_MODEL = MODELS_DIR.resolve("mnist-digit-model.drm");
    public static final Path DEFAULT_EXTENDED_MODEL = MODELS_DIR.resolve("mnist-symbol-model.drm");

    public static final Path TRAIN_IMAGES = DATA_DIR.resolve("train-images-idx3-ubyte");
    public static final Path TRAIN_LABELS = DATA_DIR.resolve("train-labels-idx1-ubyte");
    public static final Path TEST_IMAGES = DATA_DIR.resolve("t10k-images-idx3-ubyte");
    public static final Path TEST_LABELS = DATA_DIR.resolve("t10k-labels-idx1-ubyte");

    private AppPaths() {
    }
}
