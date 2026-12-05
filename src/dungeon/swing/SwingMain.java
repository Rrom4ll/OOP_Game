package dungeon.swing;

import dungeon.DungeonGenerationConfig;
import dungeon.DungeonSizePreset;
import dungeon.Game;
import dungeon.ReviewScenarios;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Entry point for the Swing edition of Floor 1: The Sunken Ward.
 * Default launch starts a fresh random Floor 1 dungeon (varying layout and map size).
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
            initialGame = createGameFromArgs(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            printHelp();
            System.exit(2);
            return;
        }
        if (initialGame == null) {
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
            Game selectedGame = gameToRun;
            if (args.length == 0) {
                String play = "Play Endless";
                String warden = "Try Gate Warden";
                String[] options = {play, warden};
                int choice = JOptionPane.showOptionDialog(null, "Choose where to start.", "The Sunken Ward",
                        JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, play);
                if (choice < 0) return;
                if (choice == 1) selectedGame = ReviewScenarios.createScenario(ReviewScenarios.WARDEN_ARENA);
            }
            GameWindow window = new GameWindow(selectedGame);
            window.setVisible(true);
        });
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
        return dungeon.SeedCode.parse(raw);
    }

    private static void printHelp() {
        System.out.println("Floor 1 - The Sunken Ward (Swing Edition)");
        System.out.println("Default launch starts a fresh compact Floor 1; maps grow to 45x31 at Floor 9.");
        System.out.println("Usage:");
        System.out.println("  java -jar game.jar [--seed <code>] [--scenario <id>] [--fixed-map] [--map-size small|medium|large]");
        System.out.println("Options:");
        System.out.println("  --seed <code>        Start with an explicit deterministic seed (replayed on Restart)");
        System.out.println("  --scenario <id>      Start a deterministic playable review scenario (authoritative rules)");
        System.out.println("  --list-scenarios     List available deterministic review scenarios and exit");
        System.out.println("  --fixed-map          Use the deterministic 35x25 Floor 1 geometry fixture (current gameplay rules)");
        System.out.println("  --map-size <preset>  Force procedural size preset: small (25x19), medium (35x25), or large (45x31)");
        System.out.println("  --help, -h           Show this help message and exit");
    }
}
