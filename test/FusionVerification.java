package dungeon;

import dungeon.world.FloorTestAccess;
import dungeon.game.PlayerTestAccess;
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
import dungeon.reward.RewardRarity;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
import dungeon.trade.FusionTable;
import dungeon.world.Direction;
import dungeon.world.DungeonMap;
import dungeon.world.ProceduralDungeonGenerator;
import dungeon.world.RunFloorFactory;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

public final class FusionVerification {
    private static int checks;

    public static void main(String[] args) throws Exception {
        placement();
        recipes();
        consumablePower();
        coreFlow();
        swing(Path.of(args[0]));
        System.out.println("FusionVerification: " + checks + " checks passed.");
    }

    private static void placement() {
        RunFloorFactory factory = new RunFloorFactory(new ProceduralDungeonGenerator());
        int tables = 0;
        int both = 0;
        for (long seed = 0; seed < 180; seed++) {
            DungeonMap floor = factory.createFloor(seed, 4, RewardConfig.DEFAULT);
            FusionTable table = floor.getFusionTable();
            DungeonMap replay = factory.createFloor(seed, 4, RewardConfig.DEFAULT);
            check(java.util.Objects.equals(table, replay.getFusionTable()), "Table spawn and location replay with the seed");
            if (table == null) continue;
            tables++;
            int x = table.x(), y = table.y();
            boolean[][] reachable = FloorTestAccess.reachable(floor, Set.of());
            check(!reachable[y][x], "Table occupies a solid tile");
            check(java.util.Arrays.stream(Direction.values())
                    .anyMatch(direction -> reachable[y + direction.getDy()][x + direction.getDx()]),
                    "An adjacent tile can reach the table before locks");
            check(!floor.isWall(x, y) && !floor.isStairs(x, y) && floor.getDoorAt(x, y) == null
                    && floor.getChestAt(x, y) == null && floor.getFloorItemAt(x, y) == null
                    && floor.getLivingEnemyAt(x, y) == null && !floor.isMerchantAt(x, y),
                    "Table has its own tile away from floor features");
            if (floor.getMerchant() != null) both++;
        }
        check(tables > 32 && tables < 76 && both > 5, "Table rate is near 30% and independent of merchant presence");
        check(factory.createFloor(31, 5, RewardConfig.DEFAULT).getFusionTable() == null, "Boss floor has no table");
    }

