package dungeon;

import dungeon.enemy.Enemy;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.game.PlayerTestAccess;
import dungeon.review.ReviewScenarios;
import dungeon.swing.ActionOutcome;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
import dungeon.swing.audio.SoundManager.BackgroundTrack;
import dungeon.swing.render.OverlayRenderer;
import dungeon.world.Direction;
import dungeon.world.DungeonBiome;
import dungeon.world.DungeonMap;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.sound.sampled.AudioSystem;
import javax.swing.SwingUtilities;

public final class BossIntroVerification {
    private static int checks;

    public static void main(String[] args) throws Exception {
        Path previews = args.length == 0 ? Path.of("build/boss-intro-previews") : Path.of(args[0]);
        Files.createDirectories(previews);
        var music = BossIntroVerification.class.getResource("/audio/bossfight.wav");
        check(music != null, "Boss music is bundled as /audio/bossfight.wav");
        try (var stream = AudioSystem.getAudioInputStream(music)) {
            check(stream.getFrameLength() > 0, "Bundled boss music is a readable, non-empty WAV");
        }
        SwingUtilities.invokeAndWait(() -> {
            try {
                scenarioIntro(ReviewScenarios.WARDEN_ARENA, previews.resolve("warden-intro.png"), false);
                scenarioIntro(ReviewScenarios.DRAGON_ARENA, previews.resolve("dragon-intro.png"), true);
                endlessProgression();
            } catch (Exception ex) {
                throw new AssertionError("Boss introduction verification failed", ex);
            }
        });
        System.out.println("BossIntroVerification: " + checks + " checks passed.");
    }

    private static void scenarioIntro(String id, Path preview, boolean useKeyboard) throws Exception {
        Game game = ReviewScenarios.createScenario(id);
        GameController controller = new GameController(game);
        controller.toggleSoundMuted();
        try {
            GamePanel panel = new GamePanel(controller);
            check(controller.getOverlay() == OverlayMode.BOSS_INTRO, "Review starts with the boss introduction: " + id);
            check(controller.getBackgroundTrack() == BackgroundTrack.BOSS_FIGHT, "Arena selects the boss theme on arrival");
            assertBlocked(controller);

            Rectangle close = renderIntro(panel, preview);
            click(panel, panel.getWidth() - 75, 22);
            check(controller.getOverlay() == OverlayMode.BOSS_INTRO, "Background links cannot replace the boss introduction");
            if (useKeyboard) {
                controller.onKeyPressed("ENTER");
                controller.onKeyPressed("ENTER");
                controller.onKeyReleased("ENTER");
            } else {
                click(panel, (int) close.getCenterX(), (int) close.getCenterY());
            }
            check(controller.getOverlay() == OverlayMode.NONE && game.getWorldTurn() == 0
                    && game.getCommandCount() == 0, "Close only dismisses the introduction");
            check(controller.getBackgroundTrack() == BackgroundTrack.BOSS_FIGHT, "Boss music continues after Close");
            tap(controller, "D");
            controller.completeAnimations();
            check(game.getWorldTurn() == 1 && controller.getOverlay() == OverlayMode.NONE,
                    "Controls resume and the introduction stays dismissed during this visit");

            controller.restartGame();
            check(game.getWorldTurn() == 0 && controller.getOverlay() == OverlayMode.BOSS_INTRO,
                    "Restarting the review starts a fresh encounter with an introduction");
            tap(controller, "ESCAPE");
            check(controller.getOverlay() == OverlayMode.NONE && game.getWorldTurn() == 0,
                    "Escape closes the introduction without opening Pause or advancing a turn");
            defeatBoss(controller);
            approach(game, game.getMap().getStairsX(), game.getMap().getStairsY());
            controller.executeCoreAction("W");
            controller.completeAnimations();
            check(controller.getOverlay() == OverlayMode.VICTORY && controller.getBackgroundTrack() == BackgroundTrack.SILENT,
                    "The victory screen stops background music");
        } finally {
            controller.closeAudio();
        }
    }

    private static void assertBlocked(GameController controller) {
        Game game = controller.getGame();
        Player player = game.getPlayer();
        Enemy boss = game.getMap().getBoss();
        int x = player.getX(), y = player.getY(), hp = player.getHp(), mana = player.getMana();
        int bossX = boss.getX(), bossY = boss.getY(), bossHp = boss.getHp();
        int turn = game.getWorldTurn(), commands = game.getCommandCount();
        Direction direction = player.getDirection();
        for (String key : List.of("W", "A", "D", "I", "E", "M", "F3", "1")) tap(controller, key);
        check(controller.executeCoreAction("W") == null, "Direct gameplay actions are ignored with the introduction open");
        check(controller.getOverlay() == OverlayMode.BOSS_INTRO && game.getMode() == GameMode.EXPLORE,
                "Gameplay and menu inputs cannot replace the introduction");
        check(game.getWorldTurn() == turn && game.getCommandCount() == commands
                && player.getX() == x && player.getY() == y && player.getDirection() == direction
                && player.getHp() == hp && player.getMana() == mana
                && boss.getX() == bossX && boss.getY() == bossY && boss.getHp() == bossHp,
                "The introduction leaves player, boss and turn state untouched");
    }

