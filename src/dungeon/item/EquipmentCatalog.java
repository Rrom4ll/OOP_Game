package dungeon.item;

import java.util.List;

/**
 * Central extensible catalog of equipment definitions.
 *
 * Equipment definitions combine depth-based item level with independent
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
            "Balanced, immediate strikes."
    );

    // Leather Armor: base +2 DEF -> Normal +2 / Rare +3 / Epic +4 / Legendary +5
    public static final ItemDefinition LEATHER_ARMOR = new ItemDefinition(
            "equip_leather_armor",
            "Leather Armor",
            'A',
            EquipmentSlot.ARMOR,
            2,
            0, 1, 2, 3,
            "Defense with standard Mana costs."
    );

    public static final ItemDefinition DAGGER = new ItemDefinition("equip_dagger", "Dagger", EquipmentSlot.WEAPON, 3, WeaponTrait.DAGGER, 0, "25% chance of double damage.");
    public static final ItemDefinition SPEAR = new ItemDefinition("equip_spear", "Spear", EquipmentSlot.WEAPON, 4, WeaponTrait.SPEAR, 0, "Reach: 2 tiles on a clear path.");
    public static final ItemDefinition AXE = new ItemDefinition("equip_axe", "Heavy Axe", EquipmentSlot.WEAPON, 8, WeaponTrait.HEAVY, 0, "Wind up, then strike with W.");
    public static final ItemDefinition STAFF = new ItemDefinition("equip_staff", "Ash Staff", EquipmentSlot.WEAPON, 2, WeaponTrait.FOCUS, 0, "Skills cost 2 less Mana.");
    public static final ItemDefinition CLOTH = new ItemDefinition("equip_cloth", "Cloth Robe", EquipmentSlot.ARMOR, 0, WeaponTrait.STANDARD, -1, "Skills cost 1 less Mana.");
    public static final ItemDefinition PLATE = new ItemDefinition("equip_plate", "Plate Armor", EquipmentSlot.ARMOR, 4, WeaponTrait.STANDARD, 2, "Skills cost 2 more Mana.");
    public static final ItemDefinition REVOLVER = new ItemDefinition(
            Firearm.Model.REVOLVER, 9, 1, 2, 3, "Fires six tiles. Five rounds. Shots alert the entire floor.");
    public static final ItemDefinition SNIPER_RIFLE = new ItemDefinition(
            Firearm.Model.SNIPER_RIFLE, 16, 1, 2, 3, "Fires ten tiles. Holds one round. R reloads, C closes.");
    public static final ItemDefinition SHORT_BOW = new ItemDefinition(
            ArcheryWeapon.Model.BOW, 5, 1, 2, 3, "Fires arrows each turn, up to five tiles.");
    public static final ItemDefinition CROSSBOW = new ItemDefinition(
            ArcheryWeapon.Model.CROSSBOW, 11, 1, 2, 3, "Fires one bolt up to seven tiles. R spends one turn to load.");
    public static final ItemDefinition SCOUT_LEATHERS = new ItemDefinition(
            "equip_scout_leathers", "Scout Leathers", 1, 0, Armor.Trait.BACKSTEP_GUARD);
    public static final ItemDefinition BULWARK_MAIL = new ItemDefinition(
            "equip_bulwark_mail", "Bulwark Mail", 3, 2, Armor.Trait.SET_GUARD);

    private static final List<ItemDefinition> ALL = List.of(
            IRON_SWORD,
            LEATHER_ARMOR, DAGGER, SPEAR, AXE, STAFF, CLOTH, PLATE, REVOLVER, SNIPER_RIFLE, SHORT_BOW, CROSSBOW, SCOUT_LEATHERS, BULWARK_MAIL
    );

    // The base loot pool keeps its weights. Accessories have their own offer roll.
    private static final List<ItemDefinition> ACCESSORIES = java.util.Arrays.stream(Accessory.Kind.values())
            .map(Accessory.Kind::definition).toList();

    public static List<ItemDefinition> accessories() { return ACCESSORIES; }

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
        for (ItemDefinition def : ACCESSORIES) {
            if (def.getId().equalsIgnoreCase(trimmed)) return def;
        }
        return null;
    }
}
