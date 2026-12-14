package dungeon.swing;

import dungeon.game.Game;
import dungeon.review.ReviewScenarios;
import dungeon.swing.menu.MainMenuPanel;
import dungeon.swing.menu.ClassSelectionPanel;
import dungeon.swing.menu.SettingsDialog;
import dungeon.world.DungeonGenerationConfig;
import dungeon.world.DungeonSizePreset;

import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;

/**
 * Entry point for the Swing edition of Floor 1: The Sunken Ward.
 * Default launch shows the main menu.
 * Supports optional {@code --seed <code>}, {@code --scenario <id>}, {@code --fixed-map},
 * {@code --map-size <preset>}, and {@code --list-scenarios} flags for reproducible runs
 * and deterministic scenario inspection.
 */
public final class SwingMain {

    private SwingMain() {
    }

    public static void main(String[] args) {
        Game initialGame;
        try {
            initialGame = args.length == 0 ? null : createGameFromArgs(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            printHelp();
            System.exit(2);
            return;
        }
        if (args.length != 0 && initialGame == null) {
            return; // --help requested
        }

        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        final Game gameToRun = initialGame;
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            } catch (Exception ignored) {
                // Default L&F is fine; GamePanel custom-paints its UI.
            }
            if (gameToRun == null) {
                showMainMenu();
            } else {
                new GameWindow(gameToRun).setVisible(true);
            }
        });
    }

    private static void showMainMenu() {
        JFrame frame = new JFrame("The Sunken Ward");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        MainMenuPanel menu = new MainMenuPanel(
                () -> showClassSelection(frame),
                () -> SettingsDialog.show(frame),
                frame::dispose);
        frame.setContentPane(menu);
        frame.setMinimumSize(new Dimension(780, 500));
        frame.setSize(1100, 720);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        menu.focusNewRun();
    }

    private static void showClassSelection(JFrame frame) {
        MainMenuPanel menu = (MainMenuPanel) frame.getContentPane();
        ClassSelectionPanel selection = new ClassSelectionPanel(
                adventurer -> {
                    frame.setContentPane(menu);
                    showFromMenu(frame, new GameWindow(Game.createClassRun(adventurer)));
                },
                () -> {
                    frame.setContentPane(menu);
                    frame.revalidate();
                    frame.repaint();
                    menu.focusNewRun();
                });
        frame.setContentPane(selection);
        frame.revalidate();
        frame.repaint();
        selection.requestFocusInWindow();
    }

    private static void showFromMenu(JFrame menu, JFrame child) {
        child.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                menu.setVisible(true);
                ((MainMenuPanel) menu.getContentPane()).focusNewRun();
            }
        });
        menu.setVisible(false);
        child.setVisible(true);
    }

    /**
     * Parses Swing launch arguments and builds the initial {@link Game} instance without
     * opening a window (also used by headless verification). Returns {@code null} for {@code --help}.
     */
    public static Game createGameFromArgs(String[] args) {
        boolean fixedMap = false;
        Long explicitSeed = null;
        DungeonSizePreset forcedMapSize = null;
        String scenarioId = null;

        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if ("--seed".equals(arg)) {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing value for --seed");
                    }
                    explicitSeed = parseSeed(args[++i]);
                } else if (arg.startsWith("--seed=")) {
                    explicitSeed = parseSeed(arg.substring("--seed=".length()));
                } else if ("--scenario".equals(arg)) {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing value for --scenario");
                    }
                    scenarioId = args[++i];
                } else if (arg.startsWith("--scenario=")) {
                    scenarioId = arg.substring("--scenario=".length());
                } else if ("--list-scenarios".equals(arg)) {
                    System.out.print(ReviewScenarios.formatScenarioList());
                    return null;
                } else if ("--fixed-map".equals(arg)) {
                    fixedMap = true;
                } else if ("--map-size".equals(arg)) {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing value for --map-size");
                    }
                    forcedMapSize = DungeonSizePreset.parse(args[++i]);
                } else if (arg.startsWith("--map-size=")) {
                    forcedMapSize = DungeonSizePreset.parse(arg.substring("--map-size=".length()));
                } else if ("--help".equals(arg) || "-h".equals(arg)) {
                    printHelp();
                    return null;
                } else {
                    throw new IllegalArgumentException("Unknown argument: " + arg);
                }
            }
        }

        if (scenarioId != null) {
            return ReviewScenarios.createScenario(scenarioId, explicitSeed);
        }
        if (fixedMap) {
            return explicitSeed != null
                    ? Game.createFixedMapFixture(explicitSeed)
                    : Game.createFixedMapFixture();
        }
        DungeonGenerationConfig genConfig = forcedMapSize != null
                ? DungeonGenerationConfig.forSizePreset(forcedMapSize)
                : DungeonGenerationConfig.DEFAULT;
        if (explicitSeed != null) {
            return Game.createSeededRun(explicitSeed, genConfig, true);
        }
        return Game.createRandomRun(genConfig);
    }

    private static long parseSeed(String raw) {
        return dungeon.world.SeedCode.parse(raw);
    }

    private static void printHelp() {
        System.out.println("Floor 1 - The Sunken Ward (Swing Edition)");
        System.out.println("Launch without arguments for the main menu.");
        System.out.println("Usage:");
        System.out.println("  java -jar game.jar [--seed <code>] [--scenario <id>] [--fixed-map] [--map-size small|medium|large]");
        System.out.println("Options:");
        System.out.println("  --seed <code>        Replay a 12- or 8-character code or integer (replayed on Restart)");
        System.out.println("  --scenario <id>      Start a deterministic playable review scenario (authoritative rules)");
        System.out.println("  --list-scenarios     List available deterministic review scenarios and exit");
        System.out.println("  --fixed-map          Use the deterministic 35x25 Floor 1 geometry fixture (current gameplay rules)");
        System.out.println("  --map-size <preset>  Force procedural size preset: small (25x19), medium (35x25), or large (45x31)");
        System.out.println("  --help, -h           Show this help message and exit");
    }
}
