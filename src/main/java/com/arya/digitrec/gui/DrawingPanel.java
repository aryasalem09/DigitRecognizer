package com.arya.digitrec.gui;

import com.arya.digitrec.recognition.BoundingBox;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;

public class DrawingPanel extends JPanel {

    private static final int DEFAULT_SIZE = 420;
    private static final float BRUSH_SIZE = 24.0f;

    private BufferedImage canvasImage;
    private Point lastPoint;
    private List<BoundingBox> detectedBoxes = List.of();
    private boolean showBoundingBoxes;

    public DrawingPanel() {
        setPreferredSize(new Dimension(DEFAULT_SIZE, DEFAULT_SIZE));
        setBackground(Color.BLACK);

        MouseAdapter mouseAdapter = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                ensureCanvas();
                lastPoint = event.getPoint();
                drawDot(lastPoint);
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                ensureCanvas();
                Point current = event.getPoint();
                drawStroke(lastPoint, current);
                lastPoint = current;
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                lastPoint = null;
            }
        };

        addMouseListener(mouseAdapter);
        addMouseMotionListener(mouseAdapter);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                resizeCanvas();
            }
        });
    }

    public void clearCanvas() {
        ensureCanvas();
        Graphics2D graphics = canvasImage.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, canvasImage.getWidth(), canvasImage.getHeight());
        } finally {
            graphics.dispose();
        }
        clearDetectedBoxes();
        repaint();
    }

    public void loadDemoExpression() {
        ensureCanvas();
        clearCanvas();

        Graphics2D graphics = canvasImage.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(Color.WHITE);
            Font font = new Font("SansSerif", Font.BOLD, Math.max(92, canvasImage.getHeight() / 3));
            graphics.setFont(font);
            FontMetrics metrics = graphics.getFontMetrics(font);

            String[] tokens = {"1", "2", "+", "8"};
            int spacing = Math.max(18, canvasImage.getWidth() / 18);
            int totalWidth = 0;
            for (String token : tokens) {
                totalWidth += metrics.stringWidth(token);
            }
            totalWidth += spacing * (tokens.length - 1);

            int x = Math.max(20, (canvasImage.getWidth() - totalWidth) / 2);
            int baseline = canvasImage.getHeight() / 2 + metrics.getAscent() / 3;
            for (int index = 0; index < tokens.length; index++) {
                String token = tokens[index];
                int yOffset = switch (index) {
                    case 1 -> -6;
                    case 2 -> 4;
                    case 3 -> 2;
                    default -> 0;
                };
                graphics.drawString(token, x, baseline + yOffset);
                x += metrics.stringWidth(token) + spacing;
            }
        } finally {
            graphics.dispose();
        }

        clearDetectedBoxes();
        repaint();
    }

    public void loadCanvasImage(BufferedImage image) {
        ensureCanvas();
        Graphics2D graphics = canvasImage.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, canvasImage.getWidth(), canvasImage.getHeight());
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            double scale = Math.min(canvasImage.getWidth() / (double) image.getWidth(), canvasImage.getHeight() / (double) image.getHeight());
            int drawWidth = Math.max(1, (int) Math.round(image.getWidth() * scale));
            int drawHeight = Math.max(1, (int) Math.round(image.getHeight() * scale));
            int x = (canvasImage.getWidth() - drawWidth) / 2;
            int y = (canvasImage.getHeight() - drawHeight) / 2;
            graphics.drawImage(image, x, y, drawWidth, drawHeight, null);
        } finally {
            graphics.dispose();
        }
        clearDetectedBoxes();
        repaint();
    }

    public void setDetectedBoxes(List<BoundingBox> boxes) {
        detectedBoxes = List.copyOf(boxes);
        repaint();
    }

    public void clearDetectedBoxes() {
        detectedBoxes = List.of();
        repaint();
    }

    public void setShowBoundingBoxes(boolean showBoundingBoxes) {
        this.showBoundingBoxes = showBoundingBoxes;
        repaint();
    }

    public BufferedImage getCanvasImageCopy() {
        ensureCanvas();
        BufferedImage copy = new BufferedImage(canvasImage.getWidth(), canvasImage.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = copy.createGraphics();
        try {
            graphics.drawImage(canvasImage, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        return copy;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        ensureCanvas();
        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.drawImage(canvasImage, 0, 0, null);
            if (showBoundingBoxes) {
                paintDetectedBoxes(g2);
            }
        } finally {
            g2.dispose();
        }
    }

    private void paintDetectedBoxes(Graphics2D graphics) {
        if (detectedBoxes.isEmpty()) {
            return;
        }

        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setStroke(new BasicStroke(2.5f));
        graphics.setFont(graphics.getFont().deriveFont(Font.BOLD, 12f));

        for (int index = 0; index < detectedBoxes.size(); index++) {
            BoundingBox box = detectedBoxes.get(index);
            graphics.setColor(new Color(0, 0, 0, 120));
            graphics.drawRect(box.minX() + 1, box.minY() + 1, box.width(), box.height());

            graphics.setColor(new Color(255, 200, 64, 220));
            graphics.drawRect(box.minX(), box.minY(), box.width(), box.height());

            int labelX = Math.max(0, box.minX());
            int labelY = Math.max(0, box.minY() - 18);
            graphics.setColor(new Color(0, 0, 0, 175));
            graphics.fillRoundRect(labelX, labelY, 24, 18, 8, 8);
            graphics.setColor(new Color(255, 200, 64, 220));
            graphics.drawRoundRect(labelX, labelY, 24, 18, 8, 8);

            graphics.setColor(Color.WHITE);
            graphics.drawString(Integer.toString(index + 1), labelX + 7, labelY + 13);
        }
    }

    private void drawDot(Point point) {
        Graphics2D graphics = createBrushGraphics();
        try {
            int radius = Math.round(BRUSH_SIZE / 2.0f);
            graphics.fillOval(point.x - radius, point.y - radius, radius * 2, radius * 2);
        } finally {
            graphics.dispose();
        }
        repaint();
    }

    private void drawStroke(Point from, Point to) {
        if (from == null || to == null) {
            return;
        }

        Graphics2D graphics = createBrushGraphics();
        try {
            graphics.drawLine(from.x, from.y, to.x, to.y);
        } finally {
            graphics.dispose();
        }
        repaint();
    }

    private Graphics2D createBrushGraphics() {
        Graphics2D graphics = canvasImage.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        graphics.setColor(Color.WHITE);
        graphics.setStroke(new BasicStroke(BRUSH_SIZE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        return graphics;
    }

    private void ensureCanvas() {
        if (canvasImage == null) {
            int width = Math.max(1, getWidth() > 0 ? getWidth() : DEFAULT_SIZE);
            int height = Math.max(1, getHeight() > 0 ? getHeight() : DEFAULT_SIZE);
            canvasImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = canvasImage.createGraphics();
            try {
                graphics.setColor(Color.BLACK);
                graphics.fillRect(0, 0, width, height);
            } finally {
                graphics.dispose();
            }
        }
    }

    private void resizeCanvas() {
        int width = Math.max(1, getWidth());
        int height = Math.max(1, getHeight());
        if (canvasImage != null && canvasImage.getWidth() == width && canvasImage.getHeight() == height) {
            return;
        }

        BufferedImage resized = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = resized.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, width, height);
            if (canvasImage != null) {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.drawImage(canvasImage, 0, 0, width, height, null);
            }
        } finally {
            graphics.dispose();
        }

        canvasImage = resized;
        clearDetectedBoxes();
        repaint();
    }
}
