package dungeon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Pure read-only helper for inventory capacity and stacking rules. */
public final class InventoryPolicy {
    public static final int STACK_SIZE = 3;

    public enum Category { WEAPON, ARMOR, CONSUMABLE, KEY }

    public record Row(Item item, List<Item> members, int inventoryIndex, Category category, boolean equipped) {
        public Row {
            members = List.copyOf(members);
        }
    }

    private InventoryPolicy() {}

    public static Category category(Item item) {
        if (item instanceof Weapon) return Category.WEAPON;
        if (item instanceof Armor) return Category.ARMOR;
        if (item instanceof KeyItem) return Category.KEY;
        return Category.CONSUMABLE;
    }

    public static List<Row> rows(Player player) {
        return build(player.getInventory(), player.getEquippedWeapon(), player.getEquippedArmor());
    }

    public static int usedSlots(Player player, Category category) {
        int count = 0;
        for (Row row : rows(player)) {
            if (row.category() == category && !row.equipped()) count++;
        }
        return count;
    }

    public static boolean canAdd(Player player, Item item) {
        if (!player.isInventoryLimited()) return true;
        Category category = category(item);
        if (category == Category.KEY) return true;
        if (category == Category.CONSUMABLE) {
            for (Row row : rows(player)) {
                if (row.category() == Category.CONSUMABLE
                        && row.members().size() < STACK_SIZE
                        && sameStack(row.item(), item)) {
                    return true;
                }
            }
        }
        return usedSlots(player, category) < player.getInventoryCapacity(category);
    }

    public static boolean fits(Player player, List<Item> items, Weapon prospectiveWeapon, Armor prospectiveArmor) {
        if (!player.isInventoryLimited()) return true;
        Map<Category, Integer> used = new EnumMap<>(Category.class);
        for (Row row : build(items, prospectiveWeapon, prospectiveArmor)) {
            if (!row.equipped()) used.merge(row.category(), 1, Integer::sum);
        }
        for (Category category : Category.values()) {
            if (category == Category.KEY) continue;
            if (used.getOrDefault(category, 0) > player.getInventoryCapacity(category)) return false;
        }
        return true;
    }

    public static List<Row> replacementRows(Player player, Item incoming) {
        Category category = category(incoming);
        if (category == Category.KEY) return List.of();
        List<Row> result = new ArrayList<>();
        for (Row row : rows(player)) {
            if (row.category() == category && !row.equipped()) result.add(row);
        }
        return Collections.unmodifiableList(result);
    }

    public static boolean sameStack(Item a, Item b) {
        if (a == null || b == null) return false;
        if (a == b) return stackable(a);
        if (a.getClass() != b.getClass() || !stackable(a)) return false;
        if (!Objects.equals(a.getArtId(), b.getArtId()) || a.getRarity() != b.getRarity()) return false;
        if (a instanceof Potion pa) return pa.getHealAmount() == ((Potion) b).getHealAmount();
        if (a instanceof ManaPotion ma) return ma.getManaAmount() == ((ManaPotion) b).getManaAmount();
        return true; // Antidote, Bomb, KeyItem: fixed definitions
    }

    private static boolean stackable(Item item) {
        return item instanceof Potion || item instanceof ManaPotion || item instanceof Antidote
                || item instanceof Bomb || item instanceof KeyItem;
    }

    private static List<Row> build(List<Item> items, Weapon weapon, Armor armor) {
        Map<Category, List<Row>> byCategory = new EnumMap<>(Category.class);
        Map<Category, List<List<Item>>> groups = new EnumMap<>(Category.class);
        Map<Category, List<Integer>> indexes = new EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            byCategory.put(c, new ArrayList<>());
            groups.put(c, new ArrayList<>());
            indexes.put(c, new ArrayList<>());
        }
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            Category category = category(item);
            boolean equipped = (category == Category.WEAPON && item == weapon)
                    || (category == Category.ARMOR && item == armor);
            if (category == Category.WEAPON || category == Category.ARMOR) {
                byCategory.get(category).add(new Row(item, List.of(item), i, category, equipped));
                continue;
            }
            List<List<Item>> list = groups.get(category);
            int limit = category == Category.KEY ? Integer.MAX_VALUE : STACK_SIZE;
            boolean placed = false;
            for (int g = 0; g < list.size(); g++) {
                List<Item> group = list.get(g);
                if (group.size() < limit && sameStack(group.get(0), item)) {
                    group.add(item);
                    placed = true;
                    break;
                }
            }
            if (!placed) {
                List<Item> group = new ArrayList<>();
                group.add(item);
                list.add(group);
                indexes.get(category).add(i);
            }
        }
        for (Category category : new Category[] {Category.CONSUMABLE, Category.KEY}) {
            List<List<Item>> list = groups.get(category);
            for (int g = 0; g < list.size(); g++) {
                List<Item> group = list.get(g);
                byCategory.get(category).add(new Row(group.get(0), group, indexes.get(category).get(g), category, false));
            }
        }
        List<Row> result = new ArrayList<>();
        for (Category c : Category.values()) result.addAll(byCategory.get(c));
        return Collections.unmodifiableList(result);
    }
}
