package dungeon;
/** Targeted by Game because inventory items do not own the world. */
public final class Bomb extends Item {
    public Bomb() { this(RewardRarity.NORMAL); }

    public Bomb(RewardRarity rarity) { super("Fire Bomb", '!', "potion", rarity, "bomb"); }

    public int getDamage() { return 10 + 2 * getRarity().ordinal(); }

    public String getSummary() { return getDamage() + " damage to first enemy ahead (range 3)"; }
    public String useFromInventory(Player p) { return "Aim at a visible enemy ahead."; }
}
