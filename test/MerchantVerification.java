package dungeon;

import dungeon.world.FloorTestAccess;
import dungeon.game.PlayerTestAccess;
import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.InventoryPolicy;
import dungeon.game.Player;
import dungeon.item.Ammunition;
import dungeon.item.EquipmentCatalog;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.Potion;
import dungeon.review.ReviewScenarios;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardRarity;
import dungeon.skill.SkillCatalog;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
import dungeon.trade.Merchant;
import dungeon.world.Direction;
import dungeon.world.DungeonMap;
import dungeon.world.ProceduralDungeonGenerator;
import dungeon.world.RunFloorFactory;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

public final class MerchantVerification {
    private static int checks;

    public static void main(String[] args) throws Exception {
        placementAndStock();
        narrowPassage();
        tradeAndReopen();
        ammunitionBundle();
        economy();
        swing(Path.of(args[0]));
        System.out.println("MerchantVerification: " + checks + " checks passed.");
    }

    private static void placementAndStock() {
        RunFloorFactory floors = new RunFloorFactory(new ProceduralDungeonGenerator());
        int found = 0;
        for (long seed = 0; seed < 180; seed++) {
            DungeonMap a = floors.createFloor(seed, 4, RewardConfig.DEFAULT, 7);
            DungeonMap b = floors.createFloor(seed, 4, RewardConfig.DEFAULT, 7);
            Merchant stall = a.getMerchant();
            Merchant replay = b.getMerchant();
            check((stall == null) == (replay == null), "Merchant presence replays from the seed");
            if (stall == null) continue;
            found++;
            int x = stall.getX(), y = stall.getY();
            boolean[][] reachable = FloorTestAccess.reachable(a, Set.of());
            check(!reachable[y][x], "Merchant is a solid tile");
            check(java.util.Arrays.stream(Direction.values())
                    .anyMatch(direction -> reachable[y + direction.getDy()][x + direction.getDx()]),
                    "An adjacent tile can reach the merchant before a lock");
            check(!a.isWall(x, y) && !a.isStairs(x, y) && a.getDoorAt(x, y) == null
                    && a.getChestAt(x, y) == null && a.getFloorItemAt(x, y) == null
                    && a.getLivingEnemyAt(x, y) == null, "Merchant leaves essential tiles free");
            check(x == replay.getX() && y == replay.getY() && stock(stall).equals(stock(replay)),
                    "Seed and level replay placement and stock");
            var categories = stall.getOffers().stream().map(o -> InventoryPolicy.category(o.item())).distinct().toList();
            check(stall.getOffers().size() == 9 && categories.size() == 5 && categories.contains(InventoryPolicy.Category.ACCESSORY) && !categories.contains(InventoryPolicy.Category.KEY),
                    "The shop opens with weapons, armor, consumables and ammunition");
            Merchant.Offer bundle = stall.getOffers().getLast();
            check(bundle.item() instanceof Ammunition ammo && (ammo.family() == Ammunition.Family.ARROW
                    || ammo.family() == Ammunition.Family.BOLT) && bundle.quantity() >= 2 && bundle.quantity() <= 3
                    && bundle.price() == bundle.quantity() * Merchant.buyPrice(bundle.item()),
                    "The shop has one fixed two- or three-piece arrow or bolt bundle");
        }
        check(found > 30 && found < 75, "Merchant appears on roughly thirty percent of ordinary floors");
        check(floors.createFloor(18, 5, RewardConfig.DEFAULT).getMerchant() == null, "No stall in a boss room");
        for (var definition : EquipmentCatalog.getAll()) {
            int previous = 0;
            for (RewardRarity rarity : RewardRarity.values()) {
                Item item = definition.createItem(rarity, 1);
                int price = Merchant.buyPrice(item);
                check(price > previous && Merchant.sellPrice(item) < price, "Higher rarity costs more within one item type");
                previous = price;
            }
        }
        check(Merchant.buyPrice(new Potion(RewardRarity.EPIC)) > Merchant.buyPrice(new Potion(RewardRarity.RARE)),
                "Consumable rarity also affects price");
    }

