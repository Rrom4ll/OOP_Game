package dungeon;

public class Weapon extends Item {
    private final int attackBonus;

    public Weapon(String name, char symbol, int attackBonus) {
        this(name, symbol, attackBonus, RewardRarity.NORMAL);
    }

    public Weapon(String name, char symbol, int attackBonus, RewardRarity rarity) {
        super(name, symbol, "sword", rarity);
        this.attackBonus = attackBonus;
    }

    public int getAttackBonus() {
        return attackBonus;
    }

    @Override
    public String getSummary() {
        return getRarity() == RewardRarity.NORMAL
                ? "ATK +" + attackBonus
                : getRarity().getLabel() + " | ATK +" + attackBonus;
    }

    @Override
    public String useFromInventory(Player player) {
        if (player.getEquippedWeapon() == this) {
            player.equipWeapon(null);
            return "Unequipped " + getName() + " (total ATK " + player.getAttack() + ").";
        }
        player.equipWeapon(this);
        return "Equipped " + getName() + " (ATK +" + attackBonus + ", total ATK " + player.getAttack() + ").";
    }
}
