package dungeon;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/** A floor-local station that turns two matching items into one of the next rarity. */
public record FusionTable(int x, int y) {
    static final int SPAWN_CHANCE = 30;

    static FusionTable roll(DungeonMap map) {
        Random rng = new Random(ProceduralDungeonGenerator.mix64(map.getSeed() ^ 0x3AF1C62D9L));
        if (rng.nextInt(100) >= SPAWN_CHANCE) return null;
        DungeonMap.StationTile tile = map.pickStationTile(rng);
        return tile == null ? null : new FusionTable(tile.x(), tile.y());
    }

    public static List<Integer> candidates(Player player, Item first) {
        List<Item> items = player.getInventory();
        return IntStream.range(0, items.size()).filter(i -> {
            Item item = items.get(i);
            if (!canUse(player, item)) return false;
            if (first != null) return canUse(player, first) && matches(first, item);
            return items.stream().anyMatch(other -> matches(item, other) && canUse(player, other));
        }).boxed().toList();
    }

    static boolean canUse(Player player, Item item) {
        if (item == null || item.getRarity().isLegendary()
                || item == player.getEquippedWeapon() || item == player.getEquippedArmor()) return false;
        if (item instanceof Weapon || item instanceof Armor) return EquipmentCatalog.findById(item.getArtId()) != null;
        return item instanceof Potion || item instanceof ManaPotion || item instanceof Bomb || item instanceof Antidote;
    }

    private static boolean matches(Item first, Item second) {
        return first != second && first.getClass() == second.getClass()
                && first.getArtId().equals(second.getArtId()) && first.getRarity() == second.getRarity();
    }

    public static Item preview(Player player, Item first, Item second) {
        if (!canUse(player, first) || !canUse(player, second) || !matches(first, second)
                || !player.getInventory().contains(first) || !player.getInventory().contains(second)) return null;
        RewardRarity next = RewardRarity.values()[first.getRarity().ordinal() + 1];
        if (first instanceof Weapon || first instanceof Armor) {
            ItemDefinition definition = EquipmentCatalog.findById(first.getArtId());
            return definition.createItem(next, Math.max(itemLevel(first), itemLevel(second)));
        }
        if (first instanceof Potion) return new Potion(next);
        if (first instanceof ManaPotion) return new ManaPotion(next);
        if (first instanceof Bomb) return new Bomb(next);
        return new Antidote(next);
    }

    private static int itemLevel(Item item) {
        return item instanceof Weapon weapon ? weapon.getItemLevel() : ((Armor) item).getItemLevel();
    }
}
