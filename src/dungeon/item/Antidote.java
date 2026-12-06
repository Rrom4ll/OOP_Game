package dungeon.item;

import dungeon.game.Player;
import dungeon.reward.RewardRarity;

public final class Antidote extends Item {
    private final int healAmount;

    public Antidote() { this(RewardRarity.NORMAL); }

    public Antidote(RewardRarity rarity) { this(rarity, baseHeal(rarity)); }

    public static int baseHeal(RewardRarity rarity) { return 2 * rarity.ordinal(); }

    public Antidote(RewardRarity rarity, int healAmount) {
        super("Antidote", '!', "potion", rarity, "antidote");
        this.healAmount = healAmount;
    }

    public int getHealAmount() { return healAmount; }

    public String getSummary() {
        return getHealAmount() == 0 ? "Cures poison" : "Cures poison and heals " + getHealAmount() + " HP";
    }
    public String useFromInventory(Player p) {
        if (!p.isAlive() || !p.curePoison()) return "No poison to cure. Antidote kept.";
        int restored = p.heal(getHealAmount());
        p.removeItem(this);
        return restored > 0 ? "Poison cured. Restored " + restored + " HP." : "Poison cured.";
    }
}
