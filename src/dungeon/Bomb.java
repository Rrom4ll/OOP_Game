package dungeon;
/** Targeted by Game because inventory items do not own the world. */
public final class Bomb extends Item {
    public static final int DAMAGE = 10;
    public Bomb() { super("Fire Bomb", '!', "potion", RewardRarity.NORMAL, "bomb"); }
    public String getSummary() { return "10 damage to first enemy ahead (range 3)"; }
    public String useFromInventory(Player p) { return "Aim at a visible enemy ahead."; }
}
