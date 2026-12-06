package dungeon.swing;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;
import javax.swing.JFrame;
import javax.swing.WindowConstants;

/**
 * Resizable top-level Swing window hosting {@link GamePanel}.
 * Sizes cleanly to the desktop working area (~1440x900 when available, minimum 1024x720),
 * clears held keys on focus loss, and stops timers cleanly on Quit or window close.
 */
public final class GameWindow extends JFrame {

    private static final int TARGET_WIDTH = 1440;
    private static final int TARGET_HEIGHT = 900;
    private static final int MIN_WIDTH = 1024;
    private static final int MIN_HEIGHT = 720;

    private final GamePanel gamePanel;

    public GameWindow() {
        this(new GamePanel());
    }

    public GameWindow(dungeon.game.Game game) {
        this(new GamePanel(new GameController(game != null ? game : new dungeon.game.Game())));
    }

    public GameWindow(GamePanel gamePanel) {
        super(buildWindowTitle(gamePanel));
        this.gamePanel = gamePanel;

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        add(gamePanel, BorderLayout.CENTER);
        setResizable(true);
        setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));

        configureInitialBounds();

        gamePanel.getController().loadAudioSettings();
        gamePanel.getController().setQuitHandler(this::closeCleanly);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                gamePanel.getController().startAudio();
                gamePanel.requestFocusInWindow();
            }

            @Override
            public void windowClosing(WindowEvent e) {
                gamePanel.stopTimer();
                gamePanel.getController().clearHeldKeys();
                gamePanel.getController().closeAudio();
            }

            @Override
            public void windowClosed(WindowEvent e) {
                gamePanel.stopTimer();
                gamePanel.getController().clearHeldKeys();
                gamePanel.getController().closeAudio();
            }

            @Override
            public void windowDeactivated(WindowEvent e) {
                gamePanel.getController().clearHeldKeys();
            }
        });

        addWindowFocusListener(new WindowFocusListener() {
            @Override
            public void windowGainedFocus(WindowEvent e) {
                gamePanel.requestFocusInWindow();
            }

            @Override
            public void windowLostFocus(WindowEvent e) {
                gamePanel.getController().clearHeldKeys();
            }
        });
    }

    private static String buildWindowTitle(GamePanel panel) {
        if (panel != null && panel.getGame() != null && panel.getGame().isReviewScenario()) {
            return "Floor 1: The Sunken Ward — Review Scenario: " + panel.getGame().getScenarioTitle();
        }
        return "The Sunken Ward — Endless Dungeon Crawler";
    }

    public GamePanel getGamePanel() {
        return gamePanel;
    }

    public void closeCleanly() {
        gamePanel.stopTimer();
        gamePanel.getController().clearHeldKeys();
        gamePanel.getController().closeAudio();
        dispose();
    }

    private void configureInitialBounds() {
        Rectangle workArea = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int width = Math.min(TARGET_WIDTH, Math.max(MIN_WIDTH, workArea.width - 24));
        int height = Math.min(TARGET_HEIGHT, Math.max(MIN_HEIGHT, workArea.height - 24));
        if (workArea.width < MIN_WIDTH) {
            width = workArea.width;
        }
        if (workArea.height < MIN_HEIGHT) {
            height = workArea.height;
        }
        setSize(width, height);
        int x = workArea.x + Math.max(0, (workArea.width - width) / 2);
        int y = workArea.y + Math.max(0, (workArea.height - height) / 2);
        setLocation(x, y);
    }
}
