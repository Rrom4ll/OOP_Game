package dungeon.item;

import dungeon.game.Player;
import dungeon.reward.RewardRarity;

/** A consumable whose restoration amount is configured independently for each bottle. */
public final class ManaPotion extends Item {
    private final int manaAmount;

    public ManaPotion(String name, char symbol, int manaAmount) {
        this(name, symbol, manaAmount, RewardRarity.NORMAL);
    }

    public ManaPotion(RewardRarity rarity) {
        this(rarity, baseMana(rarity));
    }

    public static int baseMana(RewardRarity rarity) { return 8 + 2 * rarity.ordinal(); }

    public ManaPotion(RewardRarity rarity, int manaAmount) {
        this("Mana Potion", '?', manaAmount, rarity);
    }

    private ManaPotion(String name, char symbol, int manaAmount, RewardRarity rarity) {
        super(name, symbol, "mana_potion", rarity, "potion_mana");
        if (manaAmount <= 0) throw new IllegalArgumentException("Mana restoration must be positive");
        this.manaAmount = manaAmount;
    }

    public int getManaAmount() { return manaAmount; }

    @Override
    public String getSummary() { return "Restores " + manaAmount + " Mana"; }

    @Override
    public String useFromInventory(Player player) {
        if (player.getMana() >= player.getMaxMana()) {
            return "Mana is already full (" + player.getMana() + "/" + player.getMaxMana()
                    + "). " + getName() + " was not consumed.";
        }
        int restored = player.restoreMana(manaAmount);
        if (restored > 0) {
            player.removeItem(this);
            return "Used " + getName() + ". Restored " + restored + " Mana (Mana: "
                    + player.getMana() + "/" + player.getMaxMana() + ").";
        }
        return getName() + " had no effect.";
    }
}
