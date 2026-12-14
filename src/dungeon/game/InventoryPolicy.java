package dungeon.game;

import dungeon.item.Armor;
import dungeon.item.Ammunition;
import dungeon.item.RangedWeapon;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.Weapon;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;

/** Inventory categories. Ammunition shares rows by type and uses one slot per piece. */
public final class InventoryPolicy {
    public enum Category { WEAPON, ARMOR, CONSUMABLE, AMMUNITION, ACCESSORY, KEY }

    public record Row(Item item, int inventoryIndex, Category category, boolean equipped) {}

    private InventoryPolicy() {}

    public static Category category(Item item) {
        if (item instanceof Weapon) return Category.WEAPON;
        if (item instanceof Armor) return Category.ARMOR;
        if (item instanceof dungeon.item.Accessory) return Category.ACCESSORY;
        if (item instanceof KeyItem) return Category.KEY;
        if (item instanceof Ammunition) return Category.AMMUNITION;
        return Category.CONSUMABLE;
    }

    public static List<Row> rows(Player player) {
        List<Row> rows = new ArrayList<>();
        List<Item> inventory = player.getInventory();
        var ammoSeen = new EnumMap<Ammunition.Family, EnumSet<Ammunition.Effect>>(Ammunition.Family.class);
        for (Category category : Category.values()) {
            for (int index = 0; index < inventory.size(); index++) {
                Item item = inventory.get(index);
                if (category(item) == category) {
                    if (item instanceof Ammunition ammo && !ammoSeen.computeIfAbsent(
                            ammo.family(), ignored -> EnumSet.noneOf(Ammunition.Effect.class)).add(ammo.effect())) continue;
                    rows.add(new Row(item, index, category,
                            player.isEquipped(item)));
                }
            }
        }
        return List.copyOf(rows);
    }

    public static int usedSlots(Player player, Category category) {
        int loose = (int) player.getInventory().stream().filter(item -> category(item) == category).count();
        if (category != Category.AMMUNITION) return loose;
        return loose + player.getInventory().stream().filter(RangedWeapon.class::isInstance)
                .map(RangedWeapon.class::cast).mapToInt(RangedWeapon::loadedCount).sum();
    }

    public static boolean canAdd(Player player, Item item) {
        Category category = category(item);
        if (category == Category.KEY) return true;
        if (item instanceof Ammunition ammo) return player.freeAmmunitionSlots() >= ammo.quantity();
        if (item instanceof RangedWeapon gun
                && usedSlots(player, Category.AMMUNITION) + gun.loadedCount() > player.getInventoryCapacity(Category.AMMUNITION)) {
            return false;
        }
        return !player.isInventoryLimited() || usedSlots(player, category) < player.getInventoryCapacity(category);
    }

    public static List<Row> replacementRows(Player player, Item incoming) {
        Category category = category(incoming);
        if (category == Category.KEY) return List.of();
        return rows(player).stream().filter(row -> row.category() == category && !row.equipped()).toList();
    }
}
