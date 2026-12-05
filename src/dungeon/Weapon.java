package dungeon;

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
        super(name, symbol, "sword", rarity);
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
        player.equipWeapon(this);
        return "Equipped " + getName() + " (ATK +" + attackBonus + ", total ATK " + player.getAttack() + ").";
    }
}
