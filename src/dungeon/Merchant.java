package dungeon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** A floor-local merchant with fixed offers and one sale per stock slot. */
public final class Merchant {
    static final int SPAWN_CHANCE = 30;
    public record Offer(Item item, int price) {}

    private final int x;
    private final int y;
    private final List<Offer> offers;
    private final boolean[] sold;

    Merchant(int x, int y, List<Item> stock) {
        this.x = x;
        this.y = y;
        offers = stock.stream().map(item -> new Offer(item, buyPrice(item))).toList();
        sold = new boolean[offers.size()];
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public List<Offer> getOffers() { return offers; }

    public boolean isSold(int index) {
        return sold[index];
    }

    Merchant copyFresh() {
        return new Merchant(x, y, offers.stream().map(Offer::item).toList());
    }

    static Merchant roll(DungeonMap map, Map<RewardRarity, Integer> weights) {
        Random rng = new Random(ProceduralDungeonGenerator.mix64(map.getSeed() ^ 0x1755B71A8L));
        if (rng.nextInt(100) >= SPAWN_CHANCE) return null;

        boolean[][] entryWard = FloorValidator.reachable(map, Set.of());
        List<int[]> candidates = new ArrayList<>();
        for (int y = 1; y < map.getHeight() - 1; y++) {
            for (int x = 1; x < map.getWidth() - 1; x++) {
                if (!entryWard[y][x] || map.isStairs(x, y) || map.getFloorItemAt(x, y) != null
                        || map.getDoorAt(x, y) != null || map.getLivingEnemyAt(x, y) != null
                        || EnemyPathfinder.manhattan(x, y, map.getStartX(), map.getStartY()) < 3) continue;
                candidates.add(new int[] {x, y});
            }
        }
        if (candidates.isEmpty()) return null;
        int[] tile = candidates.get(rng.nextInt(candidates.size()));
        return new Merchant(tile[0], tile[1], rollStock(map.getItemLevel(), weights, rng));
    }

    static List<Item> rollStock(int itemLevel, Map<RewardRarity, Integer> weights, Random rng) {
        int total = weights.values().stream().mapToInt(Integer::intValue).sum();
        List<Item> stock = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            List<ItemDefinition> pool = new ArrayList<>(EquipmentCatalog.getAll().stream()
                    .filter(item -> item.getSlot() == slot).toList());
            Collections.shuffle(pool, rng);
            for (ItemDefinition definition : pool.subList(0, Math.min(2, pool.size()))) {
                stock.add(definition.createItem(RewardRarity.roll(weights, rng.nextInt(total)), itemLevel));
            }
        }
        stock.add(new Potion(RewardRarity.roll(weights, rng.nextInt(total))));
        stock.add(new ManaPotion(RewardRarity.roll(weights, rng.nextInt(total))));
        RewardRarity extraRarity = RewardRarity.roll(weights, rng.nextInt(total));
        stock.add(rng.nextBoolean() ? new Bomb(extraRarity) : new Antidote(extraRarity));
        return List.copyOf(stock);
    }

    public static int buyPrice(Item item) {
        int base = switch (InventoryPolicy.category(item)) {
            case WEAPON -> 14;
            case ARMOR -> 12;
            case CONSUMABLE -> 6;
            case KEY -> throw new IllegalArgumentException("Keys cannot be traded");
        };
        int level = item instanceof Weapon weapon ? weapon.getItemLevel()
                : item instanceof Armor armor ? armor.getItemLevel() : 1;
        int multiplier = switch (item.getRarity()) {
            case NORMAL -> 1;
            case RARE -> 2;
            case EPIC -> 3;
            case LEGENDARY -> 5;
        };
        return (base + 2 * Math.min(20, level - 1)) * multiplier;
    }

    public static int sellPrice(Item item) {
        return buyPrice(item) / 2;
    }

    public static boolean canSell(Player player, Item item) {
        return item != null && !(item instanceof KeyItem)
                && item != player.getEquippedWeapon() && item != player.getEquippedArmor();
    }

    String buy(Player player, int index) {
        if (index < 0 || index >= offers.size()) return "Choose an item to buy.";
        if (isSold(index)) return "This item is sold out.";
        Offer offer = offers.get(index);
        if (player.getGold() < offer.price()) return "Not enough Gold.";
        if (!player.addItem(offer.item())) return "Inventory full.";
        player.spendGold(offer.price());
        sold[index] = true;
        return "Bought " + offer.item().getLootLabel() + " for " + offer.price() + " Gold.";
    }

    String sell(Player player, int index) {
        if (index < 0 || index >= player.getInventory().size()) return "Choose an item to sell.";
        Item item = player.getInventory().get(index);
        if (!canSell(player, item) || !player.removeItem(item)) return "Unequip gear first. Keys cannot be sold.";
        int price = sellPrice(item);
        player.addGold(price);
        return "Sold " + item.getLootLabel() + " for " + price + " Gold.";
    }
}
