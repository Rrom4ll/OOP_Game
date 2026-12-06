package dungeon.item;

import dungeon.game.Player;
import dungeon.reward.RewardRarity;

/** Targeted by Game because inventory items do not own the world. */
public final class Bomb extends Item {
    private final int damage;

    public Bomb() { this(RewardRarity.NORMAL); }

    public Bomb(RewardRarity rarity) { this(rarity, baseDamage(rarity)); }

    public static int baseDamage(RewardRarity rarity) { return 10 + 2 * rarity.ordinal(); }

    public Bomb(RewardRarity rarity, int damage) {
        super("Fire Bomb", '!', "potion", rarity, "bomb");
        this.damage = damage;
    }

    public int getDamage() { return damage; }

    public String getSummary() { return getDamage() + " damage to first enemy ahead (range 3)"; }
    public String useFromInventory(Player p) { return "Aim at a visible enemy ahead."; }
}
