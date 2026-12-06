package dungeon;

import dungeon.game.PlayerTestAccess;
import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.item.EquipmentCatalog;
import dungeon.item.Weapon;
import dungeon.review.ReviewScenarios;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardRarity;
import dungeon.swing.ActionOutcome;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.SwingMain;
import dungeon.world.Direction;
import dungeon.world.DungeonMap;
import dungeon.world.ProceduralDungeonGenerator;
import dungeon.world.RunFloorFactory;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

public final class WardenVerification {
    private static int checks;

    public static void main(String[] args) throws Exception {
        floorAndReset();
        warningAndCounter();
        approachesBeforeCharging();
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
        PlayerTestAccess.relocate(game.getPlayer(), 8, 2, Direction.NORTH);
        game.handleCommand("W");
        check(game.getWorldTurn() == 0 && game.getPlayer().getY() == 2, "Sealed stairs never step or consume turns");
        map.getWarden().takeDamage(12);
        game.reset();
        check(game.getMap() != map && game.getMap().getWarden().getHp() == 48, "Reset restores fresh boss");
        check(game.getMap().getWardenArena().getPillarsRemaining() == 4 && game.getWorldTurn() == 0, "Reset restores terrain and turn");
    }

    private static void warningAndCounter() {
        Game game = trial();
        DungeonMap map = game.getMap();
        Player player = game.getPlayer();
        Enemy boss = map.getWarden();
        player.equipWeapon((Weapon) EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.NORMAL));
        int hp = player.getHp();
        game.handleCommand("D");
        check(status(game).equals("CHARGE IN 2"), "Two turns of visual windup");
        check(map.isChargeWarning(8, 5) && map.isChargeWarning(8, 9), "Lane covers five tiles");
        check(!map.isChargeWarning(8, 10) && !map.isChargeWarning(9, 9), "Lane ends at the charge range");
        game.handleCommand("M");
        check(status(game).equals("CHARGE IN 2"), "Map browsing is free");
        game.handleCommand("M");
        game.handleCommand("W");
        check(status(game).equals("CHARGE IN 1") && boss.isWindingUp(), "Visual windup persists after the dodge step");
        game.handleCommand("A");
        check(boss.getY() == 9 && player.getHp() == hp, "A sidestep leaves the Warden next to the player");
        check(status(game).equals("OPEN TO ATTACK  4") && !map.isChargeWarning(8, 9), "A clear lane still opens recovery");
        check(game.getLastTurnEvents().getFirst().kind() == EnemyTurnEvent.Kind.WARDEN_BRAKE, "Stopping at max range is a brake");
        int bossHp = boss.getHp();
        game.handleCommand("A");
        game.handleCommand("W");
        check(boss.getHp() < bossHp && status(game).equals("OPEN TO ATTACK  2"), "Dodge to immediate sword counter by normal commands");

        game = trial();
        game.handleCommand("W");
        turns(game, 1);
        ActionOutcome hit = ActionOutcome.execute(game, "D");
        check(hit.enemyPhaseHadMovement && hit.enemyPhaseHadCombat, "A charge reports motion and damage together");
        check(hit.totalEnemyDamageTaken == 11 - game.getPlayer().getDefense()
                && game.getLastTurnEvents().size() == 1, "Charge deals 11 raw damage mitigated by armor, once");
    }

    private static void approachesBeforeCharging() {
        Game game = trial();
        DungeonMap map = game.getMap();
        PlayerTestAccess.relocate(game.getPlayer(), 8, 10, Direction.NORTH);
        game.handleCommand("D");
        check(map.getWarden().getY() == 5 && !map.isChargeWarning(8, 10), "Warden approaches an aligned player outside range");
        game.handleCommand("D");
        check(status(game).equals("CHARGE IN 2") && map.isChargeWarning(8, 10), "Warden warns once the player is in reach");
    }

    private static void pillars() {
        Game game = trial();
        DungeonMap map = game.getMap();
        Player player = game.getPlayer();
        int hp = player.getHp();
        map.getWarden().setPosition(5, 2);
        PlayerTestAccess.relocate(player, 5, 7, Direction.NORTH);
        game.handleCommand("D");
        check(map.isChargeWarning(5, 3) && !map.isChargeWarning(5, 7), "Intact pillar clips warning");
        turns(game, 2);
        check(player.getHp() == hp && !map.isPillar(5, 4) && !map.isSolidForRay(5, 4), "Pillar protects once and becomes walkable");
        check(map.isPillar(5, 8) && map.getWarden().getY() == 3, "Charge stops at first pillar only");
        check(game.getLastTurnEvents().getFirst().kind() == EnemyTurnEvent.Kind.WARDEN_PILLAR, "Pillar impact event");

        PlayerTestAccess.relocate(player, 5, 6, Direction.NORTH);
        turns(game, 7);
        check(map.getWardenArena().getPillarsRemaining() == 2 && !map.isPillar(5, 8), "The next charge enters the broken tile and breaks the second pillar");
        check(player.getHp() < hp, "A pillar behind the player does not protect them");

        PlayerTestAccess.relocate(player, 5, 10, Direction.NORTH);
        turns(game, 7);
        check(map.getWarden().getY() == 11 && game.getLastTurnEvents().getFirst().kind() == EnemyTurnEvent.Kind.WARDEN_CRASH,
                "Broken pillars stay gone and the arena wall still stops the charge");
        game.reset();
        check(game.getMap().isPillar(5, 4) && game.getMap().isPillar(5, 8), "Pillars restored on replay");
    }

    private static void enrage() {
        Game game = trial();
        Enemy boss = game.getMap().getWarden();
        boss.takeDamage(32);
        game.handleCommand("D");
        check(status(game).equals("CHARGE IN 2"), "First enraged pass still fully telegraphed");
        game.handleCommand("W");
        turns(game, 1);
        check(status(game).equals("SECOND CHARGE IN 2"), "Near death marks a second pass");
        check(game.getMap().isChargeWarning(8, 6) && !game.getMap().isChargeWarning(8, 5), "Return lane is limited to three tiles");
        turns(game, 2);
        check(boss.getY() == 6 && status(game).equals("OPEN TO ATTACK  4"), "Recovery follows the short return pass");
    }

    private static void decisiveLastHit() {
        Game game = trial();
        DungeonMap map = game.getMap();
        Player player = game.getPlayer();
        PlayerTestAccess.relocate(player, 8, 5, Direction.NORTH);
        game.handleCommand("D");
        turns(game, 1);
        PlayerTestAccess.relocate(player, 8, 5, Direction.NORTH);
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
        PlayerTestAccess.relocate(player, 8, 2, Direction.NORTH);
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
                capture(panel, out.resolve("warden-map.png"));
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
