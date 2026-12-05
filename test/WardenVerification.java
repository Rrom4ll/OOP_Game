package dungeon;

import dungeon.swing.ActionOutcome;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.SwingMain;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

public final class WardenVerification {
    private static int checks;

    public static void main(String[] args) throws Exception {
        floorAndReset();
        warningAndWallCollision();
        pillars();
        enrage();
        decisiveLastHit();
        render(Path.of(args[0]));
        System.out.println("WardenVerification: " + checks + " checks passed.");
    }

    private static void floorAndReset() {
        RunFloorFactory floors = new RunFloorFactory(new ProceduralDungeonGenerator());
        check(floors.createFloor(42, 4, RewardConfig.DEFAULT).getWarden() == null, "F4 procedural");
        check(floors.createFloor(42, 5, RewardConfig.DEFAULT).getWarden().isAlive(), "F5 boss");
        check(floors.createFloor(42, 6, RewardConfig.DEFAULT).getWarden() == null, "F6 procedural");
        check(floors.createFloor(42, 10, RewardConfig.DEFAULT).getWarden() == null, "Warden is unique to F5");
        Game game = trial();
        check(game.getFloorNumber() == 5 && game.getPlayer().getFloorNumber() == 5, "Trial starts on floor 5");
        DungeonMap map = game.getMap();
        check(map.getWardenArena().getPillarsRemaining() == 4 && map.isStairsSealed(), "Four pillars and sealed stairs");
        game.getPlayer().relocate(8, 2, Direction.NORTH);
        game.handleCommand("W");
        check(game.getWorldTurn() == 0 && game.getPlayer().getY() == 2, "Sealed stairs never step or consume turns");
        map.getWarden().takeDamage(12);
        game.reset();
        check(game.getMap() != map && game.getMap().getWarden().getHp() == 48, "Reset restores fresh boss");
        check(game.getMap().getWardenArena().getPillarsRemaining() == 4 && game.getWorldTurn() == 0, "Reset restores terrain and turn");
    }

    private static void warningAndWallCollision() {
        Game game = trial();
        DungeonMap map = game.getMap();
        Player player = game.getPlayer();
        int hp = player.getHp();
        game.handleCommand("D");
        check(status(game).equals("CHARGE IN 3"), "Full three-turn warning");
        check(map.isChargeWarning(8, 5) && map.isChargeWarning(8, 11), "Lane reaches wall beyond original target");
        check(!map.isChargeWarning(8, 12) && !map.isChargeWarning(9, 9), "Solid and parallel tile excluded");
        game.handleCommand("M");
        check(status(game).equals("CHARGE IN 3"), "Map browsing is free");
        game.handleCommand("M");
        game.handleCommand("W");
        check(status(game).equals("CHARGE IN 2"), "Warning ticks after dodge step");
        turns(game, 1);
        check(status(game).equals("CHARGE IN 1") && map.getWarden().getY() == 4, "Boss still winding up");
        turns(game, 1);
        check(map.getWarden().getY() == 11 && player.getHp() == hp, "Dodging leaves player unharmed; boss crosses arena");
        check(status(game).equals("OPEN TO ATTACK  4") && !map.isChargeWarning(8, 9), "Wall impact opens four turns");

        game = trial();
        game.handleCommand("W");
        turns(game, 2);
        ActionOutcome hit = ActionOutcome.execute(game, "D");
        check(hit.enemyPhaseHadMovement && hit.enemyPhaseHadCombat, "A charge reports motion and damage together");
        check(hit.totalEnemyDamageTaken > 0 && game.getLastTurnEvents().size() == 1, "Charge applies one hit");
    }

