package dungeon;

public class Armor extends Item {
    private final int defenseBonus;

    public Armor(String name, char symbol, int defenseBonus) {
        this(name, symbol, defenseBonus, RewardRarity.NORMAL);
    }

    public Armor(String name, char symbol, int defenseBonus, RewardRarity rarity) {
        super(name, symbol, "armor", rarity);
        this.defenseBonus = defenseBonus;
    }

    public int getDefenseBonus() {
        return defenseBonus;
    }

    @Override
    public String getSummary() {
        return getRarity() == RewardRarity.NORMAL
                ? "DEF +" + defenseBonus
                : getRarity().getLabel() + " | DEF +" + defenseBonus;
    }

    @Override
    public String useFromInventory(Player player) {
        if (player.getEquippedArmor() == this) {
            player.equipArmor(null);
            return "Unequipped " + getName() + " (total DEF " + player.getDefense() + ").";
        }
        player.equipArmor(this);
        return "Equipped " + getName() + " (DEF +" + defenseBonus + ", total DEF " + player.getDefense() + ").";
    }
}
