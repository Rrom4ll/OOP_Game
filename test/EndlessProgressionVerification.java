package dungeon;

import dungeon.reward.RewardTestAccess;
import dungeon.game.PlayerTestAccess;
import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.EnemyPathfinder;
import dungeon.enemy.GuardBehavior;
import dungeon.enemy.PursuerBehavior;
import dungeon.enemy.RoleBehavior;
import dungeon.game.AdventurerClass;
import dungeon.game.Game;
import dungeon.game.Mastery;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.item.Antidote;
import dungeon.item.Ammunition;
import dungeon.item.ArcheryWeapon;
import dungeon.item.Firearm;
import dungeon.item.Revolver;
import dungeon.item.SniperRifle;
import dungeon.item.Armor;
import dungeon.item.Bomb;
import dungeon.item.EquipmentCatalog;
import dungeon.item.Item;
import dungeon.item.ItemDefinition;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.review.ReviewScenarios;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardDefinition;
import dungeon.reward.RewardGenerator;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardRarity;
import dungeon.reward.RewardSource;
import dungeon.reward.RiskRewardConfig;
import dungeon.reward.SkillRewardDefinition;
import dungeon.reward.SkillSlotRewardDefinition;
import dungeon.reward.SkillRewardDefinition;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.skill.Skill;
import dungeon.skill.SkillCatalog;
import dungeon.swing.*;
import dungeon.swing.ActionOutcome;
import dungeon.swing.GameController;
import dungeon.swing.menu.ClassSelectionPanel;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.Direction;
import dungeon.world.Door;
import dungeon.world.DungeonGenerationConfig;
import dungeon.world.DungeonBiome;
import dungeon.world.DungeonMap;
import dungeon.world.DungeonSizePreset;
import dungeon.world.FloorPlan;
import dungeon.world.FloorValidator;
import dungeon.world.ProceduralDungeonGenerator;
import dungeon.world.RunFloorFactory;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

/** New production-policy coverage, separate from focused historical geometry fixtures. */
public final class EndlessProgressionVerification {
    private static int checks;
    private static void check(boolean ok, String message) { checks++; if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) throws Exception {
        floors(); grove(); treant(); groundLoot(); ammunitionStacks(); revolverAndDarts(); rifleRange(); archeryRange(); rangedGallery(); tacticalArmor(); classRuns(); classCombat(); classPreviews(); chestHoarding(); backstep(); slots(); tactics(); enemyRoles(); gearAndConsumables(); runContinuity(); commandBots(); uiPreviews();
        System.out.println("EndlessProgressionVerification: " + checks + " checks passed.");
    }
    private static void floors() {
        Set<Integer> widths = new HashSet<>();
        for (int n : new int[]{1,2,3,4,5,6,10,11,30}) for (long seed=0; seed<150; seed++) {
            RunFloorFactory factory = new RunFloorFactory(new ProceduralDungeonGenerator(DungeonGenerationConfig.DEFAULT));
            DungeonMap map = factory.createFloor(seed,n,RewardConfig.DEFAULT);
            FloorPlan plan = FloorPlan.roll(seed,n);
            FloorValidator.requireValid(map,plan);
            check(map.getFloorNumber()==n,"Depth metadata");
            check(map.getDoors().size()<=Math.min(3,n-1),"Lock prefix bound");
            widths.add(map.getWidth());
            if(n==1) check(map.getEnemies().stream().noneMatch(Enemy::isGuard),"No orphan guards on F1");
            if(seed<3) {
                DungeonMap second = factory.createFloor(seed,n,RewardConfig.DEFAULT);
                check(fingerprint(map).equals(fingerprint(second)),"Replay determinism");
                check(map.copyFresh().getFloorNumber()==n,"Copy retains depth");
            }
        }
        check(widths.size()==4,"All progressive sizes present");
        boolean[] counts=new boolean[4];
        for(long seed=0;seed<10000;seed++) counts[FloorPlan.roll(seed,11).lockCount()]=true;
        for(boolean seen:counts)check(seen,"All allowed shorter prefixes possible");
    }
    private static void grove() {
        var factory = new RunFloorFactory(new ProceduralDungeonGenerator());
        var forestNames = Set.of("Bramble Hound", "Bark Sentinel", "Thornspitter", "Bark Gatekeeper", "Elder Bark Sentinel", "Elder Thornspitter");
        var seen = new HashSet<String>();
        for (long seed = 0; seed < 100; seed++) {
            DungeonMap grove = factory.createFloor(seed, 11, RewardConfig.DEFAULT);
            check(grove.getBiome() == DungeonBiome.ROOTBOUND_GROVE, "Floor 11 uses the grove biome");
            DungeonMap copy = grove.copyFresh();
            check(copy.getBiome() == DungeonBiome.ROOTBOUND_GROVE, "Fresh copies retain the grove biome");
            int trunks = 0;
            for (int y = 1; y < grove.getHeight() - 1; y++) for (int x = 1; x < grove.getWidth() - 1; x++) {
                if (!grove.isGroveTrunk(x, y)) continue;
                trunks++;
                check(grove.isWall(x, y) && copy.isGroveTrunk(x, y), "Tree trunks are solid and survive a fresh copy");
                check(!EnemyPathfinder.hasLineOfSight(grove, x - 1, y, x + 1, y), "Tree trunks break line of sight");
                check(grove.getFloorItemAt(x, y) == null && grove.getLivingEnemyAt(x, y) == null
                        && !grove.isStationAt(x, y) && !grove.isStairs(x, y), "Tree trunks leave contents and stairs clear");
                for (Direction direction : Direction.values()) {
                    int nx = x + direction.getDx(), ny = y + direction.getDy();
                    check(!grove.isWall(nx, ny) && grove.getDoorAt(nx, ny) == null, "Tree trunks leave open space on all four sides");
                }
            }
            check(trunks == 5, "Default groves generate five pieces of cover");
            check(grove.getZoneName(grove.getStartX(), grove.getStartY()).equals("ROOTBOUND GROVE"), "The starting zone has a forest label");
            for (Enemy enemy : grove.getEnemies()) {
                check(forestNames.contains(enemy.getName()), "Only forest enemies and forest guardians appear in the grove");
                seen.add(enemy.getName());
            }
        }
        check(seen.equals(forestNames), "Seeded groves show all forest enemies and guardians");
        check(factory.createFloor(42, 12, RewardConfig.DEFAULT).getBiome() == DungeonBiome.ROOTBOUND_GROVE,
                "The next ordinary floor remains in the grove");
        check(factory.createFloor(42, 15, RewardConfig.DEFAULT).isBossArena(), "The forest keeps the boss cadence");
        Game review = ReviewScenarios.createScenario(ReviewScenarios.ROOTBOUND_GROVE);
        check(review.getFloorNumber() == 11 && review.getPlayer().isSkillEquipped(SkillCatalog.PINNING_SHOT)
                && review.getPlayer().isSkillEquipped(SkillCatalog.SHOCKWAVE), "The forest review opens Floor 11 with its test loadout");
        check(review.getMap().getEnemies().stream().map(Enemy::getName).collect(java.util.stream.Collectors.toSet())
                .containsAll(Set.of("Bramble Hound", "Bark Sentinel", "Thornspitter")), "The review seed shows all three regular enemies");
        checkTrunkCollision(review);
        checkRootboundChest(review);
    }

    private static void checkTrunkCollision(Game game) {
        DungeonMap map = game.getMap();
        for (int y = 1; y < map.getHeight() - 1; y++) for (int x = 1; x < map.getWidth() - 1; x++) {
            if (!map.isGroveTrunk(x, y) || map.isStationAt(x - 1, y) || map.getLivingEnemyAt(x - 1, y) != null) continue;
            PlayerTestAccess.relocate(game.getPlayer(), x - 1, y, Direction.EAST);
            game.handleCommand("W");
            check(game.getPlayer().getX() == x - 1 && game.getWorldTurn() == 0, "Walking into a trunk leaves player and turn in place");
            check(game.getLastMessage().contains("tree trunk"), "A trunk reports the obstacle");
            return;
        }
        throw new AssertionError("Forest review had no approachable trunk");
    }
    private static void checkRootboundChest(Game game) {
        DungeonMap map = game.getMap();
        Chest chest = map.getChests().stream().filter(Chest::isRootboundGuarded).findFirst().orElseThrow();
        Enemy guardian = map.getEnemyById(chest.getGuardingEnemyId());
        check(map.getZoneName(chest.getX(), chest.getY()).equals("ROOTBOUND ALCOVE"), "Forest alcove is identified in play");
        check(guardian.isDormant() && map.isChestGuardedByLivingElite(chest), "The optional guardian stays dormant and keeps the chest sealed");
        faceNearby(game, chest.getX(), chest.getY());
        int turn = game.getWorldTurn();
        game.handleCommand("W");
        check(game.getWorldTurn() == turn && chest.isUnopened(), "The sealed chest costs no turn");
        game.getPlayer().addBaseAttack(1000);
        faceNearby(game, guardian.getX(), guardian.getY());
        game.handleCommand("W");
        check(!guardian.isAlive() && !map.isChestGuardedByLivingElite(chest), "Defeating the guardian opens access to the reward");
        while (game.getMode() == GameMode.REWARD) game.handleCommand("DISMISS");
        faceNearby(game, chest.getX(), chest.getY());
        game.handleCommand("W");
        check(chest.getRevealedType() == ChestType.SKILL && game.getActiveRewardOffer() != null,
                "The rootbound chest uses the normal skill chest reward pipeline");
        game.reset();
        check(game.getMap().isChestGuardedByLivingElite(game.getMap().getChests().stream()
                .filter(Chest::isRootboundGuarded).findFirst().orElseThrow()), "Restart restores the rooted chest and guardian");
    }

    private static void faceNearby(Game game, int x, int y) {
        DungeonMap map = game.getMap();
        for (Direction direction : Direction.values()) {
            int px = x - direction.getDx(), py = y - direction.getDy();
            if (map.isSolidForRay(px, py) || map.isStationAt(px, py) || map.getChestAt(px, py) != null
                    || map.getLivingEnemyAt(px, py) != null) continue;
            PlayerTestAccess.relocate(game.getPlayer(), px, py, direction);
            return;
        }
        throw new AssertionError("Cannot approach test target");
    }

    private static void treant() {
        Game game = ReviewScenarios.createScenario(ReviewScenarios.TREANT_ARENA);
        DungeonMap map = game.getMap();
        var arena = map.getTreantArena();
        Enemy boss = map.getBoss();
        Player player = game.getPlayer();
        int hp = player.getHp();
        check(game.getFloorNumber() == 15 && map.isStairsSealed(), "Treant review starts at the sealed Floor 15");
        game.handleCommand("W");
        check(map.isTreantWarning(8, 8) && !map.isTreantWarning(8, 7), "A sweep locks the selected row");
        game.handleCommand("W");
        game.handleCommand("A");
        check(player.getHp() == hp && game.getLastTurnEvents().stream().anyMatch(e -> e.kind() == EnemyTurnEvent.Kind.TREANT_SWEEP),
                "Leaving the row dodges the sweep");
        game.handleCommand("D");
        PlayerTestAccess.relocate(player, 6, 5, Direction.WEST);
        game.handleCommand("D");
        check(map.isTreantWarning(6, 5) && !map.isTreantWarning(6, 3), "A slam marks a cross beside the trunk");
        game.handleCommand("W");
        game.handleCommand("W");
        game.handleCommand("A");
        check(arena.getBarkProtection() == 0 && arena.getStatus().contains("4"), "A slam near a trunk opens four turns to counter");
        PlayerTestAccess.relocate(player, 8, 6, Direction.NORTH);
        game.handleCommand("W");
        check(boss.getMaxHp() - boss.getHp() == player.getAttack(), "An exposed Treant takes full damage");
        player.addBaseAttack(1000);
        game.handleCommand("W");
        check(!map.isStairsSealed() && !map.isTreantWarning(8, 8), "Victory clears hazards and unseals the stairs");
        Game rage = ReviewScenarios.createScenario(ReviewScenarios.TREANT_ARENA);
        rage.getMap().getBoss().takeDamage(75);
        rage.handleCommand("D");
        rage.handleCommand("A");
        rage.handleCommand("W");
        check(rage.getMap().getTreantArena().getStatus().contains("SECOND SWEEP")
                && rage.getMap().isTreantWarning(8, 8) && !rage.getMap().isTreantWarning(9, 8),
                "Low HP starts a separate warned sweep on the perpendicular axis");
        rage.handleCommand("D");
        rage.handleCommand("W");
        check(rage.getPlayer().getHp() == rage.getPlayer().getMaxHp(), "Both sweeps can be dodged normally");
        check(rage.getMap().getTreantArena().getStatus().equals("COUNTER HIT  2"), "Dodging the full double sweep opens a counter");

        Game sweep = ReviewScenarios.createScenario(ReviewScenarios.TREANT_ARENA);
        sweep.handleCommand("W");
        sweep.handleCommand("W");
        sweep.handleCommand("A");
        check(sweep.getMap().getTreantArena().getStatus().equals("COUNTER HIT  2"), "Dodging the sweep opens one full-power counter");
        Enemy sweepBoss = sweep.getMap().getBoss();
        PlayerTestAccess.relocate(sweep.getPlayer(), 8, 6, Direction.NORTH);
        sweep.handleCommand("W");
        check(sweepBoss.getMaxHp() - sweepBoss.getHp() == sweep.getPlayer().getAttack()
                && sweep.getMap().getTreantArena().getBarkProtection() == 8, "The counter spends its opening on one hit");
        sweep.handleCommand("W");
        check(sweepBoss.getMaxHp() - sweepBoss.getHp() == 2 * sweep.getPlayer().getAttack() - 8,
                "The next hit meets the closed bark");
    }

