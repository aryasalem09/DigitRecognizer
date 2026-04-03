package com.arya.digitrec.gui;

import com.arya.digitrec.recognition.ExpressionEvaluationResult;
import com.arya.digitrec.recognition.MultiSymbolRecognitionResult;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;

public class PredictionPanel extends JPanel {

    private final JLabel rawSymbolsLabel;
    private final JLabel interpretationLabel;
    private final JLabel normalizedLabel;
    private final JLabel resultLabel;
    private final JLabel statusLabel;

    public PredictionPanel() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createTitledBorder("Recognition Summary"));
        setOpaque(false);

        rawSymbolsLabel = createValueLabel("Raw symbols: -", 22f, true);
        interpretationLabel = createValueLabel("Interpretation: -", 14f, false);
        normalizedLabel = createValueLabel("Normalized: -", 14f, false);
        resultLabel = createValueLabel("Result: -", 14f, false);
        statusLabel = createValueLabel("Status: Awaiting recognition.", 13f, false);
        statusLabel.setForeground(new Color(90, 90, 90));

        add(rawSymbolsLabel);
        add(interpretationLabel);
        add(normalizedLabel);
        add(resultLabel);
        add(statusLabel);
    }

    public void showRecognition(MultiSymbolRecognitionResult result) {
        ExpressionEvaluationResult interpretation = result.interpretation();

        rawSymbolsLabel.setText("Raw symbols: " + blankFallback(result.rawText()));
        if (interpretation.isDigitsOnly()) {
            interpretationLabel.setText("Interpretation: Integer");
            normalizedLabel.setText("Normalized: " + blankFallback(interpretation.normalizedText()));
            resultLabel.setText("Result: " + interpretation.integerValue());
        } else if (interpretation.isValidExpression()) {
            interpretationLabel.setText("Interpretation: Arithmetic expression");
            normalizedLabel.setText("Normalized: " + blankFallback(interpretation.normalizedText()));
            resultLabel.setText("Result: " + interpretation.evaluatedResult());
        } else {
            interpretationLabel.setText("Interpretation: Raw symbols only");
            normalizedLabel.setText("Normalized: " + blankFallback(interpretation.normalizedText()));
            resultLabel.setText("Result: Could not evaluate expression");
        }

        statusLabel.setText("<html>Status: " + interpretation.message()
                + "<br/>Detected symbols: " + result.symbols().size()
                + " | Ignored small components: " + result.segmentationResult().ignoredComponentCount()
                + "</html>");
    }

    public void clearPrediction() {
        rawSymbolsLabel.setText("Raw symbols: -");
        interpretationLabel.setText("Interpretation: -");
        normalizedLabel.setText("Normalized: -");
        resultLabel.setText("Result: -");
        statusLabel.setText("Status: Awaiting recognition.");
    }

    public String rawSymbolsText() {
        return rawSymbolsLabel.getText();
    }

    public String interpretationText() {
        return interpretationLabel.getText();
    }

    public String normalizedText() {
        return normalizedLabel.getText();
    }

    public String resultText() {
        return resultLabel.getText();
    }

    public String statusText() {
        return statusLabel.getText();
    }

    private JLabel createValueLabel(String text, float size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(bold ? Font.BOLD : Font.PLAIN, size));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private String blankFallback(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
