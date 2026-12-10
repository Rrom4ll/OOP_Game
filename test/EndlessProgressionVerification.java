package dungeon;

import dungeon.reward.RewardTestAccess;
import dungeon.game.PlayerTestAccess;
import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.EnemyPathfinder;
import dungeon.enemy.GuardBehavior;
import dungeon.enemy.PursuerBehavior;
import dungeon.enemy.RoleBehavior;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.item.Antidote;
import dungeon.item.Armor;
import dungeon.item.Bomb;
import dungeon.item.EquipmentCatalog;
import dungeon.item.Item;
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
import javax.swing.SwingUtilities;

/** New production-policy coverage, separate from focused historical geometry fixtures. */
public final class EndlessProgressionVerification {
    private static int checks;
    private static void check(boolean ok, String message) { checks++; if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) throws Exception {
        floors(); grove(); treant(); groundLoot(); chestHoarding(); backstep(); slots(); tactics(); enemyRoles(); gearAndConsumables(); runContinuity(); commandBots(); uiPreviews();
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