    private static void ammunitionBundle() {
        Game game = trial();
        Merchant shop = game.getMap().getMerchant();
        Player player = game.getPlayer();
        int index = shop.getOffers().size() - 1;
        var bundle = shop.getOffers().get(index);
        var type = (Ammunition) bundle.item();
        int bank = player.getGold();
        var bolt = new Ammunition(Ammunition.Family.BOLT, Ammunition.Effect.STANDARD);
        for (int i = 0; i < 17; i++) {
            player.addItem(i == 0 ? bolt : new Ammunition(Ammunition.Family.BOLT, Ammunition.Effect.STANDARD));
        }
        var crossbow = (dungeon.item.ArcheryWeapon) EquipmentCatalog.CROSSBOW.createItem(RewardRarity.NORMAL);
        crossbow.loadBolt(Ammunition.Effect.STANDARD);
        player.addItem(crossbow);
        game.handleCommand("T");
        game.handleCommand("BUY " + (index + 1));
        check(!shop.isSold(index) && player.getGold() == bank && player.ammoCount(type.family(), type.effect()) == 0,
                "An insufficient pouch rejects the whole bundle and counts loaded bolts");
        player.removeItem(bolt);
        game.handleCommand("BUY " + (index + 1));
        check(shop.isSold(index) && player.getGold() == bank - bundle.price()
                && player.ammoCount(type.family(), type.effect()) == 3,
                "Buying the bundle adds three individual shots and pays once");
        game.handleCommand("0");
        game.handleCommand("T");
        game.handleCommand("BUY " + (index + 1));
        check(shop.isSold(index) && player.getGold() == bank - bundle.price(), "Reopening the stall does not restock ammo");
        check(shop.copyFresh().getOffers().get(index).quantity() == 3, "Fresh scenario preserves bundle size");
    }

    private static void narrowPassage() {
        String[] rows = {"#########", "#.......#", "#########"};
        DungeonMap map = DungeonMap.createScenarioMap(rows, 1, 1, Direction.EAST, 7, 1,
                null, List.of(), List.of(), List.of());
        check(map.pickStationTile(new java.util.Random(12)) == null,
                "A one-tile corridor stays clear even when a station rolls");
    }

    private static List<String> stock(Merchant stall) {
        return stall.getOffers().stream()
                .map(o -> o.item().getName() + "/" + o.item().getRarity() + "/" + o.price() + "/" + o.quantity()).toList();
    }

    private static void tradeAndReopen() {
        Game game = trial();
        Player player = game.getPlayer();
        Merchant merchant = game.getMap().getMerchant();
        List<String> original = stock(merchant);
        int gold = player.getGold(), turn = game.getWorldTurn();
        game.handleCommand("W");
        check(player.getY() == merchant.getY() + 1 && game.getWorldTurn() == turn,
                "Walking into the merchant leaves the player outside without a turn");
        game.handleCommand("BUY 1");
        check(player.getGold() == gold, "Trade commands require an open shop");
        game.handleCommand("T");
        check(game.getMode() == GameMode.TRADE, "T talks to the adjacent stall");
        Item bought = merchant.getOffers().getFirst().item();
        game.handleCommand("BUY 1");
        int balance = gold - merchant.getOffers().getFirst().price();
        check(merchant.isSold(0) && player.getInventory().contains(bought) && player.getGold() == balance,
                "Purchase delivers one item and charges once");
        int items = player.getInventory().size();
        game.handleCommand("BUY 1");
        game.handleCommand("BUY 6");
        check(player.getGold() == balance && player.getInventory().size() == items && !merchant.isSold(5),
                "Sold stock and unaffordable stock leave inventory and balance alone");
        game.handleCommand("SELL 1");
        check(player.getGold() == balance && player.getEquippedWeapon() != null, "Equipped item cannot be sold");
        player.addItem(new KeyItem("Iron Key", 'k', "iron", "Iron Door"));
        game.handleCommand("SELL " + player.getInventory().size());
        check(player.getGold() == balance && player.findKey("iron") != null, "Progression key cannot be sold");
        Item spare = player.getInventory().get(1);
        game.handleCommand("SELL 2");
        balance += Merchant.sellPrice(spare);
        check(player.getGold() == balance && !player.getInventory().contains(spare), "Sell removes one spare at quoted price");

        player.addGold(100);
        player.addItem(EquipmentCatalog.SPEAR.createItem(RewardRarity.NORMAL));
        int fullGold = player.getGold();
        game.handleCommand("BUY 2");
        check(player.getGold() == fullGold && !merchant.isSold(1) && game.getLastMessage().contains("full"),
                "A full bag does not debit Gold or clear stock");
        check(game.getWorldTurn() == turn, "Trade and rejected offers do not advance the world");

        game.handleCommand("0");
        game.handleCommand("D");
        game.handleCommand("W");
        game.handleCommand("T");
        check(game.getMode() == GameMode.EXPLORE, "Cannot shop from across the room");
        game.handleCommand("D");
        game.handleCommand("D");
        game.handleCommand("W");
        game.handleCommand("D");
        game.handleCommand("T");
        check(game.getMode() == GameMode.TRADE && merchant.isSold(0) && stock(merchant).equals(original),
                "Leaving and returning preserve offers, sale state and prices");
        game.reset();
        check(game.getMap().getMerchant() != merchant && !game.getMap().getMerchant().isSold(0)
                && game.getPlayer().getGold() == gold, "New run restores scenario stock and initial Gold");

        Game other = trial();
        other.handleCommand("T");
        other.handleCommand("BUY 4");
        other.handleCommand("BUY 5");
        check(other.getMap().getMerchant().isSold(3) && other.getMap().getMerchant().isSold(4),
                "Armor and consumables use the same transaction");
    }