    private static Rectangle renderIntro(GamePanel panel, Path preview) throws Exception {
        int width = 1024, height = 720;
        panel.setSize(width, height);
        BufferedImage frame = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = frame.createGraphics();
        try {
            panel.paint(graphics);
        } finally {
            graphics.dispose();
        }
        ImageIO.write(frame, "png", preview.toFile());

        List<OverlayRenderer.HitRegion> regions = new ArrayList<>();
        Graphics2D scratch = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).createGraphics();
        try {
            new OverlayRenderer().paintOverlay(scratch, width, height, panel.getController(), null, regions);
        } finally {
            scratch.dispose();
        }
        check(regions.size() == 1 && regions.getFirst().onClick != null, "The introduction has a Close button");
        Rectangle close = regions.getFirst().bounds;
        check(new Rectangle(0, 0, width, height).contains(close), "Close fits in the minimum game window");
        return close;
    }

    private static void endlessProgression() {
        Game game = new Game(42);
        GameController controller = new GameController(game);
        controller.toggleSoundMuted();
        try {
            for (int floor = 1; floor <= 11; floor++) {
                check(game.getFloorNumber() == floor, "The normal game enters floor " + floor);
                DungeonMap map = game.getMap();
                if (map.isBossArena()) {
                    check(controller.getOverlay() == OverlayMode.BOSS_INTRO
                            && controller.getBackgroundTrack() == BackgroundTrack.BOSS_FIGHT,
                            "Descending to a boss opens the introduction and starts its theme together: " + floor);
                    check(game.getLastTurnEvents().isEmpty(), "The boss cannot act on the stairs transition");
                    assertBlocked(controller);
                    controller.closeBossIntro();
                    defeatBoss(controller);
                } else {
                    check(controller.getOverlay() == OverlayMode.NONE
                            && controller.getBackgroundTrack() == BackgroundTrack.AMBIENCE,
                            "Ordinary floor has its normal controls and ambience: " + floor);
                }
                if (floor == 11) {
                    check(map.getBiome() == DungeonBiome.ROOTBOUND_GROVE, "The normal descent from Floor 10 enters the grove");
                    check(game.getLastMessage().contains("Rootbound Grove"), "The transition announces the new biome");
                    break;
                }
                check(map.getBiome() == DungeonBiome.SUNKEN_WARD, "Floors 1 through 10 retain the Ward");
                approach(game, map.getStairsX(), map.getStairsY());
                int turn = game.getWorldTurn();
                ActionOutcome descended = controller.executeCoreAction("W");
                controller.completeAnimations();
                check(descended.type == ActionOutcome.Type.FLOOR_DESCENDED && game.getWorldTurn() == turn + 1,
                        "Only the stairs action takes a turn on entry to the next floor");
            }
        } finally {
            controller.closeAudio();
        }
    }

    private static void defeatBoss(GameController controller) {
        Game game = controller.getGame();
        Enemy boss = game.getMap().getBoss();
        game.getPlayer().addBaseAttack(1000);
        approach(game, boss.getX(), boss.getY());
        ActionOutcome hit = controller.executeCoreAction("W");
        controller.completeAnimations();
        check(hit.enemyDefeated && !game.getMap().isStairsSealed(), "Combat defeats the boss and unseals the stairs");
        check(controller.getBackgroundTrack() == BackgroundTrack.AMBIENCE,
                "Boss music stops and ordinary ambience resumes after the fight");
        while (controller.getOverlay() == OverlayMode.REWARD) {
            tap(controller, "ESCAPE");
            controller.completeAnimations();
        }
    }

    private static void approach(Game game, int targetX, int targetY) {
        DungeonMap map = game.getMap();
        for (Direction facing : Direction.values()) {
            int x = targetX - facing.getDx(), y = targetY - facing.getDy();
            if (!map.isSolidForRay(x, y) && !map.isStationAt(x, y) && map.getChestAt(x, y) == null) {
                PlayerTestAccess.relocate(game.getPlayer(), x, y, facing);
                return;
            }
        }
        throw new AssertionError("No adjacent floor tile for target " + targetX + "," + targetY);
    }

    private static void click(GamePanel panel, int x, int y) {
        panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                0, x, y, 1, false, MouseEvent.BUTTON1));
    }

    private static void tap(GameController controller, String key) {
        controller.onKeyPressed(key);
        controller.onKeyReleased(key);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
