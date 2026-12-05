package dungeon;

public class Potion extends Item {
    private final int healAmount;

    public Potion(String name, char symbol, int healAmount) {
        super(name, symbol, "potion", RewardRarity.NORMAL, "potion_healing");
        this.healAmount = healAmount;
    }

    public int getHealAmount() {
        return healAmount;
    }

    @Override
    public String getSummary() {
        return "Heals " + healAmount + " HP";
    }

    @Override
    public String useFromInventory(Player player) {
        if (player.getHp() >= player.getMaxHp()) {
            return "HP is already full (" + player.getHp() + "/" + player.getMaxHp() + "). "
                    + getName() + " was not consumed.";
        }
        int restored = player.heal(healAmount);
        if (restored > 0) {
            player.removeItem(this);
            return "Used " + getName() + ". Restored " + restored + " HP (HP: "
                    + player.getHp() + "/" + player.getMaxHp() + ").";
        }
        return getName() + " had no effect.";
    }
}