    private static void groundLoot() {
        RunFloorFactory factory = new RunFloorFactory(new ProceduralDungeonGenerator());
        int earlyNonNormal = 0;
        int lateNonNormal = 0;
        int totalLoot = 0;
        for (long seed = 0; seed < 160; seed++) {
            DungeonMap early = factory.createFloor(seed, 2, RewardConfig.DEFAULT, 1);
            DungeonMap late = factory.createFloor(seed, 2, RewardConfig.DEFAULT, 20);
            for (int y = 0; y < early.getHeight(); y++) for (int x = 0; x < early.getWidth(); x++) {
                Item item = early.getFloorItemAt(x, y);
                Item upgraded = late.getFloorItemAt(x, y);
                check((item == null) == (upgraded == null), "Player level changes rarity, not spawn positions");
                if (item == null) continue;
                check(item.getArtId().equals(upgraded.getArtId()), "Player level does not change loot type");
                if (item instanceof KeyItem) {
                    check(upgraded.getRarity() == RewardRarity.NORMAL, "Progression keys are never rolled");
                    continue;
                }
                if (item instanceof Ammunition ammo) {
                    check(upgraded instanceof Ammunition other && ammo.family() == other.family() && ammo.effect() == other.effect(),
                            "Ammo drops are independent of player level and rarity");
                    continue;
                }
                if (item instanceof ManaPotion potion) check(potion.getManaAmount() >= 8, "World uses full-size bottles");
                totalLoot++;
                if (item.getRarity() != RewardRarity.NORMAL) earlyNonNormal++;
                if (upgraded.getRarity() != RewardRarity.NORMAL) lateNonNormal++;
            }
        }
        check(totalLoot > 350 && totalLoot < 535, "F2 keeps roughly 55% of its five optional loot sites");
        check(lateNonNormal > earlyNonNormal + 30, "Ground drop rarity follows entry level");
        for (long seed = 0; seed < 20; seed++) {
            DungeonMap starter = factory.createFloor(seed, 1, RewardConfig.DEFAULT);
            boolean weapon = false, potion = false;
            for (int y = 0; y < starter.getHeight(); y++) for (int x = 0; x < starter.getWidth(); x++) {
                weapon |= starter.getFloorItemAt(x, y) instanceof Weapon;
                potion |= starter.getFloorItemAt(x, y) instanceof Potion;
            }
            check(weapon && potion, "F1 always supplies a weapon and healing bottle");
        }

        Player player = new Player(1, 1, Direction.NORTH);
        player.takeDamage(18);
        Potion healing = new Potion(RewardRarity.EPIC);
        player.addItem(healing);
        healing.useFromInventory(player);
        check(healing.getHealAmount() == 16 && player.getHp() == 18 && !player.getInventory().contains(healing),
                "Epic Healing Potion restores 16 HP and is consumed");
        player.poison(3);
        Antidote antidote = new Antidote(RewardRarity.RARE);
        player.addItem(antidote);
        antidote.useFromInventory(player);
        check(player.getPoisonTurns() == 0 && player.getHp() == 20, "Rare Antidote cures poison and heals 2");
        Game ranged = chamber(List.of(new Enemy("loot_target", 2, 2, "Goblin", 20, 1, 0, 0, GuardBehavior.INSTANCE)));
        ranged.getPlayer().addItem(new Bomb(RewardRarity.EPIC));
        ranged.handleCommand("I");
        ranged.handleCommand("1");
        check(ranged.getMap().getEnemyById("loot_target").getHp() == 6, "Epic Fire Bomb deals its rolled 14 damage");
    }

    private static String fingerprint(DungeonMap m) {
        StringBuilder b=new StringBuilder();
        for(int y=0;y<m.getHeight();y++)for(int x=0;x<m.getWidth();x++)b.append(m.isWall(x,y)?'#':'.');
        for(Enemy e:m.getEnemies())b.append(e.getId()).append(e.getName()).append(e.getMaxHp()).append(e.getX()).append(e.getY());
        return b.toString();
    }
    private static void ammunitionStacks() {
        var family = Ammunition.Family.ROUND;
        var effect = Ammunition.Effect.STANDARD;
        var category = dungeon.game.InventoryPolicy.Category.AMMUNITION;
        Item[][] items = new Item[6][9];
        items[2][2] = new Ammunition(family, effect, 5);
        Game game = chamber(List.of(), items);
        Player player = game.getPlayer();
        player.equipWeapon((Weapon) EquipmentCatalog.REVOLVER.createItem(RewardRarity.NORMAL));
        check(player.addItem(new Ammunition(family, effect, 18)), "The pouch accepts several same-type pieces");
        check(dungeon.game.InventoryPolicy.rows(player).stream().filter(row -> row.category() == category).count() == 1,
                "Identical rounds use one inventory row");
        game.handleCommand("W");
        check(player.getY() == 2 && game.getLastProjectileShot() == null && player.ammoCount(family, effect) == 20
                && game.getMap().getFloorItemAt(2, 2) instanceof Ammunition rest && rest.quantity() == 3,
                "W walks with no target and picks up the part of the bundle that fits");
        int before = game.getWorldTurn();
        game.handleCommand("TAKE");
        check(game.getWorldTurn() == before && game.getMap().getFloorItemAt(2, 2) instanceof Ammunition rest
                && rest.quantity() == 3, "Full pouch leaves the remainder in place without a turn");
        game.handleCommand("R");
        game.handleCommand("R");
        check(player.freeAmmunitionSlots() == 0 && player.ammoCount(family, effect) == 19,
                "Moving a round into the cylinder preserves total pouch use");
        Item spare = player.getInventory().stream().filter(Ammunition.class::isInstance).findFirst().orElseThrow();
        player.removeItem(spare);
        game.handleCommand("TAKE");
        check(player.freeAmmunitionSlots() == 0 && game.getMap().getFloorItemAt(2, 2) instanceof Ammunition rest
                && rest.quantity() == 2, "Enter picks up one spare round and leaves the rest");
        var chance = new RunFloorFactory(new ProceduralDungeonGenerator());
        var amounts = new java.util.HashSet<Integer>();
        for (long seed = 0; seed < 20; seed++) {
            DungeonMap floor = chance.createFloor(seed, 2, RewardConfig.DEFAULT);
            for (int y = 0; y < floor.getHeight(); y++) for (int x = 0; x < floor.getWidth(); x++) {
                if (floor.getFloorItemAt(x, y) instanceof Ammunition ammo) amounts.add(ammo.quantity());
            }
        }
        check(amounts.equals(Set.of(1, 2, 3, 4, 5)), "Seeded ground pickups vary from one to five rounds");
    }

