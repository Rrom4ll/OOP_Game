package dungeon.item;

import dungeon.game.Player;
import dungeon.reward.RewardRarity;

public class Weapon extends Item {
    private final int attackBonus;
    private final WeaponTrait trait;
    private final int itemLevel;

    public Weapon(String name, char symbol, int attackBonus) {
        this(name, symbol, attackBonus, RewardRarity.NORMAL);
    }

    public Weapon(String name, char symbol, int attackBonus, RewardRarity rarity) {
        this(name, symbol, attackBonus, rarity, WeaponTrait.STANDARD, 1);
    }
    public Weapon(String name, char symbol, int attackBonus, RewardRarity rarity, WeaponTrait trait, int itemLevel) {
        this(name, symbol, attackBonus, rarity, trait, itemLevel, switch (trait) {
            case DAGGER -> "equip_dagger";
            case SPEAR -> "equip_spear";
            case HEAVY -> "equip_axe";
            case FOCUS -> "equip_staff";
            default -> "equip_iron_sword";
        });
    }
    public Weapon(String name, char symbol, int attackBonus, RewardRarity rarity, WeaponTrait trait, int itemLevel, String artId) {
        super(name, symbol, "sword", rarity, artId);
        this.attackBonus = attackBonus;
        this.trait = trait;
        this.itemLevel = itemLevel;
    }
    public WeaponTrait getTrait() { return trait; }
    public int getItemLevel() { return itemLevel; }
    public int getRange() { return trait == WeaponTrait.SPEAR ? 2 : 1; }

    public int getAttackBonus() {
        return attackBonus;
    }

    @Override
    public String getSummary() {
        return (getRarity() == RewardRarity.NORMAL
                ? "ATK +" + attackBonus
                : getRarity().getLabel() + " | ATK +" + attackBonus)
                + (itemLevel > 1 ? " | iLv " + itemLevel : "")
                + (trait == WeaponTrait.STANDARD ? "" : " | " + trait.getLabel());
    }

    @Override
    public String useFromInventory(Player player) {
        if (player.getEquippedWeapon() == this) {
            player.equipWeapon(null);
            return "Unequipped " + getName() + " (total ATK " + player.getAttack() + ").";
        }
        if (!player.equipWeapon(this)) return "Inventory full. Cannot equip " + getName() + ".";
        return "Equipped " + getName() + " (ATK +" + attackBonus + ", total ATK " + player.getAttack() + ").";
    }
}
