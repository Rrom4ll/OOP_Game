package dungeon;

import dungeon.cli.RenderSize;
import dungeon.cli.Renderer;
import dungeon.cli.TerminalDisplay;
import dungeon.game.Game;
import dungeon.review.ReviewScenarios;
import dungeon.world.DungeonGenerationConfig;
import dungeon.world.DungeonSizePreset;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Main {
    public static void main(String[] args) {
        RenderSize size = RenderSize.LARGE;
        boolean plain = false;
        boolean outputState = false;
        boolean showFrames = false;
        boolean dumpFinalFrame = false;
        boolean fixedMap = false;
        Long explicitSeed = null;
        DungeonSizePreset forcedMapSize = null;
        String scenarioId = null;
        Path scriptPath = null;

        try {
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if ("--size".equals(arg)) {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing value for --size");
                    }
                    size = RenderSize.parse(args[++i]);
                } else if (arg.startsWith("--size=")) {
                    size = RenderSize.parse(arg.substring("--size=".length()));
                } else if ("--seed".equals(arg)) {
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
                    return;
                } else if ("--fixed-map".equals(arg)) {
                    fixedMap = true;
                } else if ("--map-size".equals(arg)) {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing value for --map-size");
                    }
                    forcedMapSize = DungeonSizePreset.parse(args[++i]);
                } else if (arg.startsWith("--map-size=")) {
                    forcedMapSize = DungeonSizePreset.parse(arg.substring("--map-size=".length()));
                } else if ("--plain".equals(arg)) {
                    plain = true;
                } else if ("--state".equals(arg)) {
                    outputState = true;
                } else if ("--show-frames".equals(arg)) {
                    showFrames = true;
                } else if ("--dump-frame".equals(arg)) {
                    dumpFinalFrame = true;
                } else if ("--script".equals(arg)) {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing file path for --script");
                    }
                    scriptPath = Paths.get(args[++i]);
                } else if ("--help".equals(arg) || "-h".equals(arg)) {
                    printHelp();
                    return;
                } else {
                    throw new IllegalArgumentException("Unknown argument: " + arg);
                }
            }
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            printHelp();
            System.exit(2);
            return;
        }

        boolean suppressLiveFrames = (outputState || dumpFinalFrame) && !showFrames;
        boolean useAnsi = !plain && scriptPath == null && !suppressLiveFrames;

        Game game = createGame(explicitSeed, fixedMap, forcedMapSize, scenarioId);
        Renderer renderer = new Renderer();
        TerminalDisplay display = new TerminalDisplay(System.out, useAnsi);

        Thread shutdownHook = new Thread(display::cleanup);
        Runtime.getRuntime().addShutdownHook(shutdownHook);

        try {
            if (useAnsi) {
                display.init();
            }

            if (!suppressLiveFrames) {
                // First frame appears immediately on startup without waiting for input.
                display.drawFrame(renderer.render(game, size), size);
            }

            try (BufferedReader reader = openCommandReader(scriptPath)) {
                while (game.isRunning()) {
                    String line = reader.readLine();
                    if (line == null) {
                        // EOF exits cleanly.
                        game.handleCommand(null);
                        break;
                    }
                    boolean stillRunning = game.handleCommand(line);
                    if (!suppressLiveFrames && stillRunning) {
                        display.drawFrame(renderer.render(game, size), size);
                    }
                }
            }

            if (dumpFinalFrame) {
                String[] finalFrame = renderer.render(game, size);
                for (String row : finalFrame) {
                    System.out.println(row);
                }
            }

            if (outputState) {
                System.out.println(game.toStateJson());
            }
        } catch (IOException e) {
            display.cleanup();
            System.err.println("I/O error: " + e.getMessage());
            System.exit(1);
        } catch (RuntimeException e) {
            display.cleanup();
            System.err.println("Runtime error: " + e.getMessage());
            System.exit(1);
        } finally {
            display.cleanup();
            try {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            } catch (IllegalStateException ignored) {
                // JVM is already shutting down.
            }
        }
    }

    public static Game createGame(Long explicitSeed, boolean fixedMap, DungeonSizePreset forcedMapSize) {
        return createGame(explicitSeed, fixedMap, forcedMapSize, null);
    }

    public static Game createGame(Long explicitSeed, boolean fixedMap, DungeonSizePreset forcedMapSize, String scenarioId) {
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

    private static BufferedReader openCommandReader(Path scriptPath) throws IOException {
        if (scriptPath != null) {
            return Files.newBufferedReader(scriptPath, StandardCharsets.UTF_8);
        }
        return new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
    }

    private static void printHelp() {
        System.out.println("Floor 1 - The Sunken Ward (Java Terminal Dungeon Crawler)");
        System.out.println("Default launch starts a fresh compact Floor 1; maps grow to 45x31 at Floor 9.");
        System.out.println("Usage:");
        System.out.println("  java -cp game.jar dungeon.Main [--seed <code>] [--scenario <id>] [--fixed-map] [--map-size small|medium|large]");
        System.out.println("                                 [--size 240x70|160x50|120x40] [--plain] [--script <file>] [--state]");
        System.out.println("Options:");
        System.out.println("  --seed <code>        Replay a 12-character run code (8-character codes and integers also accepted)");
        System.out.println("  --scenario <id>      Run a deterministic review scenario (authoritative rules)");
        System.out.println("  --list-scenarios     List available deterministic review scenarios and exit");
        System.out.println("  --fixed-map          Use the deterministic 35x25 Floor 1 geometry fixture (current gameplay rules)");
        System.out.println("  --map-size <preset>  Force procedural size preset: small (25x19), medium (35x25), or large (45x31)");
        System.out.println("  --size <mode>        Display size: 240x70 (default), 160x50, or 120x40");
        System.out.println("  --plain              Disable ANSI escape sequences");
        System.out.println("  --script <file>      Read commands from file instead of stdin");
        System.out.println("  --state              Print final live game state as JSON");
        System.out.println("  --dump-frame         Print only the final rendered frame");
        System.out.println("  --show-frames        Also print intermediate frames when --state/--dump-frame is set");
        System.out.println("Skills: E lists level-eligible skills; LEARN <id> spends WP; CAST <id> spends Mana.");
        System.out.println("VIEW <id> reads skill details. Surge: Level 2, 3 WP to unlock, 5 Mana to prepare ATK +5.");
    }
}
