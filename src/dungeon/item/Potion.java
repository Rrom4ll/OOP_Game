package dungeon.item;

import dungeon.game.Player;
import dungeon.reward.RewardRarity;

public class Potion extends Item {
    private final int healAmount;

    public Potion(String name, char symbol, int healAmount) {
        this(name, symbol, healAmount, RewardRarity.NORMAL);
    }

    public Potion(RewardRarity rarity) {
        this(rarity, baseHeal(rarity));
    }

    public static int baseHeal(RewardRarity rarity) { return 10 + 3 * rarity.ordinal(); }

    public Potion(RewardRarity rarity, int healAmount) {
        this("Healing Potion", '!', healAmount, rarity);
    }

    private Potion(String name, char symbol, int healAmount, RewardRarity rarity) {
        super(name, symbol, "potion", rarity, "potion_healing");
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
