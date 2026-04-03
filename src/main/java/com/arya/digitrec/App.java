package com.arya.digitrec;

import com.arya.digitrec.gui.MainFrame;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;

public final class App {

    private App() {
    }

    public static void main(String[] args) {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("The GUI cannot start in a headless environment.");
            System.exit(1);
        }

        MainFrame.configureLookAndFeel();
        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame();
            frame.setVisible(true);
        });
    }
}
