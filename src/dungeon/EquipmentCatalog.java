package dungeon;

import java.util.List;

/**
 * Central extensible catalog of equipment definitions.
 *
 * Eight approved definitions combine depth-based item level with independent
 * rarity and weapon/armor tradeoffs. Rarity bonus modifiers are provisional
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

    public static final ItemDefinition DAGGER = new ItemDefinition("equip_dagger", "Dagger", EquipmentSlot.WEAPON, 3, WeaponTrait.DAGGER, 0, "25% chance of double damage on basic attacks.");
    public static final ItemDefinition SPEAR = new ItemDefinition("equip_spear", "Spear", EquipmentSlot.WEAPON, 4, WeaponTrait.SPEAR, 0, "W attacks up to two cells ahead through clear floor.");
    public static final ItemDefinition AXE = new ItemDefinition("equip_axe", "Heavy Axe", EquipmentSlot.WEAPON, 8, WeaponTrait.HEAVY, 0, "W prepares a heavy strike; repeat W on the same target. Other actions cancel.");
    public static final ItemDefinition STAFF = new ItemDefinition("equip_staff", "Ash Staff", EquipmentSlot.WEAPON, 2, WeaponTrait.FOCUS, 0, "Skill Mana costs reduced by 2, minimum 1.");
    public static final ItemDefinition CLOTH = new ItemDefinition("equip_cloth", "Cloth Robe", EquipmentSlot.ARMOR, 0, WeaponTrait.STANDARD, -1, "No base DEF; skill Mana costs reduced by 1.");
    public static final ItemDefinition PLATE = new ItemDefinition("equip_plate", "Plate Armor", EquipmentSlot.ARMOR, 4, WeaponTrait.STANDARD, 2, "Higher DEF; skill Mana costs increased by 2.");
    private static final List<ItemDefinition> ALL = List.of(
            IRON_SWORD,
            LEATHER_ARMOR, DAGGER, SPEAR, AXE, STAFF, CLOTH, PLATE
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
