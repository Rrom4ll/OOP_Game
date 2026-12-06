package dungeon.game;

import dungeon.item.Armor;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.Weapon;

import java.util.ArrayList;
import java.util.List;

/** Inventory categories, one row and one slot per item. */
public final class InventoryPolicy {
    public enum Category { WEAPON, ARMOR, CONSUMABLE, KEY }

    public record Row(Item item, int inventoryIndex, Category category, boolean equipped) {}

    private InventoryPolicy() {}

    public static Category category(Item item) {
        if (item instanceof Weapon) return Category.WEAPON;
        if (item instanceof Armor) return Category.ARMOR;
        if (item instanceof KeyItem) return Category.KEY;
        return Category.CONSUMABLE;
    }

    public static List<Row> rows(Player player) {
        List<Row> rows = new ArrayList<>();
        List<Item> inventory = player.getInventory();
        for (Category category : Category.values()) {
            for (int index = 0; index < inventory.size(); index++) {
                Item item = inventory.get(index);
                if (category(item) == category) {
                    rows.add(new Row(item, index, category,
                            item == player.getEquippedWeapon() || item == player.getEquippedArmor()));
                }
            }
        }
        return List.copyOf(rows);
    }

    public static int usedSlots(Player player, Category category) {
        return (int) player.getInventory().stream().filter(item -> category(item) == category).count();
    }

    public static boolean canAdd(Player player, Item item) {
        Category category = category(item);
        return !player.isInventoryLimited() || category == Category.KEY
                || usedSlots(player, category) < player.getInventoryCapacity(category);
    }

    public static List<Row> replacementRows(Player player, Item incoming) {
        Category category = category(incoming);
        if (category == Category.KEY) return List.of();
        return rows(player).stream().filter(row -> row.category() == category && !row.equipped()).toList();
    }
}
