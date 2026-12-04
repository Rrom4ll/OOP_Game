package dungeon;

public class Armor extends Item {
    private final int defenseBonus;

    public Armor(String name, char symbol, int defenseBonus) {
        super(name, symbol, "armor");
        this.defenseBonus = defenseBonus;
    }

    public int getDefenseBonus() {
        return defenseBonus;
    }

    @Override
    public String getSummary() {
        return "DEF +" + defenseBonus;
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
