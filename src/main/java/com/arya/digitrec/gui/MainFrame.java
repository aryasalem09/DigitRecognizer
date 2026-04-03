package com.arya.digitrec.gui;

import com.arya.digitrec.ml.NeuralNetwork;
import com.arya.digitrec.model.LoadedModel;
import com.arya.digitrec.model.ModelIO;
import com.arya.digitrec.recognition.DemoExpressionBuilder;
import com.arya.digitrec.recognition.MultiSymbolRecognitionResult;
import com.arya.digitrec.recognition.MultiSymbolRecognizer;
import com.arya.digitrec.recognition.RecognizedSymbol;
import com.arya.digitrec.recognition.SegmentationConfig;
import com.arya.digitrec.recognition.SymbolLabelMap;
import com.arya.digitrec.util.AppPaths;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class MainFrame extends JFrame {

    private static final SegmentationConfig SEGMENTATION_CONFIG = SegmentationConfig.DEFAULT;

    private final DrawingPanel drawingPanel;
    private final PredictionPanel predictionPanel;
    private final ProcessedImagePanel processedImagePanel;
    private final SegmentListPanel segmentListPanel;
    private final JLabel modelStatusLabel;
    private final JLabel statusLabel;
    private final JCheckBox showBoxesCheckBox;

    private NeuralNetwork model;
    private SymbolLabelMap labelMap;

    public MainFrame() {
        super("Handwritten Number & Expression Recognizer");

        drawingPanel = new DrawingPanel();
        predictionPanel = new PredictionPanel();
        processedImagePanel = new ProcessedImagePanel();
        segmentListPanel = new SegmentListPanel();
        segmentListPanel.setSelectionListener(this::updateProcessedPreview);
        modelStatusLabel = new JLabel("Loading model...");
        statusLabel = new JLabel("Draw up to 6 spaced symbols, then click Recognize.");
        showBoxesCheckBox = new JCheckBox("Show bounding boxes");

        buildUi();
        attemptAutomaticModelLoad();
    }

    public static void configureLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
    }

    private void buildUi() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1280, 760));

        JPanel content = new JPanel(new BorderLayout(16, 16));
        content.setBorder(new EmptyBorder(16, 16, 16, 16));
        content.setBackground(new Color(248, 248, 248));
        setContentPane(content);

        content.add(buildLeftPanel(), BorderLayout.CENTER);
        content.add(buildRightPanel(), BorderLayout.EAST);

        pack();
        setLocationRelativeTo(null);
    }

    private JPanel buildLeftPanel() {
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createTitledBorder("Draw a number or expression"));
        panel.add(drawingPanel, BorderLayout.CENTER);
        panel.add(buildControlsPanel(), BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildControlsPanel() {
        JPanel container = new JPanel();
        container.setOpaque(false);
        container.setLayout(new BoxLayout(container, BoxLayout.Y_AXIS));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        controls.setOpaque(false);

        JButton recognizeButton = new JButton("Recognize");
        recognizeButton.addActionListener(event -> runRecognition());

        JButton clearButton = new JButton("Clear");
        clearButton.addActionListener(event -> {
            drawingPanel.clearCanvas();
            clearOutputs();
            setStatus("Canvas cleared.");
        });

        JButton loadModelButton = new JButton("Load Model");
        loadModelButton.addActionListener(event -> chooseModelFile());

        JButton demoButton = new JButton("Load Demo Expression");
        demoButton.addActionListener(event -> loadDemoExpressionIntoCanvas());

        showBoxesCheckBox.setOpaque(false);
        showBoxesCheckBox.addActionListener(event -> drawingPanel.setShowBoundingBoxes(showBoxesCheckBox.isSelected()));

        controls.add(recognizeButton);
        controls.add(clearButton);
        controls.add(loadModelButton);
        controls.add(demoButton);
        controls.add(showBoxesCheckBox);

        statusLabel.setForeground(new Color(75, 75, 75));
        statusLabel.setBorder(new EmptyBorder(8, 2, 0, 0));

        container.add(controls);
        container.add(statusLabel);
        return container;
    }

    private JPanel buildRightPanel() {
        JPanel rightPanel = new JPanel(new BorderLayout(0, 12));
        rightPanel.setOpaque(false);
        rightPanel.setPreferredSize(new Dimension(480, 640));

        JPanel topPanel = new JPanel();
        topPanel.setOpaque(false);
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));

        JLabel titleLabel = new JLabel("Model");
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 18f));
        titleLabel.setAlignmentX(LEFT_ALIGNMENT);

        modelStatusLabel.setAlignmentX(LEFT_ALIGNMENT);
        modelStatusLabel.setForeground(new Color(80, 80, 80));

        predictionPanel.setAlignmentX(LEFT_ALIGNMENT);
        processedImagePanel.setAlignmentX(LEFT_ALIGNMENT);

        topPanel.add(titleLabel);
        topPanel.add(Box.createVerticalStrut(6));
        topPanel.add(modelStatusLabel);
        topPanel.add(Box.createVerticalStrut(12));
        topPanel.add(predictionPanel);
        topPanel.add(Box.createVerticalStrut(12));
        topPanel.add(processedImagePanel);

        JScrollPane scrollPane = new JScrollPane(segmentListPanel);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Segmented Symbols"));
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.setPreferredSize(new Dimension(460, 360));

        rightPanel.add(topPanel, BorderLayout.NORTH);
        rightPanel.add(scrollPane, BorderLayout.CENTER);
        return rightPanel;
    }

    private void attemptAutomaticModelLoad() {
        Path preferredModel = Files.exists(AppPaths.DEFAULT_EXTENDED_MODEL) ? AppPaths.DEFAULT_EXTENDED_MODEL : AppPaths.DEFAULT_MODEL;
        if (!Files.exists(preferredModel)) {
            showModelStatus("No model loaded. Train a digit model or an extended symbol model, or load a saved .drm file.");
            return;
        }

        try {
            loadModel(preferredModel);
        } catch (IOException exception) {
            showModelStatus("Could not load model: " + exception.getMessage());
        }
    }

    private void chooseModelFile() {
        JFileChooser chooser = new JFileChooser(AppPaths.MODELS_DIR.toFile());
        chooser.setDialogTitle("Select a trained model");
        chooser.setFileFilter(new FileNameExtensionFilter("Digit Recognizer Model (*.drm)", "drm"));
        int result = chooser.showOpenDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }

        Path selectedPath = chooser.getSelectedFile().toPath();
        try {
            loadModel(selectedPath);
        } catch (IOException exception) {
            showError("Failed to load model", exception.getMessage());
        }
    }

    private void loadModel(Path path) throws IOException {
        LoadedModel loadedModel = ModelIO.loadModel(path);
        model = loadedModel.network();
        labelMap = loadedModel.labelMap();

        showModelStatus("Loaded model: " + path.getFileName()
                + "<br/>Hidden layers: " + describeHiddenLayers()
                + "<br/>Classes: " + labelMap.size() + " (" + labelMap.summary() + ")"
                + "<br/>Arithmetic mode: " + (labelMap.supportsArithmetic() ? "enabled" : "digit-only"));
        setStatus("Model ready. Draw symbols and click Recognize.");
    }

    public void loadModelForTest(Path path) throws IOException {
        loadModel(path);
    }

    public void loadDemoExpressionForTest() {
        loadDemoExpressionIntoCanvas();
    }

    public void runRecognitionForTest() {
        runRecognition();
    }

    public PredictionPanel predictionPanelForTest() {
        return predictionPanel;
    }

    public String statusTextForTest() {
        return statusLabel.getText();
    }

    private void runRecognition() {
        if (model == null || labelMap == null) {
            showError("No model loaded", "Train a model first with com.arya.digitrec.TrainApp, or load a saved .drm file.");
            return;
        }

        try {
            MultiSymbolRecognitionResult result = MultiSymbolRecognizer.recognize(
                    drawingPanel.getCanvasImageCopy(),
                    model,
                    labelMap,
                    SEGMENTATION_CONFIG
            );
            predictionPanel.showRecognition(result);
            segmentListPanel.showRecognition(result, labelMap);
            updateProcessedPreview(result.symbols().get(0));
            drawingPanel.setDetectedBoxes(result.symbols().stream()
                    .map(RecognizedSymbol::segment)
                    .map(segment -> segment.bounds())
                    .toList());
            setStatus(buildRecognitionStatus(result));
        } catch (IllegalStateException exception) {
            clearOutputs();
            setStatus(exception.getMessage());
            showError("Recognition failed", exception.getMessage());
        } catch (Exception exception) {
            clearOutputs();
            showError("Recognition failed", exception.getMessage());
        }
    }

    private String buildRecognitionStatus(MultiSymbolRecognitionResult result) {
        StringBuilder status = new StringBuilder("Recognized ");
        status.append(result.symbols().size()).append(" symbol");
        if (result.symbols().size() != 1) {
            status.append('s');
        }
        status.append(": ").append(result.rawText());
        if (result.segmentationResult().ignoredComponentCount() > 0) {
            status.append(" | ignored ").append(result.segmentationResult().ignoredComponentCount()).append(" small component(s)");
        }
        return status.toString();
    }

    private void loadDemoExpressionIntoCanvas() {
        clearOutputs();
        try {
            if (model != null && labelMap != null && labelMap.supportsArithmetic()) {
                BufferedImage demo = DemoExpressionBuilder.buildDemoExpression("12+8", model, labelMap);
                drawingPanel.loadCanvasImage(demo);
                setStatus("Loaded demo expression: 12+8. Click Recognize to test segmentation and parsing.");
                return;
            }
        } catch (Exception exception) {
            setStatus("Loaded fallback demo expression after demo builder failed: " + exception.getMessage());
        }

        drawingPanel.loadDemoExpression();
        setStatus("Loaded fallback demo expression: 12+8. Click Recognize to test segmentation and parsing.");
    }

    private String describeHiddenLayers() {
        if (model == null) {
            return "-";
        }
        int[] hiddenSizes = model.hiddenSizes();
        if (hiddenSizes.length == 1) {
            return Integer.toString(hiddenSizes[0]);
        }
        return hiddenSizes[0] + " -> " + hiddenSizes[1];
    }

    private void updateProcessedPreview(RecognizedSymbol symbol) {
        processedImagePanel.setPreviewImage(
                symbol.segment().preprocessingResult().previewImage(),
                String.format(
                        "Selected 28x28: Symbol %d = %s (%s)",
                        symbol.segment().index() + 1,
                        symbol.label(),
                        String.format("%.1f%%", symbol.confidence() * 100.0)
                )
        );
    }

    private void clearOutputs() {
        predictionPanel.clearPrediction();
        processedImagePanel.clearPreview();
        segmentListPanel.clearSegments();
        drawingPanel.clearDetectedBoxes();
    }

    private void showModelStatus(String text) {
        modelStatusLabel.setText("<html><body style='width:420px'>" + text + "</body></html>");
    }

    private void setStatus(String text) {
        statusLabel.setText(text);
    }

    private void showError(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }
}
