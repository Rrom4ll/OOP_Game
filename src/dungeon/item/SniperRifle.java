package dungeon.item;

import dungeon.reward.RewardRarity;

public final class SniperRifle extends Firearm {
    public SniperRifle(int shotDamage, RewardRarity rarity, int itemLevel) {
        super(Model.SNIPER_RIFLE, shotDamage, rarity, itemLevel);
    }
}
