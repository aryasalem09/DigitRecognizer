package com.arya.digitrec.gui;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.border.TitledBorder;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

public class ProcessedImagePanel extends JPanel {

    private static final int PREVIEW_SIZE = 190;
    private static final String DEFAULT_TITLE = "Selected Processed 28x28";

    private final TitledBorder border;
    private BufferedImage previewImage;

    public ProcessedImagePanel() {
        setPreferredSize(new Dimension(PREVIEW_SIZE, PREVIEW_SIZE));
        setMinimumSize(new Dimension(PREVIEW_SIZE, PREVIEW_SIZE));
        border = BorderFactory.createTitledBorder(DEFAULT_TITLE);
        setBorder(border);
        setBackground(new Color(245, 245, 245));
    }

    public void setPreviewImage(BufferedImage previewImage) {
        setPreviewImage(previewImage, DEFAULT_TITLE);
    }

    public void setPreviewImage(BufferedImage previewImage, String title) {
        this.previewImage = previewImage;
        border.setTitle(title == null || title.isBlank() ? DEFAULT_TITLE : title);
        repaint();
    }

    public void setPreviewTitle(String title) {
        border.setTitle(title == null || title.isBlank() ? DEFAULT_TITLE : title);
        repaint();
    }

    public void clearPreview() {
        previewImage = null;
        border.setTitle(DEFAULT_TITLE);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setColor(new Color(245, 245, 245));
            g2.fillRect(0, 0, getWidth(), getHeight());

            if (previewImage == null) {
                g2.setColor(new Color(120, 120, 120));
                g2.drawString("No processed symbol yet", 26, getHeight() / 2);
                return;
            }

            int drawSize = Math.min(getWidth() - 24, getHeight() - 36);
            int x = (getWidth() - drawSize) / 2;
            int y = (getHeight() - drawSize) / 2 + 8;

            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g2.drawImage(previewImage, x, y, drawSize, drawSize, null);

            g2.setColor(new Color(200, 200, 200, 120));
            for (int i = 1; i < 28; i++) {
                int lineX = x + i * drawSize / 28;
                int lineY = y + i * drawSize / 28;
                g2.drawLine(lineX, y, lineX, y + drawSize);
                g2.drawLine(x, lineY, x + drawSize, lineY);
            }
        } finally {
            g2.dispose();
        }
    }
}
