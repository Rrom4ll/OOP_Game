package dungeon.trade;

import dungeon.game.Player;
import dungeon.item.Antidote;
import dungeon.item.Armor;
import dungeon.item.Bomb;
import dungeon.item.EquipmentCatalog;
import dungeon.item.Item;
import dungeon.item.ItemDefinition;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardRarity;
import dungeon.world.DungeonMap;
import dungeon.world.ProceduralDungeonGenerator;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/** A floor-local station that turns two matching items into one of the next rarity. */
public record FusionTable(int x, int y) {
    static final int SPAWN_CHANCE = 30;

    public static FusionTable roll(DungeonMap map) {
        Random rng = new Random(ProceduralDungeonGenerator.mix64(map.getSeed() ^ 0x3AF1C62D9L));
        if (rng.nextInt(100) >= SPAWN_CHANCE) return null;
        DungeonMap.StationTile tile = map.pickStationTile(rng);
        return tile == null ? null : new FusionTable(tile.x(), tile.y());
    }

    public static List<Integer> candidates(Player player, Item first) {
        List<Item> items = player.getInventory();
        if (first != null && (!canUse(first) || !items.contains(first))) return List.of();
        return IntStream.range(0, items.size()).filter(i -> {
            Item item = items.get(i);
            if (!canUse(item)) return false;
            if (first != null) return matches(first, item);
            return items.stream().anyMatch(other -> matches(item, other) && canUse(other));
        }).boxed().toList();
    }

    private static boolean canUse(Item item) {
        if (item == null || item.getRarity().isLegendary()) return false;
        if (item instanceof dungeon.item.Accessory) return true;
        if (item instanceof Weapon || item instanceof Armor) return EquipmentCatalog.findById(item.getArtId()) != null;
        return item instanceof Potion || item instanceof ManaPotion || item instanceof Bomb || item instanceof Antidote;
    }

    private static boolean matches(Item first, Item second) {
        return first != second && first.getClass() == second.getClass()
                && first.getArtId().equals(second.getArtId()) && first.getRarity() == second.getRarity();
    }

    public static Item preview(Player player, Item first, Item second) {
        if (!canUse(first) || !canUse(second) || !matches(first, second)
                || !player.getInventory().contains(first) || !player.getInventory().contains(second)) return null;
        RewardRarity next = RewardRarity.values()[first.getRarity().ordinal() + 1];
        if (first instanceof dungeon.item.Accessory a) return new dungeon.item.Accessory(a.kind(), next);
        if (first instanceof Weapon || first instanceof Armor) {
            ItemDefinition definition = EquipmentCatalog.findById(first.getArtId());
            return definition.createItem(next, Math.max(itemLevel(first), itemLevel(second)));
        }
        if (first instanceof Potion a && second instanceof Potion b) {
            return new Potion(next, combinedPower(a.getHealAmount(), b.getHealAmount(), Potion.baseHeal(next)));
        }
        if (first instanceof ManaPotion a && second instanceof ManaPotion b) {
            return new ManaPotion(next, combinedPower(a.getManaAmount(), b.getManaAmount(), ManaPotion.baseMana(next)));
        }
        if (first instanceof Bomb a && second instanceof Bomb b) {
            return new Bomb(next, combinedPower(a.getDamage(), b.getDamage(), Bomb.baseDamage(next)));
        }
        Antidote a = (Antidote) first;
        Antidote b = (Antidote) second;
        return new Antidote(next, combinedPower(a.getHealAmount(), b.getHealAmount(), Antidote.baseHeal(next)));
    }

    private static int combinedPower(int first, int second, int tierMinimum) {
        long combined = (long) first + second;
        return (int) Math.clamp(combined, tierMinimum, Integer.MAX_VALUE);
    }

    private static int itemLevel(Item item) {
        return item instanceof Weapon weapon ? weapon.getItemLevel() : ((Armor) item).getItemLevel();
    }
}
