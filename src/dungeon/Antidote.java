package dungeon;
public final class Antidote extends Item {
    public Antidote() { super("Antidote", '!', "potion", RewardRarity.NORMAL, "antidote"); }
    public String getSummary() { return "Cures poison"; }
    public String useFromInventory(Player p) {
        if (!p.isAlive() || !p.curePoison()) return "No poison to cure. Antidote kept.";
        p.removeItem(this); return "Poison cured.";
    }
}
