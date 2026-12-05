package dungeon;

import java.util.List;

/**
 * Central extensible catalog of equipment definitions.
 *
 * Production currently retains ONLY the existing Iron Sword and Leather Armor
 * (no invented weapons or armor). Rarity bonus modifiers are provisional
 * configurable defaults, not final user-locked balance values.
 */
public final class EquipmentCatalog {
    // Provisional configurable rarity modifiers:
    // Iron Sword: base +5 ATK -> Normal +5 / Rare +7 / Epic +9 / Legendary +11
    public static final ItemDefinition IRON_SWORD = new ItemDefinition(
            "equip_iron_sword",
            "Iron Sword",
            'W',
            EquipmentSlot.WEAPON,
            5,
            0, 2, 4, 6,
            "Added to your Inventory. Equip manually to raise ATK."
    );

    // Leather Armor: base +2 DEF -> Normal +2 / Rare +3 / Epic +4 / Legendary +5
    public static final ItemDefinition LEATHER_ARMOR = new ItemDefinition(
            "equip_leather_armor",
            "Leather Armor",
            'A',
            EquipmentSlot.ARMOR,
            2,
            0, 1, 2, 3,
            "Added to your Inventory. Equip manually to raise DEF."
    );

    private static final List<ItemDefinition> ALL = List.of(
            IRON_SWORD,
            LEATHER_ARMOR
    );

    private EquipmentCatalog() {
    }

    public static List<ItemDefinition> getAll() {
        return ALL;
    }

    public static ItemDefinition findById(String id) {
        if (id == null) {
            return null;
        }
        String trimmed = id.trim();
        for (ItemDefinition def : ALL) {
            if (def.getId().equalsIgnoreCase(trimmed)) {
                return def;
            }
        }
        return null;
    }
}
