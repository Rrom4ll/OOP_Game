package dungeon.swing;

import dungeon.DungeonGenerationConfig;
import dungeon.DungeonSizePreset;
import dungeon.Game;
import dungeon.ReviewScenarios;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Separate Swing entry point for launching deterministic playable review scenarios
 * and seeded runs without adding debug buttons or clutter to the normal game HUD.
 *
 * Each launched scenario runs inside a standard {@link GameWindow} backed by the
 * authoritative {@link Game}, {@link GameController}, and {@link GamePanel} engine.
 */
public final class ReviewScenarioLauncherMain {

    private static final Color BG_DARK = new Color(14, 17, 24);
    private static final Color BG_CARD = new Color(24, 29, 41);
    private static final Color BORDER_COL = new Color(62, 74, 98);
    private static final Color TEXT_MAIN = new Color(235, 240, 248);
    private static final Color TEXT_SUB = new Color(165, 178, 202);
    private static final Color ACCENT_GOLD = new Color(236, 188, 72);
    private static final Color ACCENT_CYAN = new Color(76, 198, 224);

    private ReviewScenarioLauncherMain() {
    }

    public static void main(String[] args) {
        if (args != null && args.length > 0) {
            for (String arg : args) {
                if ("--list-scenarios".equals(arg)) {
                    System.out.print(ReviewScenarios.formatScenarioList());
                    return;
                }
                if ("--help".equals(arg) || "-h".equals(arg)) {
                    printHelp();
                    return;
                }
            }
            // Direct scenario / seed launch without opening the selector UI
            SwingMain.main(args);
            return;
        }

        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            } catch (Exception ignored) {
                // Default L&F is fine.
            }
            JFrame launcher = createLauncherFrame();
            launcher.setVisible(true);
        });
    }

    private static JFrame createLauncherFrame() {
        JFrame frame = new JFrame("Floor 1: The Sunken Ward — Deterministic Review Scenarios");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.setMinimumSize(new Dimension(780, 620));
        frame.setSize(860, 680);
        frame.setLocationRelativeTo(null);

        List<GameWindow> openWindows = new ArrayList<>();
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                for (GameWindow win : new ArrayList<>(openWindows)) {
                    if (win.isDisplayable()) {
                        win.closeCleanly();
                    }
                }
                openWindows.clear();
            }
        });

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(BG_DARK);
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        // Header
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBackground(BG_DARK);

        JLabel title = new JLabel("DETERMINISTIC REVIEW SCENARIOS");
        title.setForeground(ACCENT_GOLD);
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        header.add(title);

        JLabel subtitle = new JLabel(
                "Runs the real Floor 1 engine (same rules, HUD & controls). Closing a game window returns here; Play.vbs launches normal random runs.");
        subtitle.setForeground(TEXT_SUB);
        subtitle.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        header.add(Box.createVerticalStrut(4));
        header.add(subtitle);
        root.add(header, BorderLayout.NORTH);

        // Scenario list
        JPanel listPanel = new JPanel();
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        listPanel.setBackground(BG_DARK);

        for (ReviewScenarios.ScenarioDescriptor desc : ReviewScenarios.getAll()) {
            JPanel row = new JPanel(new BorderLayout(12, 4));
            row.setBackground(BG_CARD);
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER_COL),
                    BorderFactory.createEmptyBorder(10, 12, 10, 12)
            ));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));

            JPanel textCol = new JPanel(new GridLayout(2, 1, 0, 3));
            textCol.setOpaque(false);

            JLabel nameLbl = new JLabel(desc.getTitle() + "   [" + desc.getId() + "]");
            nameLbl.setForeground(TEXT_MAIN);
            nameLbl.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            textCol.add(nameLbl);

            JLabel descLbl = new JLabel(desc.getSummary());
            descLbl.setForeground(TEXT_SUB);
            descLbl.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            textCol.add(descLbl);

            JButton launchBtn = createStyledButton("Launch", ACCENT_CYAN);
            launchBtn.setPreferredSize(new Dimension(112, 34));
            launchBtn.addActionListener(ev -> {
                Game game = ReviewScenarios.createScenario(desc.getId());
                openScenarioWindow(game, openWindows);
            });

            row.add(textCol, BorderLayout.CENTER);
            row.add(launchBtn, BorderLayout.EAST);

            listPanel.add(row);
            listPanel.add(Box.createVerticalStrut(8));
        }

        JScrollPane scroll = new JScrollPane(listPanel);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(BG_DARK);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        root.add(scroll, BorderLayout.CENTER);

        // Bottom: Custom Seed / Map Size bar + Normal Random + Close
        JPanel footer = new JPanel(new BorderLayout(10, 8));
        footer.setBackground(BG_DARK);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_COL),
                BorderFactory.createEmptyBorder(12, 0, 0, 0)
        ));

        JPanel seedPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        seedPanel.setOpaque(false);

        JLabel seedLbl = new JLabel("Custom Seed:");
        seedLbl.setForeground(TEXT_MAIN);
        seedPanel.add(seedLbl);

        JTextField seedField = new JTextField("K7MP4X9R", 10);
        seedField.setBackground(BG_CARD);
        seedField.setForeground(TEXT_MAIN);
        seedField.setCaretColor(TEXT_MAIN);
        seedField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_COL),
                BorderFactory.createEmptyBorder(4, 6, 4, 6)
        ));
        seedPanel.add(seedField);

        JComboBox<String> sizeCombo = new JComboBox<>(new String[]{
                "Progressive Size", "Small (25x19)", "Medium (35x25)", "Large (45x31)"
        });
        sizeCombo.setBackground(BG_CARD);
        sizeCombo.setForeground(TEXT_MAIN);
        seedPanel.add(sizeCombo);

        JButton seedBtn = createStyledButton("Launch Seed", ACCENT_GOLD);
        seedBtn.addActionListener(ev -> {
            String raw = seedField.getText().trim();
            long parsedSeed;
            try {
                parsedSeed = dungeon.SeedCode.parse(raw);
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(frame,
                        "Enter an 8-character run code (e.g. K7MP4X9R).",
                        "Invalid Seed", JOptionPane.WARNING_MESSAGE);
                return;
            }
            DungeonGenerationConfig genCfg = switch (sizeCombo.getSelectedIndex()) {
                case 1 -> DungeonGenerationConfig.forSizePreset(DungeonSizePreset.SMALL);
                case 2 -> DungeonGenerationConfig.forSizePreset(DungeonSizePreset.MEDIUM);
                case 3 -> DungeonGenerationConfig.forSizePreset(DungeonSizePreset.LARGE);
                default -> DungeonGenerationConfig.DEFAULT;
            };
            openScenarioWindow(Game.createSeededRun(parsedSeed, genCfg, true), openWindows);
        });
        seedPanel.add(seedBtn);

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightBtns.setOpaque(false);

        JButton normalBtn = createStyledButton("Normal Random Run", TEXT_MAIN);
        normalBtn.addActionListener(ev -> openScenarioWindow(new Game(), openWindows));
        rightBtns.add(normalBtn);

        JButton closeBtn = createStyledButton("Close", new Color(224, 96, 96));
        closeBtn.addActionListener(ev -> frame.dispose());
        rightBtns.add(closeBtn);

        footer.add(seedPanel, BorderLayout.WEST);
        footer.add(rightBtns, BorderLayout.EAST);
        root.add(footer, BorderLayout.SOUTH);

        frame.setContentPane(root);
        return frame;
    }

    private static void openScenarioWindow(Game game, List<GameWindow> openWindows) {
        GameWindow window = new GameWindow(game);
        openWindows.add(window);
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                openWindows.remove(window);
            }
        });
        window.setVisible(true);
    }

    private static JButton createStyledButton(String label, Color borderAccent) {
        JButton btn = new JButton(label);
        btn.setBackground(new Color(32, 39, 54));
        btn.setForeground(TEXT_MAIN);
        btn.setFocusPainted(false);
        btn.setAlignmentX(Component.CENTER_ALIGNMENT);
        btn.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderAccent),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)
        ));
        return btn;
    }

    private static void printHelp() {
        System.out.println("Floor 1 - The Sunken Ward (Deterministic Review Scenario Launcher)");
        System.out.println("Usage:");
        System.out.println("  ReviewScenarios.vbs                        Open graphical scenario picker");
        System.out.println("  ReviewScenarios.cmd --list-scenarios       List available scenario IDs");
        System.out.println("  ReviewScenarios.cmd --scenario <id> [--seed <code>]");
        System.out.println("  ReviewScenarios.cmd --seed <code> [--map-size small|medium|large]");
        System.out.println();
        System.out.print(ReviewScenarios.formatScenarioList());
    }
}