    private static void pillars() {
        Game game = trial();
        DungeonMap map = game.getMap();
        Player player = game.getPlayer();
        int hp = player.getHp();
        map.getWarden().setPosition(5, 2);
        player.relocate(5, 10, Direction.NORTH);
        game.handleCommand("D");
        check(map.isChargeWarning(5, 3) && !map.isChargeWarning(5, 9), "Intact pillar clips warning");
        turns(game, 3);
        check(player.getHp() == hp && !map.isPillar(5, 4) && !map.isSolidForRay(5, 4), "Pillar protects once and becomes walkable");
        check(map.isPillar(5, 8) && map.getWarden().getY() == 3, "Charge stops at first pillar only");
        check(game.getLastTurnEvents().getFirst().kind() == EnemyTurnEvent.Kind.WARDEN_PILLAR, "Pillar impact event");
        turns(game, 8);
        check(map.getWardenArena().getPillarsRemaining() == 2 && !map.isPillar(5, 8)
                && player.getHp() == hp, "Next charge crosses broken pillar and stops at second");
        turns(game, 8);
        check(player.getHp() < hp && map.getWarden().getY() == 11, "Broken pillars no longer block");
        game.reset();
        check(game.getMap().isPillar(5, 4) && game.getMap().isPillar(5, 8), "Pillars restored on replay");
    }

    private static void enrage() {
        Game game = trial();
        Enemy boss = game.getMap().getWarden();
        boss.takeDamage(32);
        game.handleCommand("D");
        check(status(game).equals("CHARGE IN 3"), "First enraged pass still fully telegraphed");
        game.handleCommand("W");
        turns(game, 2);
        check(status(game).equals("SECOND CHARGE IN 3"), "Near death marks a second pass");
        check(game.getMap().isChargeWarning(8, 1), "Return lane reaches opposite wall");
        turns(game, 3);
        check(boss.getY() == 1 && status(game).equals("OPEN TO ATTACK  4"), "Recovery follows return pass");
    }

    private static void decisiveLastHit() {
        Game game = trial();
        DungeonMap map = game.getMap();
        Player player = game.getPlayer();
        player.relocate(8, 5, Direction.NORTH);
        game.handleCommand("D");
        turns(game, 2);
        player.relocate(8, 5, Direction.NORTH);
        map.getWarden().takeDamage(47);
        int hp = player.getHp();
        game.handleCommand("W");
        check(!map.isStairsSealed() && !map.isChargeWarning(8, 6), "Kill cancels pending charge and opens exit");
        check(player.getHp() == hp && game.getLastTurnEvents().isEmpty(), "Dead boss cannot hit on final warning turn");
        while (game.getMode() == GameMode.REWARD) {
            RewardOffer offer = game.getActiveRewardOffer();
            for (int i = 0; i < offer.getCardCount(); i++) game.handleCommand("REVEAL " + (i + 1));
            game.handleCommand("SELECT 1");
            game.handleCommand("CONFIRM");
        }
        player.relocate(8, 2, Direction.NORTH);
        game.handleCommand("W");
        check(game.isWon(), "Rehearsal has a complete victory path");
    }

    private static void render(Path out) throws Exception {
        Files.createDirectories(out);
        SwingUtilities.invokeAndWait(() -> {
            try {
                Game game = trial();
                game.handleCommand("W");
                GameController controller = new GameController(game);
                GamePanel panel = new GamePanel(controller);
                panel.setSize(1200, 800);
                capture(panel, out.resolve("warden-heading-into-charge.png"));
                controller.openMap();
                capture(panel, out.resolve("warden-map-warning.png"));
            } catch (Exception ex) {
                throw new AssertionError("Cannot render Warden preview", ex);
            }
        });
    }

    private static void capture(GamePanel panel, Path path) throws Exception {
        BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        panel.paint(graphics);
        graphics.dispose();
        ImageIO.write(image, "png", path.toFile());
    }

    private static Game trial() {
        return SwingMain.createGameFromArgs(new String[]{"--scenario", ReviewScenarios.WARDEN_ARENA});
    }

    private static String status(Game game) {
        DungeonMap map = game.getMap();
        return map.getWardenArena().getStatus(map.getWarden());
    }

    private static void turns(Game game, int count) {
        for (int i = 0; i < count; i++) game.handleCommand("D");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