    private static void revolverAndDarts() throws Exception {
        Game game = ReviewScenarios.createScenario(ReviewScenarios.REVOLVER_RANGE);
        Player player = game.getPlayer();
        Revolver gun = (Revolver) player.getEquippedWeapon();
        var ammo = dungeon.game.InventoryPolicy.Category.AMMUNITION;
        check(dungeon.game.InventoryPolicy.usedSlots(player, ammo) == 10 && player.getInventoryCapacity(ammo) == 20,
                "Range begins with ten pieces in the twenty-round pouch");
        ActionOutcome dry = ActionOutcome.execute(game, "W");
        check(dry.projectileShot == null && !dry.worldTurnAdvanced && !game.isGunAlarmActive(), "Empty trigger is harmless");
        game.handleCommand("B");
        check(player.selectedAmmunition(Ammunition.Family.ROUND) == Ammunition.Effect.PIERCING && game.getWorldTurn() == 0,
                "Round selection is free");
        game.handleCommand("R");
        ActionOutcome blocked = ActionOutcome.execute(game, "W");
        check(blocked.projectileShot == null && !blocked.worldTurnAdvanced && gun.loadedCount() == 0,
                "W does not load or fire an open revolver facing a target");
        ActionOutcome loaded = ActionOutcome.execute(game, "R");
        check(loaded.type == ActionOutcome.Type.RELOAD, "R inserts a round while the cylinder is open");
        check(gun.isOpen() && gun.loadedCount() == 1 && game.getWorldTurn() == 2
                && dungeon.game.InventoryPolicy.usedSlots(player, ammo) == 10, "Open and load each pay a turn and preserve total capacity");
        game.handleCommand("W");
        check(game.getWorldTurn() == 2 && gun.loadedCount() == 1, "Open chamber blocks firing after a round is loaded");
        for (Item item : List.copyOf(player.getInventory())) {
            if (item instanceof Ammunition a && a.family() == Ammunition.Family.ROUND) player.removeItem(item);
        }
        int countBeforeShot = dungeon.game.InventoryPolicy.usedSlots(player, ammo);
        game.handleCommand("R");
        game.getMap().getEnemyById("range_left").setPosition(8, 3);
        var distant = game.getMap().getEnemyById("range_far");
        int distance = dungeon.enemy.EnemyPathfinder.manhattan(distant.getX(), distant.getY(), player.getX(), player.getY());
        ActionOutcome shot = ActionOutcome.execute(game, "W");
        var impacts = shot.projectileShot.impacts();
        check(!gun.isOpen() && gun.loadedCount() == 0 && shot.type == ActionOutcome.Type.PROJECTILE
                && game.getWorldTurn() == 4 && dungeon.game.InventoryPolicy.usedSlots(player, ammo) == countBeforeShot - 1,
                "Closing and firing each pay a turn and firing frees one ammo slot");
        check(impacts.size() == 2 && impacts.getFirst().damage() == 9 && impacts.getLast().damage() == 6,
                "Piercing hits two aligned targets with falloff");
        check(game.isGunAlarmActive() && distant.isAlerted(), "A shot wakes an out-of-range guard");
        for (int i = 0; i < 4; i++) game.handleCommand("A");
        check(dungeon.enemy.EnemyPathfinder.manhattan(distant.getX(), distant.getY(), player.getX(), player.getY()) < distance,
                "A distant guard follows the alarm beyond its original leash");
        game.reset();
        check(!game.isGunAlarmActive() && ((Revolver) game.getPlayer().getEquippedWeapon()).loadedCount() == 0,
                "Restart restores the empty testing range");

        Game empty = ReviewScenarios.createScenario(ReviewScenarios.REVOLVER_RANGE);
        Player emptyPlayer = empty.getPlayer();
        for (Item item : List.copyOf(emptyPlayer.getInventory())) {
            if (item instanceof Ammunition round && round.family() == Ammunition.Family.ROUND) emptyPlayer.removeItem(item);
        }
        empty.handleCommand("R");
        empty.handleCommand("W");
        check(empty.getWorldTurn() == 1 && ((Revolver) emptyPlayer.getEquippedWeapon()).isOpen(),
                "W with no cartridges leaves the chamber open and costs no turn");
        empty.handleCommand("R");
        check(empty.getWorldTurn() == 2 && !((Revolver) emptyPlayer.getEquippedWeapon()).isOpen(),
                "R closes an empty chamber");

        Game reach = ReviewScenarios.createScenario(ReviewScenarios.REVOLVER_RANGE);
        for (int i = 0; i < 7; i++) reach.handleCommand("R");
        reach.getMap().getEnemyById("range_front").setPosition(8, 3);
        reach.getMap().getEnemyById("range_rear").setPosition(9, 3);
        var edge = ActionOutcome.execute(reach, "W").projectileShot;
        check(edge.impacts().size() == 1 && edge.impacts().getFirst().x() == 8 && edge.impacts().getFirst().damage() == 9,
                "Normal round deals 9 at exactly six tiles, stopping on the first target");

        Game full = ReviewScenarios.createScenario(ReviewScenarios.REVOLVER_RANGE);
        full.handleCommand("R");
        for (int i = 0; i < 5; i++) {
            full.handleCommand("R");
            if (i < 4) full.handleCommand("B");
        }
        full.handleCommand("R");
        Revolver filled = (Revolver) full.getPlayer().getEquippedWeapon();
        check(filled.loadedRounds().equals(List.of(Ammunition.Effect.values())) && full.getWorldTurn() == 7,
                "Five individually selected rounds require seven reload turns and retain firing order");

        for (Ammunition.Effect effect : Ammunition.Effect.values()) {
            Game darts = ReviewScenarios.createScenario(ReviewScenarios.REVOLVER_RANGE);
            for (int i = 0; i < effect.ordinal(); i++) darts.handleCommand("N");
            ActionOutcome thrown = ActionOutcome.execute(darts, "H");
            Enemy front = darts.getMap().getEnemyById("range_front");
            int targets = switch (effect) {
                case PIERCING -> 2;
                case SCATTER -> 3;
                default -> 1;
            };
            check(thrown.projectileShot.effect() == effect && thrown.projectileShot.impacts().size() == targets
                    && !darts.isGunAlarmActive(), "Dart uses selected effect without gun alarm");
            int ticks = effect == Ammunition.Effect.FIRE ? 2 : effect == Ammunition.Effect.POISON ? 3 : 0;
            int afterThrow = front.getHp();
            for (int i = 0; i < 4; i++) darts.handleCommand("A");
            check(front.getHp() == afterThrow - ticks, "Ammo status ticks on later turns only");
        }

        SwingUtilities.invokeAndWait(() -> {
            try {
                Game practice = ReviewScenarios.createScenario(ReviewScenarios.REVOLVER_RANGE);
                Player tester = practice.getPlayer();
                tester.unlockSkillSlot();
                tester.acquireOrUpgradeSkillFromChest(SkillCatalog.BRACE, RewardRarity.NORMAL, 4);
                tester.acquireOrUpgradeSkillFromChest(SkillCatalog.FIRE_BOLT, RewardRarity.NORMAL, 7);
                GameController controller = new GameController(practice);
                GamePanel panel = new GamePanel(controller);
                panel.setSize(1024, 720);
                Path folder = Files.createDirectories(Path.of("build/revolver-previews"));
                controller.dispatchKey("B");
                controller.dispatchKey("R");
                controller.completeAnimations();
                captureRangedHud(panel, folder.resolve("revolver-reload-empty.png"));
                controller.dispatchKey("R");
                controller.completeAnimations();
                captureRangedHud(panel, folder.resolve("revolver-reload.png"));
                for (int i = 0; i < 4; i++) {
                    controller.dispatchKey("R");
                    controller.completeAnimations();
                }
                captureRangedHud(panel, folder.resolve("revolver-reload-full.png"));
                controller.dispatchKey("R");
                controller.completeAnimations();
                captureRangedHud(panel, folder.resolve("revolver-ready.png"));
                controller.dispatchKey("W");
                check(controller.getAnimator().getPhase() == GameAnimator.Phase.PROJECTILE
                        && controller.getPresentation().gunKick > 0
                        && dungeon.swing.audio.ActionSoundPolicy.cuesFor(controller.getLastOutcome())
                                .contains(dungeon.swing.audio.SoundManager.Cue.REVOLVER),
                        "Swing uses the typed shot animation and gun cue");
                captureRangedHud(panel, folder.resolve("revolver-fire.png"));
                controller.getAnimator().update(0.08, practice);
                var scene = panel.computeSceneViewport(1024, 720);
                check(scene.y + scene.height == 614, "Revolver shares equipment space and leaves only its existing skill row");
                BufferedImage isolated = new BufferedImage(1024, 720, BufferedImage.TYPE_INT_RGB);
                var sceneGraphics = isolated.createGraphics();
                sceneGraphics.setColor(java.awt.Color.MAGENTA);
                sceneGraphics.fillRect(0, 0, 1024, 720);
                new dungeon.swing.render.SceneRenderer().paint(sceneGraphics, scene, practice, controller.getPresentation());
                sceneGraphics.dispose();
                int hudTop = scene.y + scene.height;
                int[] hudPixels = isolated.getRGB(0, hudTop, 1024, 720 - hudTop, null, 0, 1024);
                check(Arrays.stream(hudPixels).allMatch(rgb -> rgb == java.awt.Color.MAGENTA.getRGB()),
                        "ASCII revolver cannot draw into the HUD");
                captureRangedHud(panel, folder.resolve("revolver-range.png"));
                check(controller.getMessageFeed().getActiveToasts().stream().anyMatch(entry -> entry.text.equals("2 hits · 15 damage"))
                        && controller.getMessageFeed().getActiveToasts().stream().noneMatch(entry -> entry.text.contains("Front Guard takes"))
                        && controller.getMessageFeed().getJournalEntries().stream().anyMatch(entry -> entry.text.contains("Front Guard takes")),
                        "Multi-hit toast is compact and the journal preserves individual impacts");
                controller.completeAnimations();
                check(controller.getPresentation().projectile == null, "Projectile animation clears after enemy phase");
                int turn = practice.getWorldTurn();
                check(controller.dispatchKey("1") && practice.getWorldTurn() == turn + 1 && tester.getBracePower() > 0,
                        "Skill shortcut still casts while the Revolver is equipped");
                controller.completeAnimations();
                controller.dispatchKey("W");
                check(controller.getLastOutcome().projectileShot != null, "The next W fires the next loaded round");
                controller.completeAnimations();
                check(controller.getMessageFeed().getJournalEntries().stream()
                        .filter(entry -> entry.text.equals("Gunshot · Enemies are hunting")).count() == 1,
                        "Additional shots do not repeat the floor alarm");

                tester.equipWeapon((Weapon) EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.NORMAL));
                check(practice.isGunAlarmActive() && dungeon.game.InventoryPolicy.usedSlots(tester, ammo) > 0
                        && panel.computeSceneViewport(1024, 720).equals(scene),
                        "Carried ammo and ongoing pursuit do not use an extra row with a melee weapon equipped");
                controller.getMessageFeed().update(5);
                captureRangedHud(panel, folder.resolve("revolver-holstered.png"));
                tester.addItem(new Ammunition(Ammunition.Family.ROUND, Ammunition.Effect.STANDARD, 4));
                controller.dispatchKey("I");
                var inventory = tester.getInventory();
                int standard = java.util.stream.IntStream.range(0, inventory.size()).filter(i ->
                        inventory.get(i) instanceof Ammunition a && a.family() == Ammunition.Family.ROUND
                                && a.effect() == Ammunition.Effect.STANDARD).findFirst().orElseThrow();
                controller.selectInventoryIndex(standard);
                check(controller.getInventoryDisplayOrder().size() < inventory.size(), "Swing lists matching rounds once");
                captureRangedHud(panel, folder.resolve("ammo-stacks.png"));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    private static void rifleRange() throws Exception {
        Game game = SwingMain.createGameFromArgs(new String[]{"--scenario", ReviewScenarios.RIFLE_RANGE});
        Player player = game.getPlayer();
        SniperRifle rifle = (SniperRifle) player.getEquippedWeapon();
        var ammo = dungeon.game.InventoryPolicy.Category.AMMUNITION;
        check(rifle.shotDamage() == 16 && rifle.model().range() == 10 && rifle.model().capacity() == 1,
                "Normal rifle has 16 damage, 10 range and one round");
        check(dungeon.game.InventoryPolicy.usedSlots(player, ammo) == 10, "Rifle range supplies ten rounds");
        game.handleCommand("V");
        check(!game.isGunAlarmActive() && game.getWorldTurn() == 0, "Empty rifle does not alert the floor");
        game.handleCommand("R");
        check(rifle.isOpen() && rifle.loadedCount() == 0 && game.getWorldTurn() == 1, "First R starts reload");
        game.handleCommand("W");
        check(rifle.isOpen() && game.getWorldTurn() == 1, "W does not fire an open rifle");
        game.handleCommand("B");
        game.handleCommand("R");
        check(rifle.isOpen() && rifle.loadedRounds().equals(List.of(Ammunition.Effect.PIERCING))
                && game.getWorldTurn() == 2 && dungeon.game.InventoryPolicy.usedSlots(player, ammo) == 10,
                "Second R loads the newly selected round and keeps the chamber open");
        game.handleCommand("W");
        check(rifle.isOpen() && game.getWorldTurn() == 2 && rifle.loadedCount() == 1, "W preserves the loaded open chamber");
        game.handleCommand("R");
        check(!rifle.isOpen() && game.getWorldTurn() == 3 && rifle.loadedCount() == 1, "Third R closes the full rifle chamber");
        Enemy patrol = game.getMap().getEnemyById("rifle_patrol");
        int patrolX = patrol.getX(), patrolY = patrol.getY();
        var shot = ActionOutcome.execute(game, "W").projectileShot;
        check(shot.impacts().size() == 2 && shot.impacts().getFirst().damage() == 16
                && shot.impacts().getLast().x() == 12 && shot.impacts().getLast().damage() == 10,
                "Piercing rifle round reaches a second target at exactly ten tiles");
        check(rifle.loadedCount() == 0 && game.getWorldTurn() == 4 && game.isGunAlarmActive() && patrol.isAlerted()
                && (patrolX != patrol.getX() || patrolY != patrol.getY())
                && dungeon.game.InventoryPolicy.usedSlots(player, ammo) == 9,
                "Rifle fires one round, returns its slot and provokes the far patrol");
        game.handleCommand("V");
        check(game.getWorldTurn() == 4, "Another rifle shot requires a new reload");

        for (String range : List.of(ReviewScenarios.REVOLVER_RANGE, ReviewScenarios.RIFLE_RANGE)) {
            Game early = ReviewScenarios.createScenario(range);
            var gun = (Firearm) early.getPlayer().getEquippedWeapon();
            early.handleCommand("R");
            var closedEmpty = ActionOutcome.execute(early, "C");
            check(closedEmpty.type == ActionOutcome.Type.RELOAD && !gun.isOpen()
                    && gun.loadedCount() == 0 && early.getWorldTurn() == 2, "C closes either empty chamber");
            early.handleCommand("R");
            early.handleCommand("R");
            var closedLoaded = ActionOutcome.execute(early, "C");
            check(closedLoaded.type == ActionOutcome.Type.RELOAD && !gun.isOpen()
                    && gun.loadedCount() == 1 && early.getWorldTurn() == 5, "C keeps rounds already loaded on either firearm");
        }

        for (Ammunition.Effect effect : Ammunition.Effect.values()) {
            Game trial = ReviewScenarios.createScenario(ReviewScenarios.RIFLE_RANGE);
            for (int i = 0; i < effect.ordinal(); i++) trial.handleCommand("B");
            trial.handleCommand("R");
            trial.handleCommand("R");
            trial.handleCommand("R");
            if (effect == Ammunition.Effect.STANDARD) {
                trial.getMap().getEnemyById("rifle_near").setPosition(15, 4);
                trial.getMap().getEnemyById("rifle_edge").setPosition(13, 4);
                check(ActionOutcome.execute(trial, "V").projectileShot.impacts().isEmpty() && trial.isGunAlarmActive(),
                        "A round stops at range ten and even a miss alerts the floor");
                continue;
            }
            var result = ActionOutcome.execute(trial, "V").projectileShot;
            int hits = effect == Ammunition.Effect.SCATTER ? 3 : effect == Ammunition.Effect.PIERCING ? 2 : 1;
            check(result.effect() == effect && result.impacts().size() == hits, "Rifle uses the shared ammo effects");
            if (effect == Ammunition.Effect.FIRE || effect == Ammunition.Effect.POISON) {
                Enemy target = trial.getMap().getEnemyById("rifle_near");
                int hp = target.getHp();
                for (int i = 0; i < 4; i++) trial.handleCommand("D");
                check(target.getHp() == hp - (effect == Ammunition.Effect.FIRE ? 2 : 3),
                        "Rifle fire and poison apply their normal delayed damage");
            }
        }

        SwingUtilities.invokeAndWait(() -> {
            try {
                Game practice = ReviewScenarios.createScenario(ReviewScenarios.RIFLE_RANGE);
                practice.getPlayer().acquireOrUpgradeSkillFromChest(SkillCatalog.BRACE, RewardRarity.NORMAL, 4);
                GameController controller = new GameController(practice);
                GamePanel panel = new GamePanel(controller);
                panel.setSize(1024, 720);
                Path folder = Files.createDirectories(Path.of("build/rifle-previews"));
                controller.dispatchKey("B");
                controller.dispatchKey("R");
                controller.completeAnimations();
                captureRangedHud(panel, folder.resolve("rifle-reload.png"));
                controller.dispatchKey("R");
                controller.completeAnimations();
                captureRangedHud(panel, folder.resolve("rifle-chamber-loaded.png"));
                check(controller.dispatchKey("C") && controller.getLastOutcome().type == ActionOutcome.Type.RELOAD
                        && !practice.hasOpenFirearm(), "Swing C closes the loaded rifle chamber");
                controller.completeAnimations();
                captureRangedHud(panel, folder.resolve("rifle-ready.png"));
                check(panel.computeSceneViewport(1024, 720).getMaxY() == 614,
                        "Equipped rifle uses the compact equipment summary and existing skill strip");
                controller.dispatchKey("W");
                var fired = controller.getLastOutcome();
                check(controller.getAnimator().getPhase() == GameAnimator.Phase.PROJECTILE
                        && fired.projectileShot.impacts().size() == 2
                        && dungeon.swing.audio.ActionSoundPolicy.cuesFor(fired).contains(dungeon.swing.audio.SoundManager.Cue.RIFLE),
                        "Actual Swing keys play the rifle-specific cue and shot");
                controller.getAnimator().update(0.08, practice);
                captureRangedHud(panel, folder.resolve("rifle-range.png"));
                controller.completeAnimations();
                check(controller.dispatchKey("1") && controller.getLastOutcome().skillActivated,
                        "Skill hotkey coexists with the rifle HUD");
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    private static void archeryRange() throws Exception {
        Game game = SwingMain.createGameFromArgs(new String[]{"--scenario", ReviewScenarios.ARCHERY_RANGE});
        Player player = game.getPlayer();
        ArcheryWeapon bow = (ArcheryWeapon) player.getEquippedWeapon();
        ArcheryWeapon crossbow = findCrossbow(player);
        var ammo = dungeon.game.InventoryPolicy.Category.AMMUNITION;
        check(bow.shotDamage() == 5 && bow.shotRange() == 5 && !bow.requiresReload(),
                "Normal bow fires for 5 damage up to 5 tiles");
        check(crossbow.shotDamage() == 11 && crossbow.shotRange() == 7 && crossbow.requiresReload(),
                "Normal crossbow fires for 11 damage up to 7 tiles");
        check(dungeon.game.InventoryPolicy.usedSlots(player, ammo) == 10, "Archery range supplies ten pieces");

        var first = ActionOutcome.execute(game, "V").projectileShot;
        check(first.family() == Ammunition.Family.ARROW && first.impacts().getFirst().x() == 7
                && first.impacts().getFirst().damage() == 5, "Bow hits on its fifth tile");
        game.handleCommand("B");
        var second = ActionOutcome.execute(game, "V").projectileShot;
        check(game.getWorldTurn() == 2 && second.effect() == Ammunition.Effect.PIERCING
                && player.selectedAmmunition(Ammunition.Family.BOLT) == Ammunition.Effect.STANDARD
                && dungeon.game.InventoryPolicy.usedSlots(player, ammo) == 8,
                "Bow can fire on consecutive turns while bolt selection stays independent");

        player.equipWeapon(crossbow);
        game.handleCommand("V");
        check(game.getWorldTurn() == 2, "An empty crossbow cannot fire");
        game.handleCommand("R");
        game.handleCommand("R");
        check(game.getWorldTurn() == 3 && crossbow.loadedRounds().equals(List.of(Ammunition.Effect.STANDARD))
                && dungeon.game.InventoryPolicy.usedSlots(player, ammo) == 8, "One R readies the crossbow and preserves ammo count");
        player.equipWeapon(bow);
        player.equipWeapon(crossbow);
        game.getMap().getEnemyById("archery_near").setPosition(7, 6);
        var third = ActionOutcome.execute(game, "V").projectileShot;
        check(game.getWorldTurn() == 4 && crossbow.loadedCount() == 0 && third.family() == Ammunition.Family.BOLT
                && third.impacts().getFirst().x() == 9 && third.impacts().getFirst().damage() == 11
                && dungeon.game.InventoryPolicy.usedSlots(player, ammo) == 7, "Crossbow retains its bolt on swap and hits at seven tiles");
        Enemy patrol = game.getMap().getEnemyById("archery_patrol");
        check(!game.isGunAlarmActive() && !patrol.isAlerted() && patrol.getX() == 17 && patrol.getY() == 1,
                "Neither ranged shot alerts the far patrol");

        for (boolean load : new boolean[]{false, true}) {
            for (Ammunition.Effect effect : Ammunition.Effect.values()) {
                Game trial = ReviewScenarios.createScenario(ReviewScenarios.ARCHERY_RANGE);
                if (load) trial.getPlayer().equipWeapon(findCrossbow(trial.getPlayer()));
                for (int i = 0; i < effect.ordinal(); i++) trial.handleCommand("B");
                Enemy target = trial.getMap().getEnemyById("archery_near");
                Enemy edge = trial.getMap().getEnemyById("archery_edge");
                if (effect == Ammunition.Effect.PIERCING && !load) {
                    target.setPosition(6, 4);
                    edge.setPosition(7, 4);
                }
                if (effect == Ammunition.Effect.STANDARD) {
                    target.setPosition(load ? 10 : 8, 4);
                    edge.setPosition(9, 6);
                    trial.getMap().getEnemyById("archery_far").setPosition(11, 4);
                }
                if (load) trial.handleCommand("R");
                var result = ActionOutcome.execute(trial, "V").projectileShot;
                int hits = switch (effect) {
                    case STANDARD -> 0;
                    case PIERCING -> 2;
                    case SCATTER -> 3;
                    default -> 1;
                };
                check(result.effect() == effect && result.impacts().size() == hits && !trial.isGunAlarmActive(),
                        "Both weapons support each ammo effect and miss beyond maximum range");
                if (effect == Ammunition.Effect.FIRE || effect == Ammunition.Effect.POISON) {
                    int hp = target.getHp();
                    for (int i = 0; i < 4; i++) trial.handleCommand("D");
                    check(target.getHp() == hp - (effect == Ammunition.Effect.FIRE ? 2 : 3),
                            "Arrows and bolts both apply delayed burn and poison damage");
                }
            }
        }

        SwingUtilities.invokeAndWait(() -> {
            try {
                Game practice = ReviewScenarios.createScenario(ReviewScenarios.ARCHERY_RANGE);
                practice.getPlayer().acquireOrUpgradeSkillFromChest(SkillCatalog.BRACE, RewardRarity.NORMAL, 4);
                GameController controller = new GameController(practice);
                GamePanel panel = new GamePanel(controller);
                panel.setSize(1024, 720);
                Path folder = Files.createDirectories(Path.of("build/archery-previews"));
                captureRangedHud(panel, folder.resolve("bow.png"));
                check(controller.dispatchKey("W") && dungeon.swing.audio.ActionSoundPolicy.cuesFor(controller.getLastOutcome())
                        .contains(dungeon.swing.audio.SoundManager.Cue.BOW), "Swing W shoots the bow and plays its cue");
                controller.completeAnimations();
                check(controller.dispatchKey("I"), "Inventory opens from the archery range");
                int index = practice.getPlayer().getInventory().indexOf(findCrossbow(practice.getPlayer()));
                controller.selectInventoryIndex(index);
                controller.dispatchKey("ENTER");
                controller.dispatchKey("ESCAPE");
                check(practice.getPlayer().getEquippedWeapon() == findCrossbow(practice.getPlayer())
                        && controller.dispatchKey("R"), "Inventory equips crossbow and Swing R loads it");
                controller.completeAnimations();
                captureRangedHud(panel, folder.resolve("crossbow.png"));
                check(panel.computeSceneViewport(1024, 720).getMaxY() == 614,
                        "Archery uses the compact equipment HUD with the existing skill strip");
                check(controller.dispatchKey("W") && dungeon.swing.audio.ActionSoundPolicy.cuesFor(controller.getLastOutcome())
                        .contains(dungeon.swing.audio.SoundManager.Cue.CROSSBOW), "Swing W shoots the crossbow and plays its cue");
                controller.completeAnimations();
                check(controller.dispatchKey("1") && controller.getLastOutcome().skillActivated,
                        "Skill hotkey remains usable with archery equipped");
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    private static void rangedGallery() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Game game = SwingMain.createGameFromArgs(new String[]{"--scenario", ReviewScenarios.RANGED_GALLERY});
            Player player = game.getPlayer();
            GameController controller = new GameController(game);
            GamePanel panel = new GamePanel(controller);
            panel.setSize(1024, 720);
            var pouch = dungeon.game.InventoryPolicy.Category.AMMUNITION;
            try {
                check(player.getInventory().stream().filter(dungeon.item.RangedWeapon.class::isInstance).count() == 4
                        && player.getInventoryCapacity(pouch) == 20
                        && dungeon.game.InventoryPolicy.usedSlots(player, pouch) == 20,
                        "Gallery supplies every equipped ranged weapon and a full standard pouch");
                for (var family : Ammunition.Family.values()) for (var effect : Ammunition.Effect.values()) {
                    check(player.ammoCount(family, effect) == 1, "Gallery starts with all five effects of each family");
                }
                Path folder = Files.createDirectories(Path.of("build/ranged-gallery-previews"));
                captureRangedHud(panel, folder.resolve("gallery.png"));
                for (ItemDefinition definition : List.of(EquipmentCatalog.REVOLVER, EquipmentCatalog.SNIPER_RIFLE,
                        EquipmentCatalog.SHORT_BOW, EquipmentCatalog.CROSSBOW)) {
                    if (!definition.getId().equals(player.getEquippedWeapon().getArtId())) {
                        check(controller.dispatchKey("I"), "Gallery enters Inventory to swap weapons");
                        Item weapon = player.getInventory().stream()
                                .filter(item -> item.getArtId().equals(definition.getId())).findFirst().orElseThrow();
                        controller.selectInventoryIndex(player.getInventory().indexOf(weapon));
                        check(controller.dispatchKey("ENTER"), "Gallery equips the selected weapon");
                        controller.completeAnimations();
                        check(controller.dispatchKey("ESCAPE") && player.getEquippedWeapon() == weapon,
                                "Gallery returns to the same room with the selected weapon");
                    }
                    var equipped = (dungeon.item.RangedWeapon) player.getEquippedWeapon();
                    if (equipped instanceof Firearm gun) {
                        check(controller.dispatchKey("R"), "Gallery opens each firearm");
                        controller.completeAnimations();
                        check(controller.dispatchKey("R") && gun.isOpen() && gun.loadedCount() == 1,
                                "Gallery loads each firearm while the chamber stays open");
                        controller.completeAnimations();
                        captureRangedHud(panel, folder.resolve(gun.model().hudLabel().toLowerCase(Locale.ROOT) + "-open.png"));
                        check(controller.dispatchKey("C") && !gun.isOpen()
                                && controller.getLastOutcome().type == ActionOutcome.Type.RELOAD,
                                "Gallery C closes either firearm");
                        controller.completeAnimations();
                    } else if (equipped.requiresReload()) {
                        check(controller.dispatchKey("R") && equipped.loadedCount() == 1, "Gallery R loads the crossbow");
                        controller.completeAnimations();
                    }
                    check(controller.dispatchKey("W"), "Gallery W fires each equipped ranged weapon");
                    var shot = controller.getLastOutcome().projectileShot;
                    check(shot != null && shot.family() == equipped.ammoFamily()
                            && shot.impacts().getFirst().x() == 7 && shot.impacts().getFirst().y() == 7,
                            "Every weapon hits the same fixed target across swaps");
                    controller.completeAnimations();
                }
                check(controller.dispatchKey("H") && controller.getLastOutcome().projectileShot.family() == Ammunition.Family.DART,
                        "Gallery throws a dart without changing the equipped weapon");
                controller.completeAnimations();
                check(game.isGunAlarmActive() && game.getMap().getEnemyById("gallery_front").getX() == 7,
                        "Gunfire uses the normal alarm while gallery targets stay at their measured distances");
                check(dungeon.game.InventoryPolicy.usedSlots(player, pouch) == 15, "Five shots free five pouch slots");
                check(controller.dispatchKey("S") && dungeon.game.InventoryPolicy.usedSlots(player, pouch) == 20,
                        "The pile one tile behind the starting line refills the standard pouch");
                controller.completeAnimations();
                game.reset();
                check(game.getMap().getEnemyById("gallery_front").getHp() == 120
                        && game.getPlayer().getEquippedWeapon() instanceof Revolver
                        && dungeon.game.InventoryPolicy.usedSlots(game.getPlayer(), pouch) == 20,
                        "Restart restores gallery targets, weapons and ammo");
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            } finally {
                controller.closeAudio();
            }
        });
    }

    private static ArcheryWeapon findCrossbow(Player player) {
        return player.getInventory().stream().filter(ArcheryWeapon.class::isInstance).map(ArcheryWeapon.class::cast)
                .filter(ArcheryWeapon::requiresReload).findFirst().orElseThrow();
    }

    private static void captureRangedHud(GamePanel panel, Path target) throws java.io.IOException {
        BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        panel.paint(graphics);
        graphics.dispose();
        ImageIO.write(image, "png", target.toFile());
    }

    private static void classRuns() {
        Game baseline = new Game(42);
        check(!SkillCatalog.getAll().contains(SkillCatalog.ARCANE_SPARK), "Class spell is outside the chest skill pool");
        for (AdventurerClass type : AdventurerClass.PLAYABLE) {
            Game game = Game.createClassRun(42, true, type);
            Player p = game.getPlayer();
            check(p.getAdventurerClass() == type && p.getGold() == 10 && p.getWishdomPoints() == 0,
                    "Selected class preserves starting gold and WP");
            check(p.getHp() == type.hp() && p.getMana() == type.mana() && p.getBaseAttack() == type.attack(),
                    "Selected class uses the displayed stats");
            check(p.getEquippedWeapon() != null && p.getEquippedWeapon().getName().equals(type.weapon().getName())
                    && p.getEquippedSkill(0) == type.starterSkill() && p.getInventory().size() == 2,
                    "Equipped starter and spare are installed before first turn");
            DungeonMap map = game.getMap();
            check(fingerprint(map).equals(fingerprint(baseline.getMap())), "Same seed preserves layout and enemy roster");
            for (int y = 0; y < map.getHeight(); y++) {
                for (int x = 0; x < map.getWidth(); x++) {
                    Item actual = map.getFloorItemAt(x, y), expected = baseline.getMap().getFloorItemAt(x, y);
                    check(actual == null ? expected == null : expected != null
                            && actual.getName().equals(expected.getName()) && actual.getRarity() == expected.getRarity()
                            && actual.getSummary().equals(expected.getSummary()), "Same seed preserves ground item rolls");
                }
            }
            check(game.grantExp(220) == 8 && p.getLevel() == 9 && p.getWishdomPoints() == 8,
                    "Batch level-ups still grant normal WP");
            int masteryCount = 0;
            int statusCount = 0;
            while (game.getActiveRewardOffer() != null) {
                RewardOffer offer = game.getActiveRewardOffer();
                game.handleCommand("DISMISS");
                if (offer.getSource() == RewardSource.MASTERY) {
                    masteryCount++;
                    check(game.getActiveRewardOffer() == offer && offer.getCardCount() == 2 && offer.areAllRevealed()
                            && offer.getSourceLevel() == masteryCount * 3, "Mastery is mandatory and visible at 3/6/9");
                    game.handleCommand(masteryCount == 2 ? "2" : "1");
                    game.handleCommand("CONFIRM");
                    check(offer.isClaimed() && game.getActiveRewardOffer() != offer, "Claim advances exactly once");
                } else {
                    check(offer.getSource() == RewardSource.LEVEL_UP, "Normal status reward stays in the queue");
                    statusCount++;
                }
            }
            check(statusCount == 8 && masteryCount == 3 && game.getWorldTurn() == 0
                    && p.getMasteryRank(type.masteries().getFirst()) == 2
                    && p.getMasteryRank(type.masteries().getLast()) == 1, "Mixed ranks persist without spending a turn");
            for (Direction direction : Direction.values()) {
                int x = map.getStairsX() - direction.getDx();
                int y = map.getStairsY() - direction.getDy();
                if (!map.isSolidForRay(x, y) && !map.isStationAt(x, y)
                        && map.getLivingEnemyAt(x, y) == null && map.getChestAt(x, y) == null) {
                    PlayerTestAccess.relocate(p, x, y, direction);
                    game.handleCommand("W");
                    break;
                }
            }
            check(game.getFloorNumber() == 2 && game.getPlayer() == p && p.getAdventurerClass() == type
                    && p.getMasteryRank(type.masteries().getFirst()) == 2, "Class and ranks stay active on descent");
            game.reset();
            check(game.getSeed() == baseline.getSeed() && game.getPlayer().getAdventurerClass() == type
                    && game.getPlayer().getMasteryRank(type.masteries().getFirst()) == 0
                    && game.getPlayer().getEquippedSkill(0) == type.starterSkill(), "Replay keeps class but resets mastery");
        }
    }

    private static void classCombat() {
        Game vanguardRun = Game.createClassRun(42, true, AdventurerClass.VANGUARD);
        Player vanguard = vanguardRun.getPlayer();
        check(vanguard.getMana() == 8 && vanguard.getArmorDefenseBonus() == 2, "Vanguard starts armored");
        vanguard.equipWeapon((Weapon) EquipmentCatalog.STAFF.createItem(RewardRarity.NORMAL));
        vanguard.equipArmor((Armor) EquipmentCatalog.CLOTH.createItem(RewardRarity.NORMAL));
        check(vanguard.getSkillManaCost(SkillCatalog.CLEAVE) == 3 && vanguard.getSkillManaCost(SkillCatalog.BRACE) == 1,
                "Vanguard spell surcharge survives max gear discounts and applies only to damage");
        Enemy target = prepareClassCombatLane(vanguardRun);
        vanguardRun.handleCommand("CAST brace");
        check(vanguard.receiveStrike(8) == 4, "Starter Brace absorbs damage");
        int hp = target.getHp();
        vanguardRun.handleCommand("W");
        check(hp - target.getHp() == vanguard.getAttack() + 2, "Brace turns prevented damage into a counterstrike");

        Game duel = Game.createClassRun(42, true, AdventurerClass.DUELIST);
        Player duelist = duel.getPlayer();
        duelist.equipWeapon((Weapon) EquipmentCatalog.SPEAR.createItem(RewardRarity.NORMAL));
        duelist.equipArmor((Armor) EquipmentCatalog.PLATE.createItem(RewardRarity.EPIC));
        check(duelist.getArmorDefenseBonus() == 3, "Duelist armor drawback applies to upgraded equipment");
        target = prepareClassCombatLane(duel);
        hp = target.getHp();
        duel.handleCommand("S");
        duel.handleCommand("W");
        check(hp - target.getHp() == duelist.getAttack() + 2, "Duelist gains damage after Step Back");

        Game mage = Game.createClassRun(42, true, AdventurerClass.ARCANIST);
        Player arcanist = mage.getPlayer();
        target = prepareClassCombatLane(mage);
        hp = target.getHp();
        mage.handleCommand("CAST arcane_spark");
        check(hp - target.getHp() == 4 && arcanist.getMana() == 13, "Arcanist can cast its class spell from the starter slot");
        mage.handleCommand("W");
        check(arcanist.getMana() == 13, "Arcanist cannot recover Mana with a basic attack");
        arcanist.getInventory().stream().filter(ManaPotion.class::isInstance).findFirst().orElseThrow().useFromInventory(arcanist);
        check(arcanist.getMana() == arcanist.getMaxMana(), "Arcanist can recover Mana with a potion");
        classTechniques();
    }

    private static void classTechniques() {
        Game guard = Game.createClassRun(42, true, AdventurerClass.VANGUARD);
        Player vanguard = guard.getPlayer();
        Enemy target = prepareClassCombatLane(guard);
        guard.handleCommand("G");
        check(guard.getWorldTurn() == 0 && !guard.canUseClassTechnique("G"), "Bash without a Brace block is free");
        guard.handleCommand("CAST brace");
        vanguard.receiveStrike(8);
        int before = guard.getWorldTurn();
        ActionOutcome bash = ActionOutcome.execute(guard, "G");
        check(bash.type == ActionOutcome.Type.COMBAT && bash.enemyDamageDealt == 3
                && target.isRooted(guard.getWorldTurn() + 1) && !vanguard.hasBraceCounter()
                && guard.getWorldTurn() == before + 1,
                "Shield Bash consumes the Brace counter, pays a turn, and pins movement");

        Game duel = Game.createClassRun(42, true, AdventurerClass.DUELIST);
        Player duelist = duel.getPlayer();
        check(duelist.getEquippedWeapon().getTrait() == dungeon.item.WeaponTrait.DAGGER
                && duelist.getInventory().stream().anyMatch(Antidote.class::isInstance), "Duelist no longer starts with reach");
        target = prepareClassCombatLane(duel);
        int x = duelist.getX();
        int y = duelist.getY();
        PlayerTestAccess.relocate(duelist, x, y + 1, Direction.EAST);
        duelist.equipWeapon((Weapon) EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.NORMAL));
        int hp = target.getHp();
        check(duel.canUseClassTechnique("Z"), "Free left tile enables Sidestep");
        ActionOutcome step = ActionOutcome.execute(duel, "Z");
        check(step.type == ActionOutcome.Type.MOVED && duelist.getX() == x && duelist.getY() == y
                && duelist.getDirection() == Direction.EAST && duelist.getMana() == 7 && duel.getWorldTurn() == 1,
                "Left sidestep costs two Mana and one turn, preserving heading");
        duel.handleCommand("W");
        check(hp - target.getHp() == duelist.getAttack() + 2, "Sidestepping prepares the same follow-up as Step Back");
        duelist.equipWeapon((Weapon) EquipmentCatalog.SNIPER_RIFLE.createItem(RewardRarity.NORMAL));
        duel.handleCommand("R");
        int manaBeforeClose = duelist.getMana();
        var closed = ActionOutcome.execute(duel, "C");
        check(closed.type == ActionOutcome.Type.RELOAD && !duel.hasOpenFirearm()
                && duelist.getY() == y && duelist.getMana() == manaBeforeClose,
                "C closes an open gun on Duelist without moving or spending Mana");
        check(duel.canUseClassTechnique("C"), "Duelist can sidestep right again with the gun closed");
        duel.handleCommand("C");
        y = duelist.getY();
        check(y == step.afterY + 1 && duelist.getMana() == manaBeforeClose - 2,
                "C with a closed gun moves right and spends Sidestep Mana");
        duelist.spendMana(duelist.getMana());
        before = duel.getWorldTurn();
        duel.handleCommand("C");
        check(duel.getWorldTurn() == before && duelist.getY() == y, "Unaffordable sidestep cannot move or spend a turn");

        Game focus = Game.createClassRun(42, true, AdventurerClass.ARCANIST);
        Player mage = focus.getPlayer();
        prepareClassCombatLane(focus);
        focus.handleCommand("CAST arcane_spark");
        check(mage.getArcaneFocusProgress() == 1 && !focus.canUseClassTechnique("G"), "One spell hit builds Focus");
        focus.handleCommand("CAST arcane_spark");
        check(focus.canUseClassTechnique("G"), "Second damaging cast unlocks Attune");
        int mana = mage.getMana();
        before = focus.getWorldTurn();
        ActionOutcome attune = ActionOutcome.execute(focus, "G");
        check(mage.getMana() == Math.min(mage.getMaxMana(), mana + 5) && mage.usedArcaneFocus()
                && focus.getWorldTurn() == before + 1 && attune.type == ActionOutcome.Type.SKILL_ACTION,
                "Attune restores Mana and presents its paid enemy turn as a skill action");
        focus.handleCommand("CAST arcane_spark");
        check(mage.usedArcaneFocus() && !focus.canUseClassTechnique("G"), "A spell kill cannot re-earn Focus on the same floor");
        int remainingMana = mage.getMana();
        walkToTestStairs(focus);
        check(focus.getFloorNumber() == 2 && !mage.usedArcaneFocus() && mage.getArcaneFocusProgress() == 0
                && mage.getMana() == remainingMana, "New floor resets Attune charge without refilling Mana");

        Game dragon = Game.createClassRun(dungeon.world.SeedCode.parse("NTV6GLCD"), true, AdventurerClass.ARCANIST);
        for (int floor = 1; floor <= 4; floor++) walkToTestStairs(dragon);
        check(dragon.getMap().getDragon() != null, "Boss Focus fixture reaches Dragon in the seeded run");
        Player caster = dragon.getPlayer();
        caster.spendMana(caster.getMana());
        PlayerTestAccess.relocate(caster, 8, 8, Direction.NORTH);
        dragon.handleCommand("D");
        check(!caster.hasArcaneFocus(), "A boss warning does not grant Focus");
        dragon.handleCommand("S");
        check(dragon.getLastTurnEvents().stream().anyMatch(e -> e.kind() == EnemyTurnEvent.Kind.DRAGON_BREATH && !e.hitPlayer())
                && dragon.canUseClassTechnique("G"), "A missed marked breath unlocks Attune from zero Mana");
        dragon.handleCommand("G");
        check(caster.getMana() == 5 && caster.usedArcaneFocus(), "Boss Attune still uses the one Focus per floor");
    }

    private static void walkToTestStairs(Game game) {
        DungeonMap map = game.getMap();
        for (Direction direction : Direction.values()) {
            int x = map.getStairsX() - direction.getDx();
            int y = map.getStairsY() - direction.getDy();
            if (!openClassCombatTile(map, x, y) || map.getLivingEnemyAt(x, y) != null) continue;
            PlayerTestAccess.relocate(game.getPlayer(), x, y, direction);
            game.handleCommand("W");
            return;
        }
        throw new AssertionError("No accessible tile next to test stairs");
    }

    private static Enemy prepareClassCombatLane(Game game) {
        DungeonMap map = game.getMap();
        Enemy target = map.getEnemies().getFirst();
        for (Enemy enemy : map.getEnemies()) {
            if (enemy != target) enemy.takeDamage(enemy.getHp());
        }
        for (int y = 1; y < map.getHeight() - 1; y++) {
            for (int x = 2; x < map.getWidth() - 2; x++) {
                if (openClassCombatTile(map, x - 1, y) && openClassCombatTile(map, x, y)
                        && openClassCombatTile(map, x + 1, y) && openClassCombatTile(map, x, y + 1)) {
                    target.setPosition(x + 1, y);
                    PlayerTestAccess.relocate(game.getPlayer(), x, y, Direction.EAST);
                    return target;
                }
            }
        }
        throw new AssertionError("No open lane in the test dungeon");
    }

    private static boolean openClassCombatTile(DungeonMap map, int x, int y) {
        return !map.isSolidForRay(x, y) && map.getChestAt(x, y) == null
                && !map.isStationAt(x, y) && !map.isStairs(x, y) && map.getFloorItemAt(x, y) == null;
    }

    private static void classPreviews() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var chosen = new java.util.concurrent.atomic.AtomicReference<Game>();
            var wentBack = new java.util.concurrent.atomic.AtomicBoolean();
            ClassSelectionPanel screen = new ClassSelectionPanel(
                    type -> chosen.set(Game.createClassRun(42, true, type)), () -> wentBack.set(true));
            try {
                writeClassPreview(screen, 1100, 685, "select");
                writeClassPreview(screen, 780, 460, "select-compact");
                for (int i = 0; i < AdventurerClass.PLAYABLE.size(); i++) {
                    screen.getActionMap().get(Integer.toString(i + 1)).actionPerformed(null);
                    screen.getActionMap().get("ENTER").actionPerformed(null);
                    check(chosen.get().getPlayer().getAdventurerClass() == AdventurerClass.PLAYABLE.get(i), "Keyboard starts selected class");
                }
                screen.getActionMap().get("ESCAPE").actionPerformed(null);
                check(wentBack.get(), "Class selector has a keyboard route back to the main menu");
                Game game = chosen.get();
                game.grantExp(25);
                game.handleCommand("DISMISS");
                game.handleCommand("DISMISS");
                GameController controller = new GameController(game);
                GamePanel panel = new GamePanel(controller);
                check(controller.getOverlay() == OverlayMode.REWARD, "Mastery uses the in-run overlay");
                check(controller.dispatchKey("ESCAPE") && controller.getOverlay() == OverlayMode.PAUSE,
                        "Esc can pause during a mandatory mastery");
                controller.dispatchKey("ESCAPE");
                check(controller.getOverlay() == OverlayMode.REWARD, "Resume returns to the same mastery");
                writeClassPreview(panel, 1100, 720, "mastery");
                check(controller.dispatchKey("2") && controller.dispatchKey("ENTER")
                        && game.getPlayer().getMasteryRank(Mastery.CHANNELING) == 1,
                        "Mastery can be selected and confirmed from the keyboard");
                controller.completeAnimations();
                check(game.getPlayer().getSkillManaCost(SkillCatalog.FIRE_BOLT) == 2, "Mastery changes actual skill cost");
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    private static void writeClassPreview(JComponent panel, int width, int height, String name) throws java.io.IOException {
        panel.setSize(width, height);
        panel.doLayout();
        for (var child : panel.getComponents()) {
            if (child instanceof java.awt.Container container) container.doLayout();
        }
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        panel.paint(graphics);
        graphics.dispose();
        Path folder = Files.createDirectories(Path.of("build/class-previews"));
        ImageIO.write(image, "png", folder.resolve(name + ".png").toFile());
    }

    private static void chestHoarding() {
        RewardGenerator g=new RewardGenerator();
        List<RewardDefinition> singleton=List.of(new SkillRewardDefinition(SkillCatalog.SURGE));
        Player low=new Player(1,1,Direction.NORTH), high=new Player(1,1,Direction.NORTH);
        high.gainExp(2000);
        int changes=0;
        for(int seed=0;seed<1000;seed++) {
            RewardSource src=ChestType.SKILL.getRewardSource();
            RewardOffer a=g.generateFromPool(src,0,singleton,low,new Random(seed));
            RewardOffer b=g.generateFromPool(src,0,singleton,high,new Random(seed));
            for(int i=0;i<3;i++) {
                a.revealCard(i);b.revealCard(i);
                if(a.getRevealedCard(i).getRarity()!=b.getRevealedCard(i).getRarity())changes++;
            }
        }
        check(changes>200,"Current level changes chest odds; no floor-entry snapshot");
        Chest c=new Chest("hoard",2,1,ChestType.SKILL);
        check(c.getRolledOffer()==null,"Unopened chest has no offer");
        high.gainExp(100);
        RewardOffer opened=c.open(high,g,new Random(77),RiskRewardConfig.DEFAULT);
        check(opened!=null,"Hoarded chest opens after levelling");
        check(c.getRolledOffer()==opened,"Offer stored once");
        check(c.open(high,g,new Random(99),RiskRewardConfig.DEFAULT)==opened,"Second open returns same offer without reroll");
    }
    private static void backstep() {
        Item[][] items = new Item[6][9];
        items[4][2] = new Potion(RewardRarity.NORMAL);
        Game game = chamber(List.of(), items);
        Player player = game.getPlayer();
        ActionOutcome step = ActionOutcome.execute(game, "S");
        check(step.type == ActionOutcome.Type.MOVED && player.getX() == 2 && player.getY() == 4
                && player.getDirection() == Direction.NORTH && game.getWorldTurn() == 1,
                "Backstep moves rearward without turning and advances one turn");
        check(step.pickedItem instanceof Potion && player.getInventory().contains(step.pickedItem),
                "Backstep reports and collects the potion behind the player");

        ActionOutcome wall = ActionOutcome.execute(game, "S");
        check(wall.type == ActionOutcome.Type.BUMPED_WALL && player.getY() == 4 && game.getWorldTurn() == 1,
                "Backing into a wall keeps the player in place without spending a turn");

        Enemy enemy = new Enemy("rear", 2, 4, "Goblin", 12, 2, 0, 1, GuardBehavior.INSTANCE);
        Game blocked = chamber(List.of(enemy));
        blocked.handleCommand("S");
        check(blocked.getPlayer().getY() == 3 && enemy.getHp() == 12 && blocked.getWorldTurn() == 0,
                "Backstep does not attack a rear enemy");

        PlayerTestAccess.relocate(player, 7, 3, Direction.NORTH);
        game.handleCommand("S");
        check(player.getY() == 3 && game.getWorldTurn() == 1 && game.getMode() == GameMode.EXPLORE,
                "Backstep cannot descend stairs");
    }

    private static Game chamber(List<Enemy> enemies) {
        return chamber(enemies, null);
    }

    private static Game chamber(List<Enemy> enemies, Item[][] items) {
        DungeonMap m=DungeonMap.createScenarioMap(new String[]{"#########","#.......#","#.......#","#.......#","#.......#","#########"},
                2,3,Direction.NORTH,7,4,items,List.of(),enemies,List.of());
        return Game.createTestScenario(31,m,2,3,Direction.NORTH,RewardConfig.DEFAULT,SkillCatalog.DEFAULT_REGISTRY,EnemyAiConfig.DEFAULT);
    }
    private static void learn(Player p,Skill s) { p.acquireOrUpgradeSkillFromChest(s,RewardRarity.NORMAL,s.getAttackBonus()); }
    private static void tacticalArmor() {
        Enemy left = new Enemy("left", 1, 4, "Left Guard", 20, 8, 0, 0, GuardBehavior.INSTANCE);
        Enemy right = new Enemy("right", 3, 4, "Right Guard", 20, 8, 0, 0, GuardBehavior.INSTANCE);
        left.incrementWindup();
        right.incrementWindup();
        Game scout = chamber(List.of(left, right));
        Player light = scout.getPlayer();
        light.equipArmor((Armor) EquipmentCatalog.SCOUT_LEATHERS.createItem(RewardRarity.NORMAL));
        int hp = light.getHp();
        scout.handleCommand("S");
        var hits = scout.getLastTurnEvents().stream().filter(event -> event.hitPlayer())
                .map(EnemyTurnEvent::damageToPlayer).sorted().toList();
        check(hits.equals(List.of(5, 7)) && hp - light.getHp() == 12
                && light.getY() == 4 && scout.getWorldTurn() == 1, "Scout armor cushions only the first hit on a backstep");

        Enemy close = new Enemy("close", 2, 2, "Guard", 20, 8, 0, 0, GuardBehavior.INSTANCE);
        close.incrementWindup();
        Game loading = chamber(List.of(close));
        Player heavy = loading.getPlayer();
        heavy.equipArmor((Armor) EquipmentCatalog.BULWARK_MAIL.createItem(RewardRarity.NORMAL));
        heavy.equipWeapon((Weapon) EquipmentCatalog.CROSSBOW.createItem(RewardRarity.NORMAL));
        heavy.addItem(new Ammunition(Ammunition.Family.BOLT, Ammunition.Effect.STANDARD));
        hp = heavy.getHp();
        loading.handleCommand("R");
        check(hp - heavy.getHp() == 3 && loading.getWorldTurn() == 1, "Bulwark Mail absorbs two damage while loading");
        close.incrementWindup();
        hp = heavy.getHp();
        loading.handleCommand("A");
        check(hp - heavy.getHp() == 5, "Bulwark has no carry-over guard on a following turn");

        Enemy axeGuard = new Enemy("axe_guard", 2, 2, "Guard", 20, 8, 0, 0, GuardBehavior.INSTANCE);
        axeGuard.incrementWindup();
        Game winding = chamber(List.of(axeGuard));
        Player axeman = winding.getPlayer();
        axeman.equipArmor((Armor) EquipmentCatalog.BULWARK_MAIL.createItem(RewardRarity.NORMAL));
        axeman.equipWeapon((Weapon) EquipmentCatalog.AXE.createItem(RewardRarity.NORMAL));
        hp = axeman.getHp();
        winding.handleCommand("W");
        check(hp - axeman.getHp() == 3 && axeGuard.getHp() == 20, "Bulwark protects while raising Heavy Axe");

        Player duelist = Game.createClassRun(31, true, AdventurerClass.DUELIST).getPlayer();
        Armor mail = (Armor) EquipmentCatalog.BULWARK_MAIL.createItem(RewardRarity.NORMAL);
        duelist.equipArmor(mail);
        check(duelist.getArmorDefenseBonus() == 1 && duelist.effectiveArmorDefense(mail.getTrait().protection()) == 1,
                "Duelist halves both armor DEF and temporary guard");
    }

    private static void slots() {
        Game game=chamber(List.of());Player p=game.getPlayer();
        check(p.getSkillCapacity()==1,"Initial one slot");learn(p,SkillCatalog.SURGE);learn(p,SkillCatalog.BRACE);
        check(p.isSkillEquipped(SkillCatalog.SURGE)&&!p.isSkillEquipped(SkillCatalog.BRACE),"Learned separate from equipped");
        int turn=game.getWorldTurn(),wp=p.getWishdomPoints();
        game.handleCommand("CAST brace");check(game.getWorldTurn()==turn,"Unequipped cast free reject");
        game.handleCommand("EQUIPSKILL brace 1");check(p.isSkillEquipped(SkillCatalog.BRACE),"Explicit replacement");
        check(p.hasLearnedSkill(SkillCatalog.SURGE),"Displaced skill retained");
        check(game.getWorldTurn()==turn&&p.getWishdomPoints()==wp,"Safe loadout swap free");
        SkillSlotRewardDefinition def=new SkillSlotRewardDefinition();
        check(!def.isEligible(p,RewardConfig.DEFAULT),"Slot card gated to L3");p.gainExp(25);
        check(def.isEligible(p,RewardConfig.DEFAULT),"Slot card eligible at L3");
        for(int i=0;i<3;i++)RewardTestAccess.apply(def.createCard(RewardRarity.RARE,RewardConfig.DEFAULT), p);
        check(p.getSkillCapacity()==4&&!def.isEligible(p,RewardConfig.DEFAULT),"Four slot cap");
        check(!p.unlockSkillSlot(),"Cap enforced by model");
        game.handleCommand("EQUIPSKILL surge 4");
        check(p.getEquippedSkill(1) == null && p.getEquippedSkill(3) == SkillCatalog.SURGE, "Explicit fourth slot remains fourth with empty gaps");
        game.handleCommand("EQUIPSKILL surge 1");
        check(p.getEquippedSkill(0) == SkillCatalog.SURGE && p.getEquippedSkill(3) == SkillCatalog.BRACE, "Assigned skills swap without duplication");
        Enemy nearby=new Enemy("near",2,2,"Goblin",12,5,5,1,PursuerBehavior.INSTANCE);
        Game threat=chamber(List.of(nearby));learn(threat.getPlayer(),SkillCatalog.SURGE);learn(threat.getPlayer(),SkillCatalog.BRACE);
        threat.handleCommand("EQUIPSKILL brace 1");
        check(threat.getPlayer().getEquippedSkill(0) == SkillCatalog.BRACE && threat.getWorldTurn() == 0, "Rebinding works while threatened");
        int before=p.getSkillPowerHalves(SkillCatalog.BRACE);learn(p,SkillCatalog.BRACE);
        check(p.getSkillPowerHalves(SkillCatalog.BRACE)==before+SkillCatalog.BRACE.getAttackBonus(),"Duplicate half-base exact");
    }
    private static void tactics() {
        Enemy target=new Enemy("target",2,1,"Goblin",12,5,5,1,GuardBehavior.INSTANCE);
        Game game=chamber(List.of(target));Player p=game.getPlayer();learn(p,SkillCatalog.FIRE_BOLT);
        ActionOutcome shot=ActionOutcome.execute(game,"CAST fire_bolt");
        check(target.getHp()==5&&p.getMana()==5&&game.getWorldTurn()==1,"Ranged spell damage/mana/one turn");
        check(shot.combatOccurred&&shot.enemyDamageDealt==7,"Ranged impact typed for animation");
        game.handleCommand("CAST fire_bolt");check(game.getWorldTurn()==1,"Cooldown rejects without turn");
        Game empty=chamber(List.of());learn(empty.getPlayer(),SkillCatalog.FIRE_BOLT);empty.handleCommand("CAST fire_bolt");
        check(empty.getWorldTurn()==0&&empty.getPlayer().getMana()==10,"Empty cast costs nothing");
        Game rooted=chamber(List.of(new Enemy("root",2,1,"Goblin",12,5,5,1,PursuerBehavior.INSTANCE)));
        learn(rooted.getPlayer(),SkillCatalog.FROST_BIND);rooted.handleCommand("CAST frost_bind");
        Enemy root=rooted.getMap().getEnemyById("root");check(root.getY()==1&&root.isRooted(1),"Root prevents movement on cast turn");
        root.rootUntil(100);rooted.getPlayer().setPosition(2,2);
        rooted.handleCommand("A");rooted.handleCommand("D");check(rooted.getPlayer().getHp()<20,"Rooted adjacent enemy still attacks");
        Game braced=chamber(List.of(new Enemy("b",2,2,"Goblin",12,5,5,1,GuardBehavior.INSTANCE)));
        learn(braced.getPlayer(),SkillCatalog.BRACE);braced.handleCommand("CAST brace");braced.handleCommand("A");
        check(braced.getPlayer().getHp()==19&&braced.getPlayer().getBracePower()==0,"Brace next-hit mitigation consumed");
        Enemy drainTarget=new Enemy("drain",2,2,"Goblin",3,1,0,1,GuardBehavior.INSTANCE);
        Game drain=chamber(List.of(drainTarget));drain.getPlayer().takeDamage(8);learn(drain.getPlayer(),SkillCatalog.LIFE_DRAIN);
        drain.handleCommand("CAST life_drain");check(drain.getPlayer().getHp()==13,"Drain heals half actual dealt, no overkill heal");
        Game sweep=chamber(List.of(new Enemy(1,2,"Left",10,1,0),new Enemy(2,2,"Front",10,1,0),new Enemy(3,2,"Right",10,1,0)));
        learn(sweep.getPlayer(),SkillCatalog.CLEAVE);sweep.handleCommand("CAST cleave");
        check(sweep.getMap().getEnemies().stream().allMatch(e->e.getHp()==5),"Cleave front three targets");
        check(sweep.getWorldTurn()==1,"Cleave pays one turn for all targets");

        Enemy pinned = new Enemy("pinned", 2, 1, "Goblin", 12, 1, 0, 1, PursuerBehavior.INSTANCE);
        Game pinning = chamber(List.of(pinned));
        pinning.handleCommand("LEARN pinning_shot");
        check(!pinning.getPlayer().hasLearnedSkill(SkillCatalog.PINNING_SHOT), "Pinning Shot is chest-exclusive");
        learn(pinning.getPlayer(), SkillCatalog.PINNING_SHOT);
        pinning.handleCommand("CAST pinning_shot");
        check(pinned.getHp() == 8 && pinned.getY() == 1 && pinned.isRooted(2) && !pinned.isRooted(3),
                "Pinning Shot damages and roots its target for two turns");
        check(pinning.getWorldTurn() == 1 && pinning.getPlayer().getMana() == 5, "Pinning Shot spends one turn and five Mana");

        Enemy front = new Enemy(2, 2, "Front", 10, 1, 0);
        Enemy back = new Enemy(2, 4, "Back", 10, 1, 0);
        Enemy diagonal = new Enemy(3, 2, "Diagonal", 10, 1, 0);
        Game around = chamber(List.of(front, back, diagonal));
        learn(around.getPlayer(), SkillCatalog.SHOCKWAVE);
        check(around.getSkillTargets(SkillCatalog.SHOCKWAVE).size() == 2, "Shockwave targets front and back, excluding diagonals");
        around.handleCommand("CAST shockwave");
        check(front.getHp() == 5 && back.getHp() == 5 && diagonal.getHp() == 10, "Shockwave damages each adjacent target");
        check(around.getWorldTurn() == 1 && around.getPlayer().getMana() == 4, "Shockwave spends one turn and six Mana");
        groveSkills();
    }

    private static void groveSkills() {
        Enemy quarry = new Enemy("vine", 2, 1, "Bramble Hound", 12, 2, 0, 1, PursuerBehavior.INSTANCE);
        Game pull = chamber(List.of(quarry));
        learn(pull.getPlayer(), SkillCatalog.GRAPPLING_VINE);
        pull.handleCommand("CAST grappling_vine");
        check(quarry.getY() == 2 && quarry.getHp() == 9 && pull.getPlayer().getMana() == 6 && pull.getWorldTurn() == 1,
                "Grappling Vine hits and pulls one tile on one paid turn");
        check(pull.getLastTurnEvents().stream().anyMatch(e -> e.kind() == EnemyTurnEvent.Kind.MOVED && e.fromY() == 1 && e.toY() == 2),
                "Grappling Vine exposes the pull to the animator");
        Game blocked = chamber(List.of(new Enemy("guard", 2, 1, "Guard", 12, 2, 0, 1, GuardBehavior.INSTANCE)));
        learn(blocked.getPlayer(), SkillCatalog.GRAPPLING_VINE);
        blocked.handleCommand("CAST grappling_vine");
        check(blocked.getWorldTurn() == 0 && blocked.getPlayer().getMana() == 10, "Vine rejects stationary enemies without a cost");

        Enemy poisoned = new Enemy("spores", 2, 1, "Bark Gatekeeper", 12, 2, 0, 1, GuardBehavior.INSTANCE);
        Game cloud = chamber(List.of(poisoned));
        learn(cloud.getPlayer(), SkillCatalog.SPORE_CLOUD);
        cloud.handleCommand("CAST spore_cloud");
        check(poisoned.getHp() == 10 && cloud.getMap().isSporeCloud(2, 1) && cloud.getWorldTurn() == 1,
                "Spore Cloud marks tiles and ticks on the cast turn");
        cloud.handleCommand("I");
        cloud.handleCommand("0");
        check(poisoned.getHp() == 10, "Opening menus does not tick spores");
        cloud.handleCommand("A");
        cloud.handleCommand("D");
        check(poisoned.getHp() == 6 && cloud.getMap().getSporeCloud() == null, "The cloud ticks three times and expires");
        check(cloud.getPlayer().getHp() == 20 && cloud.getPlayer().getMana() == 4, "The cloud affects enemies and spends its cost once");

        var vine = new SkillRewardDefinition(SkillCatalog.GRAPPLING_VINE);
        var spore = new SkillRewardDefinition(SkillCatalog.SPORE_CLOUD);
        check(!vine.isEligible(cloud.getPlayer(), RewardConfig.DEFAULT) && !spore.isEligible(cloud.getPlayer(), RewardConfig.DEFAULT),
                "Grove skills stay out of early chests");
        Player grovePlayer = ReviewScenarios.createScenario(ReviewScenarios.ROOTBOUND_GROVE).getPlayer();
        check(vine.isEligible(grovePlayer, RewardConfig.DEFAULT) && spore.isEligible(grovePlayer, RewardConfig.DEFAULT),
                "Grove skills roll from chests at Floor 11");
        Game empty = chamber(List.of());
        learn(empty.getPlayer(), SkillCatalog.SPORE_CLOUD);
        check(dungeon.swing.SkillStatusView.status(empty, SkillCatalog.SPORE_CLOUD).usable(), "Spore Cloud can target empty ground");
    }
    private static void enemyRoles() {
        Enemy archer=new Enemy("a",2,1,"Archer",12,4,5,1,RoleBehavior.ARCHER);
        Game game=chamber(List.of(archer));game.handleCommand("A");check(game.getPlayer().getHp()==20&&archer.isWindingUp(),"Archer telegraphs first");
        game.handleCommand("D");check(game.getPlayer().getHp()==16,"Archer shoots at range after windup");
        Enemy mage=new Enemy("m",2,1,"Mage",12,5,5,1,RoleBehavior.MAGE);
        Game magic=chamber(List.of(mage));magic.handleCommand("D");magic.handleCommand("W");magic.handleCommand("W");
        check(magic.getPlayer().getHp()==20,"Mage marked-tile attack dodged by moving");
        Enemy brute=new Enemy("brute",2,2,"Brute",18,7,5,1,RoleBehavior.BRUTE);
        Game slow=chamber(List.of(brute));slow.handleCommand("A");slow.handleCommand("D");check(slow.getPlayer().getHp()==20,"Brute two-turn warning");
        slow.handleCommand("A");check(slow.getPlayer().getHp()==13,"Brute strikes only after longer windup");
        Enemy venom=new Enemy("v",2,2,"Venom",10,3,5,1,RoleBehavior.VENOM);
        Game poison=chamber(List.of(venom));poison.handleCommand("A");poison.handleCommand("D");
        check(poison.getPlayer().getPoisonTurns()==3,"Venom applies poison");
        int hp=poison.getPlayer().getHp();poison.handleCommand("I");poison.handleCommand("0");check(poison.getPlayer().getHp()==hp,"Menus don't tick poison");
        poison.handleCommand("A");check(poison.getPlayer().getHp()==hp-1,"Poison ticks on paid turn");

        Enemy hound = new Enemy("hound", 5, 3, "Bramble Hound", 11, 5, 7, 1, RoleBehavior.BRAMBLE_HOUND);
        Game hunt = chamber(List.of(hound));
        hunt.handleCommand("A");
        hunt.handleCommand("D");
        check(hound.getX() == 3 && hunt.getPlayer().getHp() == 20, "Bramble Hound pursues on consecutive turns without striking while moving");

        Enemy sentinel = new Enemy("bark", 2, 2, "Bark Sentinel", 20, 7, 9, 1, RoleBehavior.BARK_SENTINEL);
        Game bark = chamber(List.of(sentinel));
        bark.handleCommand("A");
        bark.handleCommand("D");
        check(bark.getPlayer().getHp() == 20, "Bark Sentinel gives two warning turns");
        bark.handleCommand("A");
        check(bark.getPlayer().getHp() == 13, "Bark Sentinel lands its heavy attack after the warning");
        bark.getPlayer().addBaseAttack(4);
        bark.handleCommand("D");
        bark.handleCommand("W");
        check(sentinel.getHp() == 14 && sentinel.getBarkProtection() == 0,
                "Attacking during the windup deals full damage");
        Enemy guarded = new Enemy("guarded_bark", 2, 2, "Bark Sentinel", 20, 7, 9, 1, RoleBehavior.BARK_SENTINEL);
        Game guardedBark = chamber(List.of(guarded));
        guardedBark.getPlayer().addBaseAttack(4);
        guardedBark.handleCommand("W");
        check(guarded.getHp() == 16, "Attacking before the windup loses two damage to bark");

        Game heavy = chamber(List.of(new Enemy("heavy_bark", 2, 2, "Bark Sentinel", 20, 14, 9, 1, RoleBehavior.BARK_SENTINEL)));
        heavy.getPlayer().addBaseDefense(8);
        learn(heavy.getPlayer(), SkillCatalog.BRACE);
        heavy.handleCommand("A");
        heavy.handleCommand("D");
        heavy.handleCommand("CAST brace");
        check(heavy.getPlayer().getHp() == 16 && heavy.getPlayer().getBracePower() == 0,
                "A heavy strike ignores one quarter of DEF and still applies Brace in full");

        Enemy thorn = new Enemy("thorn", 2, 1, "Thornspitter", 10, 4, 8, 1, RoleBehavior.THORNSPITTER);
        Game thicket = chamber(List.of(thorn));
        thicket.handleCommand("A");
        check(thicket.getMap().isThornWarning(2, 3) && !thicket.getMap().isThornWarning(2, 2),
                "Thornspitter previews its actual locked tile");
        thicket.handleCommand("D");
        check(thicket.getMap().isThornWarning(2, 3), "The locked tile stays marked through the windup");
        thicket.handleCommand("A");
        check(!thicket.getMap().isThornWarning(2, 3), "The mark clears when the volley resolves");
        check(thicket.getPlayer().getHp() == 16 && thicket.getPlayer().getPoisonTurns() == 2,
                "Staying on the aimed tile takes thorn damage and poison");
        Game escaped = chamber(List.of(new Enemy("thorn", 2, 1, "Thornspitter", 10, 4, 8, 1, RoleBehavior.THORNSPITTER)));
        escaped.handleCommand("A");
        escaped.handleCommand("D");
        escaped.handleCommand("W");
        check(escaped.getPlayer().getHp() == 20 && escaped.getPlayer().getPoisonTurns() == 0,
                "Moving off a warned tile dodges both thorn damage and poison");
    }
    private static void gearAndConsumables() {
        Player p=new Player(1,1,Direction.NORTH);
        Weapon normal=(Weapon)EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.NORMAL,10);
        Weapon rare=(Weapon)EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.RARE,1);
        check(normal.getAttackBonus()>rare.getAttackBonus(),"Deep Normal useful independently of rarity");
        p.equipWeapon((Weapon)EquipmentCatalog.STAFF.createItem(RewardRarity.NORMAL));p.equipArmor((Armor)EquipmentCatalog.CLOTH.createItem(RewardRarity.NORMAL));
        check(p.getSkillManaCost(SkillCatalog.FIRE_BOLT)==2,"Staff/cloth source modifiers");
        p.equipWeapon(null);p.equipArmor((Armor)EquipmentCatalog.PLATE.createItem(RewardRarity.NORMAL));
        check(p.getSkillManaCost(SkillCatalog.FIRE_BOLT)==7,"Plate mana tradeoff without stat drift");
        p.equipArmor(null);check(p.getSkillManaCost(SkillCatalog.FIRE_BOLT)==5,"Unequip restores exact cost");
        Enemy enemy=new Enemy("spear",2,1,"Goblin",12,1,0,1,GuardBehavior.INSTANCE);
        Game spear=chamber(List.of(enemy));spear.getPlayer().equipWeapon((Weapon)EquipmentCatalog.SPEAR.createItem(RewardRarity.NORMAL));
        ActionOutcome hit=ActionOutcome.execute(spear,"W");check(enemy.getHp()==6&&spear.getPlayer().getY()==3&&hit.combatOccurred,"Spear range and animation");
        Game axe=chamber(List.of(new Enemy("axe",2,2,"Goblin",30,1,0,1,GuardBehavior.INSTANCE)));
        axe.getPlayer().equipWeapon((Weapon)EquipmentCatalog.AXE.createItem(RewardRarity.NORMAL));axe.handleCommand("W");
        check(axe.getMap().getEnemyById("axe").getHp()==30&&axe.getWorldTurn()==1,"Heavy windup pays turn without damage");
        axe.handleCommand("W");check(axe.getMap().getEnemyById("axe").getHp()==20,"Heavy second W strikes");
        Game bomb=chamber(List.of(new Enemy("bomb",2,1,"Goblin",12,1,0,1,GuardBehavior.INSTANCE)));bomb.getPlayer().addItem(new Bomb());bomb.handleCommand("I");bomb.handleCommand("1");
        check(bomb.getMap().getEnemyById("bomb").getHp()==2&&bomb.getWorldTurn()==1&&bomb.getPlayer().getInventory().isEmpty(),"Bomb consumed once in one turn");
        Game cure=chamber(List.of());cure.getPlayer().poison(3);cure.getPlayer().addItem(new Antidote());cure.handleCommand("I");cure.handleCommand("1");
        check(cure.getPlayer().getPoisonTurns()==0&&cure.getWorldTurn()==1,"Antidote cures and costs one turn");
    }
    private static void uiPreviews() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            try {
                Path out=Path.of("build/endless-previews");Files.createDirectories(out);
                Game game=ReviewScenarios.createScenario(ReviewScenarios.TACTICAL_LOADOUT);
                GameController ctrl=new GameController(game);GamePanel panel=new GamePanel(ctrl);
                ctrl.openSkills();ctrl.selectSkill("frost_bind");
                int mana=game.getPlayer().getMana(),turn=game.getWorldTurn();
                for(int[] size:new int[][]{{1024,720},{1440,900},{1920,1080}}) {
                    panel.setSize(size[0],size[1]);panel.doLayout();
                    BufferedImage img=new BufferedImage(size[0],size[1],BufferedImage.TYPE_INT_RGB);var g=img.createGraphics();panel.paint(g);g.dispose();
                    ImageIO.write(img,"png",out.resolve("skills-"+size[0]+".png").toFile());
                }
                ctrl.equipSelectedSkill(0);
                check(game.getPlayer().isSkillEquipped(SkillCatalog.FROST_BIND),"GUI selected skill replacement");
                check(game.getPlayer().hasLearnedSkill(SkillCatalog.SURGE),"GUI replacement retains Surge");
                check(mana==game.getPlayer().getMana()&&turn==game.getWorldTurn(),"GUI loadout and rendering free");
                ctrl.closeOverlay();
                for(RoleBehavior role:RoleBehavior.values()) {
                    Enemy e=new Enemy("art",2,1,role==RoleBehavior.VENOM?"Venom Crawler":role.getRoleName(),18,4,0,1,role);
                    Game view=chamber(List.of(e));GamePanel scene=new GamePanel(new GameController(view));scene.setSize(1440,900);
                    BufferedImage img=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);var g=img.createGraphics();scene.paint(g);g.dispose();
                    ImageIO.write(img,"png",out.resolve("role-"+role.name().toLowerCase(java.util.Locale.ROOT)+".png").toFile());
                }
                // Actual GUI spell closes the sheet and starts typed impact feedback.
                Game spell=chamber(List.of(new Enemy("spell",2,1,"Goblin",12,1,0,1,GuardBehavior.INSTANCE)));
                learn(spell.getPlayer(),SkillCatalog.FIRE_BOLT);GameController casting=new GameController(spell);new GamePanel(casting);
                casting.openSkills();casting.selectSkill("fire_bolt");casting.activateSelectedSkill();
                check(casting.getOverlay()==OverlayMode.NONE&&casting.getAnimator().isAnimating(),"GUI spell shows scene impact");
                casting.completeAnimations();check(spell.getMap().getEnemyById("spell").getHp()==5,"Animation doesn't apply second damage");
            }catch(Exception e){throw new RuntimeException(e);}
        });
    }
    /** Structural stress bot: deliberate test stats isolate navigation from build balance. */
    private static void commandBots() {
        for (DungeonSizePreset size : new DungeonSizePreset[]{null,DungeonSizePreset.SMALL,DungeonSizePreset.MEDIUM,DungeonSizePreset.LARGE}) {
            Game game=Game.createSeededRun(1357,DungeonGenerationConfig.forSizePreset(size),true);
            Player p=game.getPlayer();p.addBaseAttack(1000);p.addBaseDefense(1000);p.increaseMaxHp(10000);p.heal(10000);
            int commands=0;
            while(game.getFloorNumber()<11&&p.isAlive()&&commands++<15000) {
                if(game.getInventoryDecision()!=null) { game.handleCommand("DECLINE");continue; }
                if(game.getMode()==GameMode.REWARD) {
                    RewardOffer offer=game.getActiveRewardOffer();
                    for(int i=0;i<offer.getCardCount();i++)game.handleCommand("REVEAL "+(i+1));
                    game.handleCommand("SELECT 1");game.handleCommand("CONFIRM");continue;
                }
                Direction step=botStep(game);
                check(step!=null,"Bot route available at floor "+game.getFloorNumber());
                if(p.getDirection()==step)game.handleCommand("W");
                else game.handleCommand(p.getDirection().turnLeft()==step?"A":"D");
            }
            check(game.getFloorNumber()==11,"Ten-floor engine command bot "+size+" commands="+commands);
            check(game.getPlayer()==p,"Bot keeps same player for ten floors");
        }
    }
    private static Direction botStep(Game game) {
        DungeonMap m=game.getMap();Player p=game.getPlayer();
        Enemy boss = m.isStairsSealed() ? m.getBoss() : null;
        boolean[][] seen=new boolean[m.getHeight()][m.getWidth()];ArrayDeque<int[]> q=new ArrayDeque<>();
        q.add(new int[]{p.getX(),p.getY(),-1});seen[p.getY()][p.getX()]=true;
        while(!q.isEmpty()) {
            int[] at=q.removeFirst();
            boolean goal = boss != null ? at[0] == boss.getX() && at[1] == boss.getY()
                    : m.isStairs(at[0],at[1]) || m.getFloorItemAt(at[0],at[1]) instanceof KeyItem;
            if (at[2] >= 0 && goal) return Direction.values()[at[2]];
            for(Direction d:Direction.values()) {
                int x=at[0]+d.getDx(),y=at[1]+d.getDy();
                if(!m.inBounds(x,y)||seen[y][x]||m.isWall(x,y)||m.isStationAt(x,y)||m.getChestAt(x,y)!=null)continue;
                Door door=m.getDoorAt(x,y);if(door!=null&&!door.isOpen()&&p.findKey(door.getRequiredKeyType())==null)continue;
                seen[y][x]=true;q.add(new int[]{x,y,at[2]<0?d.ordinal():at[2]});
            }
        }
        return null;
    }
    private static void runContinuity() throws Exception {
        Game game=new Game(42);Player same=game.getPlayer();
        same.takeDamage(3);same.spendMana(2);same.addBaseAttack(1000);same.addBaseDefense(1000);
        learn(same,SkillCatalog.SURGE);same.unlockSkillSlot();
        same.addItem(new Potion("Kept potion",'!',10));
        same.activateSkill(SkillCatalog.SURGE);
        for(int floor=1;floor<=10;floor++) {
            check(game.getFloorNumber()==floor,"Expected floor");
            DungeonMap before=game.getMap();
            Enemy boss = before.getBoss();
            if (boss != null) boss.takeDamage(boss.getMaxHp());
            int hp=same.getHp(),mana=same.getMana(),turn=game.getWorldTurn();
            // Isolate stair transition; combat/path coverage is handled separately by the command bot.
            Direction entrance=null;
            for(Direction d:Direction.values())if(!before.isWall(before.getStairsX()-d.getDx(),before.getStairsY()-d.getDy())
                    &&!before.isStationAt(before.getStairsX()-d.getDx(),before.getStairsY()-d.getDy())
                    &&before.getChestAt(before.getStairsX()-d.getDx(),before.getStairsY()-d.getDy())==null){entrance=d;break;}
            check(entrance!=null,"Stairs accessible");
            PlayerTestAccess.relocate(same, before.getStairsX()-entrance.getDx(),before.getStairsY()-entrance.getDy(),entrance);
            same.addItem(new KeyItem("Old key",'k',"copper","Old floor key"));
            ActionOutcome outcome=ActionOutcome.execute(game,"W");
            check(outcome.type==ActionOutcome.Type.FLOOR_DESCENDED,"Typed descent event");
            check(game.getPlayer()==same&&game.getMap()!=before,"Same player, fresh world");
            check(same.getHp()==hp&&same.getMana()==mana,"No descent heal or refill");
            check(game.getWorldTurn()==turn+1&&game.getLastTurnEvents().isEmpty(),"One stair turn; no old/new enemy attack");
            check(same.findKey("copper")==null&&same.getInventory().size()==1,"Only floor keys cleared");
            check(same.getSkillCapacity()==2&&same.hasLearnedSkill(SkillCatalog.SURGE)&&same.getPendingAttackBonus()==5,"Loadout/upgrades/buff persist");
        }
        SwingUtilities.invokeAndWait(()->{
            try {
                GamePanel panel=new GamePanel(new GameController(game));panel.setSize(1440,900);
                BufferedImage image=new BufferedImage(1440,900,BufferedImage.TYPE_INT_RGB);var g=image.createGraphics();panel.paint(g);g.dispose();
                Files.createDirectories(Path.of("build/endless-previews"));ImageIO.write(image,"png",Path.of("build/endless-previews/floor11.png").toFile());
            }catch(Exception e){throw new RuntimeException(e);}
        });
        same.takeDamage(same.getHp());game.handleCommand("A");check(game.isGameOver(),"Death ends endless run");game.handleCommand("R");
        check(game.getFloorNumber()==1&&game.getPlayer()!=same&&game.getPlayer().getSkillCapacity()==1&&game.getPlayer().getLearnedSkills().isEmpty(),"Restart clears all run progress");
    }
}
