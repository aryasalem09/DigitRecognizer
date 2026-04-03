package com.arya.digitrec.gui;

import com.arya.digitrec.recognition.MultiSymbolRecognitionResult;
import com.arya.digitrec.recognition.RecognizedSymbol;
import com.arya.digitrec.recognition.SymbolLabelMap;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

public class SegmentListPanel extends JPanel {

    private Consumer<RecognizedSymbol> selectionListener = ignored -> {
    };
    private int selectedIndex = -1;

    public SegmentListPanel() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);
        showPlaceholder("No segmented symbols yet.");
    }

    public void setSelectionListener(Consumer<RecognizedSymbol> selectionListener) {
        this.selectionListener = selectionListener == null ? ignored -> {
        } : selectionListener;
    }

    public void showRecognition(MultiSymbolRecognitionResult result, SymbolLabelMap labelMap) {
        removeAll();
        if (result.symbols().isEmpty()) {
            showPlaceholder("No symbols recognized.");
            return;
        }

        if (selectedIndex < 0 || selectedIndex >= result.symbols().size()) {
            selectedIndex = 0;
        }
        for (int index = 0; index < result.symbols().size(); index++) {
            final int symbolIndex = index;
            add(new SymbolCardPanel(
                    result.symbols().get(index),
                    labelMap,
                    symbolIndex == selectedIndex,
                    ignored -> {
                        selectedIndex = symbolIndex;
                        selectionListener.accept(result.symbols().get(symbolIndex));
                        showRecognition(result, labelMap);
                    }
            ));
            if (index < result.symbols().size() - 1) {
                add(Box.createVerticalStrut(10));
            }
        }
        revalidate();
        repaint();
    }

    public void clearSegments() {
        removeAll();
        selectedIndex = -1;
        showPlaceholder("No segmented symbols yet.");
    }

    private void showPlaceholder(String text) {
        removeAll();
        JLabel label = new JLabel(text);
        label.setAlignmentX(LEFT_ALIGNMENT);
        label.setBorder(new EmptyBorder(8, 8, 8, 8));
        label.setForeground(new Color(110, 110, 110));
        add(label);
        revalidate();
        repaint();
    }

    private static final class SymbolCardPanel extends JPanel {

        private SymbolCardPanel(
                RecognizedSymbol symbol,
                SymbolLabelMap labelMap,
                boolean selected,
                Consumer<RecognizedSymbol> onSelect
        ) {
            setLayout(new BorderLayout(12, 0));
            setOpaque(true);
            setBackground(selected ? new Color(243, 248, 255) : Color.WHITE);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(selected ? new Color(67, 114, 214) : new Color(219, 219, 219), selected ? 2 : 1),
                    new EmptyBorder(10, 10, 10, 10)
            ));
            setAlignmentX(LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 220));

            add(buildImagePanel(symbol), BorderLayout.WEST);
            add(buildInfoPanel(symbol, labelMap), BorderLayout.CENTER);
            attachSelectionHandler(this, symbol, onSelect);
        }

        private JPanel buildImagePanel(RecognizedSymbol symbol) {
            JPanel panel = new JPanel(new GridLayout(1, 2, 8, 0));
            panel.setOpaque(false);

            panel.add(createImageLabel("Crop", symbol.segment().croppedImage(), 76));
            panel.add(createImageLabel("28x28", symbol.segment().preprocessingResult().previewImage(), 76));
            return panel;
        }

        private JPanel buildInfoPanel(RecognizedSymbol symbol, SymbolLabelMap labelMap) {
            JPanel info = new JPanel();
            info.setOpaque(false);
            info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));

            JLabel header = new JLabel(String.format(
                    "Symbol %d: %s (%s)",
                    symbol.segment().index() + 1,
                    symbol.label(),
                    formatPercent(symbol.confidence())
            ));
            header.setFont(header.getFont().deriveFont(Font.BOLD, 15f));

            JLabel details = new JLabel(String.format(
                    "Bounds: [%d,%d]-[%d,%d] | pixels: %d",
                    symbol.segment().bounds().minX(),
                    symbol.segment().bounds().minY(),
                    symbol.segment().bounds().maxX(),
                    symbol.segment().bounds().maxY(),
                    symbol.segment().pixelCount()
            ));
            details.setForeground(new Color(90, 90, 90));

            JPanel barsPanel = new JPanel(new GridLayout(Math.min(4, labelMap.size()), 1, 0, 4));
            barsPanel.setOpaque(false);

            for (int classIndex : topIndices(symbol, Math.min(4, labelMap.size()))) {
                double probability = symbol.prediction().probabilities()[classIndex];
                JProgressBar bar = new JProgressBar(0, 1_000);
                bar.setValue((int) Math.round(probability * 1_000));
                bar.setStringPainted(true);
                bar.setString(String.format("%s  %s", labelMap.labelForIndex(classIndex), formatPercent(probability)));
                bar.setForeground(classIndex == symbol.prediction().predictedIndex()
                        ? new Color(36, 153, 93)
                        : new Color(47, 111, 237));
                bar.setBackground(new Color(238, 238, 238));
                barsPanel.add(bar);
            }

            info.add(header);
            info.add(Box.createVerticalStrut(4));
            info.add(details);
            info.add(Box.createVerticalStrut(8));
            info.add(barsPanel);
            return info;
        }

        private JLabel createImageLabel(String title, BufferedImage image, int size) {
            JLabel label = new JLabel(title, SwingConstants.CENTER);
            label.setHorizontalTextPosition(SwingConstants.CENTER);
            label.setVerticalTextPosition(SwingConstants.BOTTOM);
            label.setIcon(new ImageIcon(scaleIntoFrame(image, size, size)));
            label.setBorder(BorderFactory.createLineBorder(new Color(220, 220, 220)));
            label.setPreferredSize(new Dimension(size + 14, size + 28));
            return label;
        }

        private BufferedImage scaleIntoFrame(BufferedImage image, int width, int height) {
            BufferedImage framed = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = framed.createGraphics();
            try {
                graphics.setColor(Color.BLACK);
                graphics.fillRect(0, 0, width, height);
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

                double scale = Math.min(width / (double) image.getWidth(), height / (double) image.getHeight());
                int drawWidth = Math.max(1, (int) Math.round(image.getWidth() * scale));
                int drawHeight = Math.max(1, (int) Math.round(image.getHeight() * scale));
                int x = (width - drawWidth) / 2;
                int y = (height - drawHeight) / 2;
                graphics.drawImage(image, x, y, drawWidth, drawHeight, null);
            } finally {
                graphics.dispose();
            }
            return framed;
        }

        private List<Integer> topIndices(RecognizedSymbol symbol, int count) {
            List<Integer> indices = new ArrayList<>(symbol.prediction().probabilities().length);
            for (int index = 0; index < symbol.prediction().probabilities().length; index++) {
                indices.add(index);
            }
            indices.sort(Comparator.comparingDouble((Integer index) -> symbol.prediction().probabilities()[index]).reversed());
            return indices.subList(0, count);
        }

        private String formatPercent(double value) {
            return String.format("%.1f%%", value * 100.0);
        }

        private void attachSelectionHandler(Component component, RecognizedSymbol symbol, Consumer<RecognizedSymbol> onSelect) {
            component.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent event) {
                    onSelect.accept(symbol);
                }
            });
            if (component instanceof JPanel panel) {
                for (Component child : panel.getComponents()) {
                    attachSelectionHandler(child, symbol, onSelect);
                }
            }
        }
    }
}
