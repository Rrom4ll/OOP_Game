package dungeon.swing.menu;

import dungeon.swing.render.UiTheme;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.HierarchyEvent;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;

public final class MainMenuPanel extends JPanel {
    private static final Color SHADE = new Color(9, 11, 17, 228);
    private final MenuBackdrop backdrop = new MenuBackdrop();
    private final Timer timer = new Timer(1000 / 24, event -> repaint());
    private final JButton play;
    private final JButton settings;
    private final JButton quit;
    private long startedAt;

    public MainMenuPanel(Runnable startRun, Runnable openSettings, Runnable closeMenu) {
        setLayout(null);
        setBackground(UiTheme.BG_CARD);
        play = addButton("New Run", startRun);
        settings = addButton("Settings", openSettings);
        quit = addButton("Quit", closeMenu);
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
            if (isShowing()) {
                startedAt = System.nanoTime();
                backdrop.restart();
                timer.start();
            } else {
                timer.stop();
            }
        });
    }

    private JButton addButton(String label, Runnable action) {
        JButton button = new JButton(label);
        button.setFont(UiTheme.FONT_PIXEL_MED);
        button.setForeground(UiTheme.TEXT_PRIMARY);
        button.setBackground(UiTheme.BG_BUTTON);
        button.setHorizontalAlignment(JButton.LEFT);
        button.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "pressed");
        button.getInputMap().put(KeyStroke.getKeyStroke("released ENTER"), "released");
        button.getInputMap().put(KeyStroke.getKeyStroke("UP"), "previousOption");
        button.getInputMap().put(KeyStroke.getKeyStroke("DOWN"), "nextOption");
        button.getActionMap().put("previousOption", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent event) {
                button.transferFocusBackward();
            }
        });
        button.getActionMap().put("nextOption", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent event) {
                button.transferFocus();
            }
        });
        button.addActionListener(event -> action.run());
        add(button);
        return button;
    }

    public void focusNewRun() {
        play.requestFocusInWindow();
    }

    @Override
    public void doLayout() {
        int left = leftMargin();
        int top = titleBaseline() + 30;
        play.setBounds(left, top, 256, 46);
        settings.setBounds(left, top + 58, 256, 46);
        quit.setBounds(left, top + 116, 256, 46);
    }

    private int leftMargin() {
        return Math.max(32, getWidth() / 14);
    }

    private int titleBaseline() {
        return Math.max(120, getHeight() * 5 / 11);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getWidth() <= 0 || getHeight() <= 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            double elapsed = startedAt == 0 ? 0 : (System.nanoTime() - startedAt) / 1e9;
            Rectangle bounds = new Rectangle(0, 0, getWidth(), getHeight());
            backdrop.paint(g, bounds, elapsed);
            g.setPaint(new GradientPaint(0, 0, SHADE, getWidth() * 0.72f, 0, new Color(9, 11, 17, 0)));
            g.fill(bounds);
            g.setColor(UiTheme.TEXT_PRIMARY);
            g.setFont(UiTheme.FONT_PIXEL_TITLE.deriveFont(48f));
            UiTheme.drawText(g, "The Sunken Ward", leftMargin(), titleBaseline());
            g.setColor(UiTheme.ACCENT_GOLD);
            g.fillRect(leftMargin(), titleBaseline() + 13, 74, 2);
        } finally {
            g.dispose();
        }
    }
}
