package dungeon.swing;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Entry point for the Swing edition of Floor 1: The Sunken Ward.
 */
public final class SwingMain {

    private SwingMain() {
    }

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            } catch (Exception ignored) {
                // Default L&F is fine; GamePanel custom-paints its UI.
            }
            GameWindow window = new GameWindow();
            window.setVisible(true);
        });
    }
}
