package dungeon;
public final class Antidote extends Item {
    public Antidote() { this(RewardRarity.NORMAL); }

    public Antidote(RewardRarity rarity) { super("Antidote", '!', "potion", rarity, "antidote"); }

    public int getHealAmount() { return 2 * getRarity().ordinal(); }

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
