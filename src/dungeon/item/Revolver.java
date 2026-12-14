package dungeon.item;

import dungeon.reward.RewardRarity;

public final class Revolver extends Firearm {
    public static final int CAPACITY = Model.REVOLVER.capacity();
    public static final int RANGE = Model.REVOLVER.range();

    public Revolver(int shotDamage, RewardRarity rarity, int itemLevel) {
        super(Model.REVOLVER, shotDamage, rarity, itemLevel);
    }
}
