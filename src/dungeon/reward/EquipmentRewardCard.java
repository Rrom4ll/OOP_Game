package dungeon.reward;

import dungeon.game.Player;
import dungeon.item.Armor;
import dungeon.item.EquipmentSlot;
import dungeon.item.Item;
import dungeon.item.ItemDefinition;
import dungeon.item.RangedWeapon;
import dungeon.item.Weapon;

/**
 * Concrete equipment reward card backed by an immutable {@link ItemDefinition}.
 * Shows accurate comparison against currently equipped gear (keeping weapon/armor
 * bonuses separate from permanent base ATK/DEF boosts), and creates a new
 * independent item instance into the player's inventory on claim (never auto-equips).
 */
public final class EquipmentRewardCard extends RewardCard {
    private final ItemDefinition itemDefinition;
    private final int itemLevel;

    public EquipmentRewardCard(ItemDefinition itemDefinition, RewardRarity rarity) {
        this(itemDefinition, rarity, 1);
    }
    public EquipmentRewardCard(ItemDefinition itemDefinition, RewardRarity rarity, int itemLevel) {
        super(
                itemDefinition.getId(),
                itemDefinition.getName(),
                itemDefinition.getDescription(),
                RewardCategory.EQUIPMENT,
                rarity != null ? rarity : RewardRarity.NORMAL,
                itemDefinition.getPower(rarity, itemLevel)
        );
        this.itemDefinition = itemDefinition;
        this.itemLevel = itemLevel;
    }

    public ItemDefinition getItemDefinition() {
        return itemDefinition;
    }
    @Override public String getDescriptionForPlayer(Player player) {
        if (itemDefinition.accessory() != null) return itemDefinition.accessory().description(getMagnitude());
        return "iLv " + itemLevel + ". " + itemDefinition.getDescription();
    }

    public EquipmentSlot getSlot() {
        return itemDefinition.getSlot();
    }

    @Override
    public String getHeadlineDelta() {
        if (itemDefinition.accessory() != null) return itemDefinition.accessory().stat();
        if (itemDefinition.isRanged()) return getMagnitude() + " damage / shot";
        return itemDefinition.getSlot() == EquipmentSlot.WEAPON
                ? "ATK +" + getMagnitude()
                : "DEF +" + getMagnitude();
    }

    @Override
    public RewardPreview preview(Player player) {
        int power = getMagnitude();
        if (itemDefinition.accessory() != null) {
            var current = player.accessory(getSlot());
            return new RewardPreview(getSlot().getLabel(), current == null ? "Empty" : current.kind().stat(),
                    getHeadlineDelta(), getDescriptionForPlayer(player));
        }
        if (itemDefinition.isRanged()) {
            String current = player.getEquippedWeapon() instanceof RangedWeapon gun ? Integer.toString(gun.shotDamage()) : "—";
            return new RewardPreview("Shot damage", current, Integer.toString(power), "Range " + itemDefinition.shotRange());
        }
        if (itemDefinition.getSlot() == EquipmentSlot.WEAPON) {
            Weapon eq = player.getEquippedWeapon();
            int curGear = eq != null ? eq.getAttackBonus() : 0;
            int curTotal = player.getAttack();
            int projectedTotal = player.getBaseAttack() + power;
            int diff = power - curGear;
            String diffText = (diff >= 0 ? "+" : "") + diff + " ATK";
            String label = eq != null
                    ? "Equip vs +" + curGear + " (" + diffText + ")"
                    : "Equip (No Weapon)";
            return new RewardPreview(
                    label,
                    "ATK " + curTotal,
                    "ATK " + projectedTotal,
                    diffText
            );
        } else {
            Armor eq = player.getEquippedArmor();
            int curGear = player.getArmorDefenseBonus();
            int curTotal = player.getDefense();
            int effectiveDefense = player.effectiveArmorDefense(power);
            int projectedTotal = player.getBaseDefense() + effectiveDefense;
            int diff = effectiveDefense - curGear;
            String diffText = (diff >= 0 ? "+" : "") + diff + " DEF";
            String label = eq != null
                    ? "Equip vs +" + curGear + " (" + diffText + ")"
                    : "Equip (No Armor)";
            return new RewardPreview(
                    label,
                    "DEF " + curTotal,
                    "DEF " + projectedTotal,
                    diffText
            );
        }
    }

    public Item createItem() { return itemDefinition.createItem(getRarity(),itemLevel); }

    String receipt(Item created) {
        return "Received ["+getRarity().getLabel()+"] "+created.getName()+" ("+created.getSummary()+").";
    }

    @Override
    String apply(Player player) {
        if (player == null || !player.isAlive()) {
            return "Cannot claim equipment while defeated.";
        }
        Item created=createItem();
        if(!player.addItem(created)) return "Inventory full.";
        return receipt(created);
    }
}
