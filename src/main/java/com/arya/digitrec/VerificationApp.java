package com.arya.digitrec;

import com.arya.digitrec.recognition.ExpressionEvaluationResult;
import com.arya.digitrec.recognition.ExpressionParser;
import com.arya.digitrec.recognition.MultiSymbolRecognizer;
import com.arya.digitrec.recognition.SegmentationConfig;
import com.arya.digitrec.recognition.SymbolSegmentationResult;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class VerificationApp {

    private VerificationApp() {
    }

    public static void main(String[] args) throws IOException {
        runParserChecks();
        runSegmentationCheck();
        System.out.println("Verification checks passed.");
    }

    private static void runParserChecks() {
        assertCondition(ExpressionParser.interpret("314").isDigitsOnly(), "314 should parse as an integer.");
        assertCondition(ExpressionParser.interpret("0007").isDigitsOnly(), "0007 should parse as an integer.");

        ExpressionEvaluationResult add = ExpressionParser.interpret("12+8");
        assertCondition(add.isValidExpression() && "20".equals(add.evaluatedResult().toString()), "12+8 should evaluate to 20.");

        ExpressionEvaluationResult subtract = ExpressionParser.interpret("45-19");
        assertCondition(subtract.isValidExpression() && "26".equals(subtract.evaluatedResult().toString()), "45-19 should evaluate to 26.");

        ExpressionEvaluationResult multiply = ExpressionParser.interpret("6x7");
        assertCondition(multiply.isValidExpression() && "42".equals(multiply.evaluatedResult().toString()), "6x7 should evaluate to 42.");

        ExpressionEvaluationResult invalid = ExpressionParser.interpret("1+2+3");
        assertCondition(!invalid.isValidExpression(), "1+2+3 should remain unsupported.");
    }

    private static void runSegmentationCheck() throws IOException {
        BufferedImage demo = renderDemoExpression();
        Files.createDirectories(Path.of("target"));
        ImageIO.write(demo, "png", Path.of("target", "verification-demo.png").toFile());

        SymbolSegmentationResult result = MultiSymbolRecognizer.segment(demo, SegmentationConfig.DEFAULT);
        assertCondition(result.segments().size() == 4, "Demo expression should segment into four symbols.");
        System.out.println("Segmentation demo saved to " + Path.of("target", "verification-demo.png").toAbsolutePath());
        for (int index = 0; index < result.segments().size(); index++) {
            System.out.println("  Symbol " + (index + 1) + " bounds: " + result.segments().get(index).bounds());
        }
    }

    private static BufferedImage renderDemoExpression() {
        BufferedImage image = new BufferedImage(420, 420, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(Color.WHITE);

            Font font = new Font("SansSerif", Font.BOLD, 120);
            graphics.setFont(font);
            FontMetrics metrics = graphics.getFontMetrics(font);

            String[] tokens = {"1", "2", "+", "8"};
            int spacing = 24;
            int totalWidth = 0;
            for (String token : tokens) {
                totalWidth += metrics.stringWidth(token);
            }
            totalWidth += spacing * (tokens.length - 1);

            int x = (image.getWidth() - totalWidth) / 2;
            int baseline = image.getHeight() / 2 + metrics.getAscent() / 3;
            for (String token : tokens) {
                graphics.drawString(token, x, baseline);
                x += metrics.stringWidth(token) + spacing;
            }
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static void assertCondition(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