    private static void recipes() {
        List<Function<RewardRarity, Item>> types = List.of(
                rarity -> EquipmentCatalog.SPEAR.createItem(rarity, 2),
                rarity -> EquipmentCatalog.PLATE.createItem(rarity, 2),
                Potion::new, ManaPotion::new, Bomb::new, Antidote::new);
        for (var type : types) {
            for (RewardRarity rarity : RewardRarity.values()) {
                Player player = new Player(1, 1, Direction.NORTH);
                Item first = type.apply(rarity);
                Item second = type.apply(rarity);
                player.addItem(first);
                player.addItem(second);
                Item preview = FusionTable.preview(player, first, second);
                if (rarity.isLegendary()) {
                    check(preview == null && PlayerTestAccess.fuseItems(player, first, second) == null
                            && player.getInventory().size() == 2, "Legendary is the cap");
                    continue;
                }
                check(preview != null && preview.getRarity().ordinal() == rarity.ordinal() + 1
                        && preview.getArtId().equals(first.getArtId()), "Each recipe upgrades the same item by one tier");
                check(player.getInventory().size() == 2, "Preview never spends ingredients");
                Item result = PlayerTestAccess.fuseItems(player, first, second);
                check(player.getInventory().equals(List.of(result)) && result.getSummary().equals(preview.getSummary()),
                        "Commit exchanges exactly two inputs for the previewed output");
                check(PlayerTestAccess.fuseItems(player, first, second) == null && player.getInventory().size() == 1,
                        "Consumed references cannot be reused");
            }
        }

        Player player = new Player(1, 1, Direction.NORTH);
        Weapon low = (Weapon) EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.NORMAL, 1);
        Weapon high = (Weapon) EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.NORMAL, 4);
        Item different = EquipmentCatalog.DAGGER.createItem(RewardRarity.NORMAL);
        player.addItem(low);
        player.addItem(high);
        player.addItem(different);
        player.equipWeapon(low);
        check(FusionTable.candidates(player, null).equals(List.of(0, 1))
                && FusionTable.candidates(player, low).equals(List.of(1)), "Equipped gear and its spare are selectable");
        check(PlayerTestAccess.fuseItems(player, low, different) == null && PlayerTestAccess.fuseItems(player, high, high) == null
                && player.getEquippedWeapon() == low, "Invalid pairs preserve equipment");
        Weapon upgraded = (Weapon) PlayerTestAccess.fuseItems(player, high, low);
        check(upgraded.getItemLevel() == 4 && upgraded.getAttackBonus() == 10, "Equipment preserves the higher item level");
        check(player.getEquippedWeapon() == upgraded && !player.getInventory().contains(low),
                "Fusing an equipped second ingredient equips the result and consumes the original");
        check(FusionTable.candidates(player, low).isEmpty(), "Consumed item cannot select a partner");

        Armor armor = (Armor) EquipmentCatalog.LEATHER_ARMOR.createItem(RewardRarity.NORMAL);
        Armor spare = (Armor) EquipmentCatalog.LEATHER_ARMOR.createItem(RewardRarity.NORMAL);
        player.equipArmor(armor);
        player.addItem(spare);
        Item upgradedArmor = PlayerTestAccess.fuseItems(player, armor, spare);
        check(player.getEquippedArmor() == upgradedArmor && !player.getInventory().contains(armor)
                && player.getEquippedWeapon() == upgraded, "Armor upgrade only changes the armor slot");
        Item key = new KeyItem("Copper Key", 'k', "copper", "Copper Door");
        Item anotherKey = new KeyItem("Copper Key", 'k', "copper", "Copper Door");
        player.addItem(key);
        player.addItem(anotherKey);
        check(PlayerTestAccess.fuseItems(player, key, anotherKey) == null && player.getInventory().contains(key), "Keys are excluded");
    }

    private static void consumablePower() {
        Game game = trial();
        Player player = game.getPlayer();
        Potion healing = (Potion) player.getInventory().stream().filter(Potion.class::isInstance).findFirst().orElseThrow();
        Potion other = (Potion) player.getInventory().stream().filter(i -> i instanceof Potion && i != healing)
                .findFirst().orElseThrow();
        Potion preview = (Potion) FusionTable.preview(player, healing, other);
        check(preview.getHealAmount() == 20 && new Potion(RewardRarity.RARE).getHealAmount() == 13,
                "Fused healing potency is separate from standard rarity loot");
        game.handleCommand("F");
        int first = player.getInventory().indexOf(healing) + 1;
        int second = player.getInventory().indexOf(other) + 1;
        game.handleCommand("FUSE " + first + " " + second);
        Potion fused = (Potion) player.getInventory().get(first - 1);
        player.increaseMaxHp(10);
        player.takeDamage(16);
        game.handleCommand("0");
        game.handleCommand("I");
        game.handleCommand(Integer.toString(first));
        check(player.getHp() == 24 && !player.getInventory().contains(fused),
                "Drinking a fused potion restores the previewed 20 HP exactly once");

        Player test = new Player(1, 1, Direction.NORTH);
        test.addItem(preview);
        Potion found = new Potion(RewardRarity.RARE);
        test.addItem(found);
        check(((Potion) FusionTable.preview(test, found, preview)).getHealAmount() == 33,
                "Mixed found and fused bottles sum both strengths");
        test.addItem(new ManaPotion(RewardRarity.NORMAL));
        test.addItem(new ManaPotion(RewardRarity.NORMAL));
        test.addItem(new Bomb());
        check(((ManaPotion) FusionTable.preview(test, test.getInventory().get(2), test.getInventory().get(3)))
                .getManaAmount() == 16, "Two 8 Mana bottles fuse into a 16 Mana bottle");
        test.removeItem(found);
        Bomb secondBomb = new Bomb();
        test.addItem(secondBomb);
        Bomb firstBomb = (Bomb) test.getInventory().get(test.getInventory().indexOf(secondBomb) - 1);
        check(((Bomb) PlayerTestAccess.fuseItems(test, firstBomb, secondBomb)).getDamage() == 20, "Two bombs fuse into a 20-damage bomb");

        Player antidoteUser = new Player(1, 1, Direction.NORTH);
        Antidote a = new Antidote();
        Antidote b = new Antidote();
        antidoteUser.addItem(a);
        antidoteUser.addItem(b);
        Antidote antidote = (Antidote) PlayerTestAccess.fuseItems(antidoteUser, a, b);
        antidoteUser.takeDamage(5);
        antidoteUser.poison(3);
        antidote.useFromInventory(antidoteUser);
        check(antidoteUser.getPoisonTurns() == 0 && antidoteUser.getHp() == 17,
                "Fused Normal antidotes cure poison and grant the Rare healing floor");
    }

    private static void coreFlow() {
        Game game = trial();
        Player player = game.getPlayer();
        int count = player.getInventory().size(), gold = player.getGold();
        game.handleCommand("W");
        check(player.getY() == game.getMap().getFusionTable().y() + 1 && game.getWorldTurn() == 0,
                "Walking into the table leaves the player outside without a turn");
        game.handleCommand("FUSE 1 2");
        check(player.getInventory().size() == count, "Cannot fuse outside the table");
        game.handleCommand("F");
        check(game.getMode() == GameMode.FUSION, "F opens the table when facing it");
        game.handleCommand("FUSE 1 3");
        check(player.getInventory().size() == count, "Different rarity cannot combine");
        game.handleCommand("FUSE 1 2");
        check(player.getInventory().size() == count - 1 && player.getInventory().getFirst().getRarity() == RewardRarity.RARE
                        && player.getEquippedWeapon() == player.getInventory().getFirst(),
                "Matching swords yield one Rare sword and keep it equipped");
        game.handleCommand("FUSE 1 2");
        check(player.getInventory().size() == count - 2 && player.getInventory().getFirst().getRarity() == RewardRarity.EPIC,
                "Two Rare swords yield one Epic sword");
        game.handleCommand("0");
        check(player.getGold() == gold && game.getWorldTurn() == 0 && game.getMode() == GameMode.EXPLORE,
                "Fusion costs neither Gold nor a turn");
        game.handleCommand("D");
        game.handleCommand("F");
        check(game.getMode() == GameMode.EXPLORE, "Table has to be underfoot or directly ahead");
        game.reset();
        check(game.getPlayer().getInventory().size() == count && game.getMap().getFusionTable() != null,
                "Trial resets original ingredients and the table");
    }

    private static void swing(Path out) throws Exception {
        Files.createDirectories(out);
        SwingUtilities.invokeAndWait(() -> {
            try {
                Game game = trial();
                GameController controller = new GameController(game);
                GamePanel panel = new GamePanel(controller);
                save(panel, out.resolve("table.png"));
                controller.dispatchKey("F");
                check(controller.getOverlay() == OverlayMode.FUSION, "F opens the Swing fusion screen");
                int count = game.getPlayer().getInventory().size();
                controller.dispatchKey("ENTER");
                check(controller.getFusionFirst() != null && controller.getFusionPreview().getRarity() == RewardRarity.RARE
                        && game.getPlayer().getInventory().size() == count, "Selecting first item previews before spending");
                save(panel, out.resolve("preview.png"));
                controller.dispatchKey("LEFT");
                check(controller.getFusionFirst() == null && game.getPlayer().getInventory().size() == count,
                        "Changing the first item is free");
                controller.dispatchKey("ESCAPE");
                controller.dispatchKey("I");
                controller.selectInventoryIndex(0);
                save(panel, out.resolve("inventory-pair.png"));
                controller.dispatchKey("F");
                check(controller.getOverlay() == OverlayMode.FUSION && controller.getFusionFirst() == game.getPlayer().getEquippedWeapon(),
                        "Inventory F at the table preselects the equipped ingredient");
                controller.dispatchKey("ENTER");
                check(game.getPlayer().getInventory().size() == count - 1 && controller.getFusionFirst() == null
                                && game.getPlayer().getEquippedWeapon().getRarity() == RewardRarity.RARE,
                        "Confirm fuses one pair, auto-equips the result and clears its selection");
                controller.dispatchKey("ESCAPE");
                check(controller.getOverlay() == OverlayMode.NONE && game.getMode() == GameMode.EXPLORE,
                        "Esc leaves the workbench");
                controller.closeAudio();
            } catch (Exception ex) {
                throw new AssertionError("Could not render the fusion table", ex);
            }
        });
    }

    private static void save(GamePanel panel, Path file) throws Exception {
        panel.setSize(1024, 720);
        BufferedImage image = new BufferedImage(1024, 720, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        panel.paint(graphics);
        graphics.dispose();
        ImageIO.write(image, "png", file.toFile());
    }

    private static Game trial() {
        return ReviewScenarios.createScenario(ReviewScenarios.FUSION_TABLE);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
