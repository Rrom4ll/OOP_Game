package dungeon.trade;

import dungeon.game.InventoryPolicy;
import dungeon.game.Player;
import dungeon.item.Antidote;
import dungeon.item.Armor;
import dungeon.item.ArcheryWeapon;
import dungeon.item.Ammunition;
import dungeon.item.RangedWeapon;
import dungeon.item.Bomb;
import dungeon.item.EquipmentCatalog;
import dungeon.item.EquipmentSlot;
import dungeon.item.Item;
import dungeon.item.ItemDefinition;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardRarity;
import dungeon.world.DungeonMap;
import dungeon.world.ProceduralDungeonGenerator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** A floor-local merchant with fixed offers and one sale per stock slot. */
public final class Merchant {
    static final int SPAWN_CHANCE = 30;
    public record Offer(Item item, int price, int quantity) {
        public String label() {
            return item.getLootLabel() + (quantity > 1 ? " ×" + quantity : "");
        }
    }

    private final int x;
    private final int y;
    private final List<Offer> offers;
    private final boolean[] sold;

    public Merchant(int x, int y, List<Item> stock) {
        this(x, y, stock.stream().map(item -> new Offer(item, buyPrice(item), 1)).toArray(Offer[]::new));
    }

    public Merchant(int x, int y, List<Item> stock, Ammunition ammo, int quantity) {
        this(x, y, withAmmoBundle(stock, ammo, quantity));
    }

    private Merchant(int x, int y, Offer[] stock) {
        this.x = x;
        this.y = y;
        offers = List.of(stock);
        sold = new boolean[offers.size()];
    }

    private static Offer[] withAmmoBundle(List<Item> stock, Ammunition ammo, int quantity) {
        if (quantity < 2 || quantity > 3) throw new IllegalArgumentException("Ammo bundles contain two or three pieces");
        List<Offer> result = new ArrayList<>();
        for (Item item : stock) result.add(new Offer(item, buyPrice(item), 1));
        result.add(new Offer(ammo, buyPrice(ammo) * quantity, quantity));
        return result.toArray(Offer[]::new);
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public List<Offer> getOffers() { return offers; }

    public boolean isSold(int index) {
        return sold[index];
    }

    public Merchant copyFresh() {
        return new Merchant(x, y, offers.stream()
                .map(offer -> offer.item() instanceof RangedWeapon weapon
                        ? new Offer(weapon.copy(), offer.price(), offer.quantity()) : offer)
                .toArray(Offer[]::new));
    }

    public static Merchant roll(DungeonMap map, Map<RewardRarity, Integer> weights) {
        Random rng = new Random(ProceduralDungeonGenerator.mix64(map.getSeed() ^ 0x1755B71A8L));
        if (rng.nextInt(100) >= SPAWN_CHANCE) return null;

        DungeonMap.StationTile tile = map.pickStationTile(rng);
        if (tile == null) return null;
        List<Item> stock = rollStock(map.getItemLevel(), weights, rng);
        List<ArcheryWeapon> ranged = stock.stream().filter(ArcheryWeapon.class::isInstance)
                .map(ArcheryWeapon.class::cast).toList();
        Ammunition.Family family = ranged.isEmpty()
                ? (rng.nextBoolean() ? Ammunition.Family.ARROW : Ammunition.Family.BOLT)
                : ranged.get(rng.nextInt(ranged.size())).ammoFamily();
        Ammunition.Effect effect = rng.nextInt(100) < 75 ? Ammunition.Effect.STANDARD
                : Ammunition.Effect.values()[1 + rng.nextInt(Ammunition.Effect.values().length - 1)];
        return new Merchant(tile.x(), tile.y(), stock, new Ammunition(family, effect), 2 + rng.nextInt(2));
    }

    static List<Item> rollStock(int itemLevel, Map<RewardRarity, Integer> weights, Random rng) {
        int total = weights.values().stream().mapToInt(Integer::intValue).sum();
        List<Item> stock = new ArrayList<>();
        for (EquipmentSlot slot : List.of(EquipmentSlot.WEAPON, EquipmentSlot.ARMOR)) {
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
        var kinds = dungeon.item.Accessory.Kind.values();
        stock.add(new dungeon.item.Accessory(kinds[rng.nextInt(kinds.length)], RewardRarity.roll(weights, rng.nextInt(total))));
        return List.copyOf(stock);
    }

    public static int buyPrice(Item item) {
        int base = switch (InventoryPolicy.category(item)) {
            case WEAPON -> 14;
            case ARMOR, ACCESSORY -> 12;
            case CONSUMABLE -> 6;
            case AMMUNITION -> item instanceof Ammunition ammo && ammo.effect() == Ammunition.Effect.STANDARD ? 2 : 3;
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
                && !player.isEquipped(item);
    }

    public String buy(Player player, int index) {
        if (index < 0 || index >= offers.size()) return "Choose an item to buy.";
        if (isSold(index)) return "This item is sold out.";
        Offer offer = offers.get(index);
        if (player.getGold() < offer.price()) return "Not enough Gold.";
        if (offer.quantity() > 1 && offer.item() instanceof Ammunition ammo) {
            if (!player.addItem(new Ammunition(ammo.family(), ammo.effect(), offer.quantity()))) {
                return "Need " + offer.quantity() + " free ammunition slots.";
            }
        } else if (!player.addItem(offer.item())) {
            return "Inventory full.";
        }
        player.spendGold(offer.price());
        sold[index] = true;
        return "Bought " + offer.label() + " for " + offer.price() + " Gold.";
    }

    public String sell(Player player, int index) {
        if (index < 0 || index >= player.getInventory().size()) return "Choose an item to sell.";
        Item item = player.getInventory().get(index);
        if (!canSell(player, item) || !player.removeItem(item)) return "Unequip gear first. Keys cannot be sold.";
        int price = sellPrice(item);
        player.addGold(price);
        return "Sold " + item.getLootLabel() + " for " + price + " Gold.";
    }
}
