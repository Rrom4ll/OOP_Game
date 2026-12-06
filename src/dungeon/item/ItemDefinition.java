package dungeon.item;

import dungeon.reward.RewardRarity;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Immutable data definition and factory for an equipment item type.
 * Stores base power and per-rarity bonus modifiers, and creates a brand-new
 * independent {@link Item} instance per reward without mutating shared definitions.
 */
public final class ItemDefinition {
    private final String id;
    private final String name;
    private final char symbol;
    private final EquipmentSlot slot;
    private final int basePower;
    private final Map<RewardRarity, Integer> rarityModifiers;
    private final String description;
    private WeaponTrait weaponTrait = WeaponTrait.STANDARD;
    private int manaCostModifier;

    public ItemDefinition(String id, String name, EquipmentSlot slot, int power, WeaponTrait trait, int manaModifier, String description) {
        this(id, name, slot == EquipmentSlot.WEAPON ? 'W' : 'A', slot, power, 0,
                slot == EquipmentSlot.WEAPON ? 2 : 1, slot == EquipmentSlot.WEAPON ? 4 : 2,
                slot == EquipmentSlot.WEAPON ? 6 : 3, description);
        weaponTrait = trait != null ? trait : WeaponTrait.STANDARD;
        manaCostModifier = manaModifier;
    }

    public ItemDefinition(
            String id,
            String name,
            char symbol,
            EquipmentSlot slot,
            int basePower,
            int normalBonus,
            int rareBonus,
            int epicBonus,
            int legendaryBonus,
            String description) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("ItemDefinition id must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("ItemDefinition name must not be blank");
        }
        if (slot == null) {
            throw new IllegalArgumentException("ItemDefinition slot must not be null");
        }
        this.id = id;
        this.name = name;
        this.symbol = symbol;
        this.slot = slot;
        this.basePower = Math.max(0, basePower);
        EnumMap<RewardRarity, Integer> mods = new EnumMap<>(RewardRarity.class);
        mods.put(RewardRarity.NORMAL, normalBonus);
        mods.put(RewardRarity.RARE, rareBonus);
        mods.put(RewardRarity.EPIC, epicBonus);
        mods.put(RewardRarity.LEGENDARY, legendaryBonus);
        this.rarityModifiers = Collections.unmodifiableMap(mods);
        this.description = description != null ? description : "";
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public char getSymbol() {
        return symbol;
    }

    public EquipmentSlot getSlot() {
        return slot;
    }

    public int getBasePower() {
        return basePower;
    }

    public String getDescription() {
        return description;
    }

    public int getRarityBonus(RewardRarity rarity) {
        RewardRarity r = rarity != null ? rarity : RewardRarity.NORMAL;
        return rarityModifiers.getOrDefault(r, 0);
    }

    public int getPowerForRarity(RewardRarity rarity) {
        return getPower(rarity, 1);
    }

    public Map<RewardRarity, Integer> getRarityModifiers() {
        return rarityModifiers;
    }

    /**
     * Factory creating a new independent item instance for the given rarity.
     */
    public Item createItem(RewardRarity rarity) {
        return createItem(rarity, 1);
    }
    public int getPower(RewardRarity rarity, int itemLevel) {
        int growth = Math.max(0, itemLevel - 1);
        return Math.max(slot == EquipmentSlot.ARMOR ? 0 : 1, basePower + getRarityBonus(rarity)
                + (slot == EquipmentSlot.WEAPON ? growth : growth / 2));
    }
    public Item createItem(RewardRarity rarity, int itemLevel) {
        RewardRarity resolved = rarity != null ? rarity : RewardRarity.NORMAL;
        int totalPower = getPower(resolved, itemLevel);
        switch (slot) {
            case WEAPON:
                return new Weapon(name, symbol, totalPower, resolved, weaponTrait, itemLevel, id);
            case ARMOR:
                return new Armor(name, symbol, totalPower, resolved, manaCostModifier, itemLevel, id);
            default:
                throw new IllegalStateException("Unsupported equipment slot: " + slot);
        }
    }
}
