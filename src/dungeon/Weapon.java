package dungeon;

public class Weapon extends Item {
    private final int attackBonus;

    public Weapon(String name, char symbol, int attackBonus) {
        super(name, symbol, "sword");
        this.attackBonus = attackBonus;
    }

    public int getAttackBonus() {
        return attackBonus;
    }

    @Override
    public String getSummary() {
        return "ATK +" + attackBonus;
    }

    @Override
    public String useFromInventory(Player player) {
        if (player.getEquippedWeapon() == this) {
            return getName() + " is already equipped.";
        }
        player.equipWeapon(this);
        return "Equipped " + getName() + " (ATK +" + attackBonus + ", total ATK " + player.getAttack() + ").";
    }
}
