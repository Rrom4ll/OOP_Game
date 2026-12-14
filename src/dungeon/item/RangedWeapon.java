package dungeon.item;

import dungeon.game.Player;
import dungeon.reward.RewardRarity;

import java.util.List;

/** An equipped weapon fired with V and supplied by the ammunition pouch. */
public abstract class RangedWeapon extends Weapon {
    private final int shotDamage;
    private final int shotRange;
    private final Ammunition.Family ammoFamily;

    protected RangedWeapon(String id, String title, int damage, int range, Ammunition.Family family,
                           RewardRarity rarity, int itemLevel) {
        super(title, 'W', 0, rarity, WeaponTrait.STANDARD, itemLevel, id);
        shotDamage = damage;
        shotRange = range;
        ammoFamily = family;
    }

    public int shotDamage() { return shotDamage; }
    public int shotRange() { return shotRange; }
    public Ammunition.Family ammoFamily() { return ammoFamily; }
    public abstract boolean requiresReload();
    public abstract RangedWeapon copy();

    public List<Ammunition.Effect> loadedRounds() { return List.of(); }
    public int loadedCount() { return loadedRounds().size(); }

    @Override
    public String getSummary() {
        return shotDamage + " damage | Range " + shotRange;
    }

    @Override
    public String useFromInventory(Player player) {
        if (player.getEquippedWeapon() == this) {
            player.equipWeapon(null);
            return "Unequipped " + getName() + ".";
        }
        if (!player.equipWeapon(this)) return "Weapon slots are full.";
        return "Equipped " + getName() + ". W fires at a target" + (requiresReload() ? ", R reload." : ".");
    }
}