    private static void economy() {
        String[] rows = {"#######", "#.....#", "#.....#", "#.....#", "#######"};
        Enemy goblin = new Enemy(3, 1, "Goblin", 2, 1, 0);
        DungeonMap map = DungeonMap.createScenarioMap(rows, 3, 2, Direction.NORTH, 5, 3,
                null, List.of(), List.of(goblin), List.of());
        map.setMerchant(new Merchant(3, 2, List.of(new Potion(RewardRarity.NORMAL))));
        Game fight = Game.createTestScenario(1, map, 3, 2, Direction.NORTH, RewardConfig.DEFAULT,
                SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT);
        fight.handleCommand("T");
        check(fight.getMode() == GameMode.EXPLORE, "Nearby enemy prevents opening trade");
        int initial = fight.getPlayer().getGold();
        fight.handleCommand("W");
        fight.handleCommand("W");
        check(fight.getPlayer().getGold() == initial + 4, "An ordinary defeat awards Gold once");

        Game run = new Game(42);
        Player traveler = run.getPlayer();
        traveler.addGold(50);
        DungeonMap floor = run.getMap();
        for (Direction dir : Direction.values()) {
            int x = floor.getStairsX() - dir.getDx(), y = floor.getStairsY() - dir.getDy();
            if (!floor.isWall(x, y) && floor.getLivingEnemyAt(x, y) == null
                    && floor.getChestAt(x, y) == null) {
                PlayerTestAccess.relocate(traveler, x, y, dir);
                break;
            }
        }
        run.handleCommand("W");
        check(run.getFloorNumber() == 2 && run.getPlayer() == traveler
                && traveler.getGold() == initial + 50, "Gold persists across floor transitions");
        run.reset();
        check(run.getPlayer().getGold() == initial, "New run resets Gold");
    }

    private static void swing(Path out) throws Exception {
        Files.createDirectories(out);
        SwingUtilities.invokeAndWait(() -> {
            try {
                Game game = trial();
                GameController controller = new GameController(game);
                GamePanel panel = new GamePanel(controller);
                save(panel, out.resolve("stall.png"));
                controller.dispatchKey("T");
                check(controller.getOverlay() == OverlayMode.TRADE, "T opens the Swing trade overlay");
                save(panel, out.resolve("buy.png"));
                controller.selectMerchantRow(game.getMap().getMerchant().getOffers().size() - 1);
                save(panel, out.resolve("buy-ammo.png"));
                controller.selectMerchantRow(0);
                controller.dispatchKey("ENTER");
                check(game.getMap().getMerchant().isSold(0), "Enter buys the selected item");
                controller.dispatchKey("RIGHT");
                check(controller.isMerchantSelling() && controller.getMerchantItemIndices().size() == 3, "Sell only shows spare items");
                save(panel, out.resolve("sell.png"));
                controller.dispatchKey("ENTER");
                check(controller.getMerchantItemIndices().size() == 2, "Sell refreshes inventory on success");
                controller.dispatchKey("ESCAPE");
                check(controller.getOverlay() == OverlayMode.NONE && game.getMode() == GameMode.EXPLORE, "Esc leaves trade");
                controller.closeAudio();
            } catch (Exception ex) {
                throw new AssertionError("Could not render merchant", ex);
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
        return ReviewScenarios.createScenario(ReviewScenarios.MERCHANT_STALL);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
