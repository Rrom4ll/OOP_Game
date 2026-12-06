package dungeon.item;

import dungeon.game.Player;
import dungeon.reward.RewardRarity;

public class Armor extends Item {
    private final int defenseBonus;
    private final int manaCostModifier, itemLevel;

    public Armor(String name, char symbol, int defenseBonus) {
        this(name, symbol, defenseBonus, RewardRarity.NORMAL);
    }

    public Armor(String name, char symbol, int defenseBonus, RewardRarity rarity) {
        this(name, symbol, defenseBonus, rarity, 0, 1);
    }
    public Armor(String name, char symbol, int defenseBonus, RewardRarity rarity, int manaCostModifier, int itemLevel) {
        this(name, symbol, defenseBonus, rarity, manaCostModifier, itemLevel,
                manaCostModifier < 0 ? "equip_cloth" : manaCostModifier > 0 ? "equip_plate" : "equip_leather_armor");
    }
    public Armor(String name, char symbol, int defenseBonus, RewardRarity rarity, int manaCostModifier, int itemLevel, String artId) {
        super(name, symbol, "armor", rarity, artId);
        this.defenseBonus = defenseBonus;
        this.manaCostModifier = manaCostModifier;
        this.itemLevel = itemLevel;
    }
    public int getManaCostModifier() { return manaCostModifier; }
    public int getItemLevel() { return itemLevel; }

    public int getDefenseBonus() {
        return defenseBonus;
    }

    @Override
    public String getSummary() {
        return (getRarity() == RewardRarity.NORMAL
                ? "DEF +" + defenseBonus
                : getRarity().getLabel() + " | DEF +" + defenseBonus)
                + (itemLevel > 1 ? " | iLv " + itemLevel : "")
                + (manaCostModifier == 0 ? "" : " | Mana cost " + (manaCostModifier > 0 ? "+" : "") + manaCostModifier);
    }

    @Override
    public String useFromInventory(Player player) {
        if (player.getEquippedArmor() == this) {
            player.equipArmor(null);
            return "Unequipped " + getName() + " (total DEF " + player.getDefense() + ").";
        }
        if (!player.equipArmor(this)) return "Inventory full. Cannot equip " + getName() + ".";
        return "Equipped " + getName() + " (DEF +" + defenseBonus + ", total DEF " + player.getDefense() + ").";
    }
}
