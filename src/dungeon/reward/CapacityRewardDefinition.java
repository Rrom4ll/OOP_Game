package dungeon.reward;

import dungeon.game.InventoryPolicy;
import dungeon.game.Player;

import java.util.Locale;

/** Run-long bag growth. A null category means every storage category; keys remain exempt. */
public final class CapacityRewardDefinition implements RewardDefinition {
    private final InventoryPolicy.Category category;

    public CapacityRewardDefinition(InventoryPolicy.Category category) {
        if (category == InventoryPolicy.Category.KEY) {
            throw new IllegalArgumentException("Keys never use bag capacity");
        }
        this.category = category;
    }

    public String getId() {
        return "status_capacity_" + (category == null ? "all" : category.name().toLowerCase(Locale.ROOT));
    }

    public static boolean isCapacityCard(RewardCard card) {
        return card.getDefinitionId().startsWith("status_capacity_");
    }

    public String getName() {
        String prefix;
        if (category == null) {
            prefix = "All Bag";
        } else if (category == InventoryPolicy.Category.WEAPON) {
            prefix = "Weapon";
        } else if (category == InventoryPolicy.Category.ARMOR) {
            prefix = "Armor";
        } else {
            prefix = "Consumable";
        }
        return prefix + " Capacity";
    }

    public RewardCategory getCategory() {
        return RewardCategory.STATUS;
    }

    public boolean isEligible(Player p, RewardConfig config) {
        return p != null && p.isAlive();
    }

    public boolean supportsRarity(RewardRarity rarity) {
        return category != null || rarity != RewardRarity.NORMAL;
    }

    public RewardCard createCard(RewardRarity rarity, RewardConfig config) {
        int amount = rarity.ordinal() + 1;
        String description = category == null
                ? "Adds slots to weapons, armor, and consumables."
                : switch (category) {
                    case WEAPON -> "Adds room for extra weapons.";
                    case ARMOR -> "Adds room for extra armor.";
                    case CONSUMABLE -> "Adds room for extra consumables.";
                    case AMMUNITION -> "Adds room for extra rounds and darts.";
                    case ACCESSORY -> "Adds room for accessories.";
                    case KEY -> throw new IllegalStateException("Keys do not use slots");
                };
        return new RewardCard(getId(), getName(), description, RewardCategory.STATUS, rarity, amount) {
            public String getHeadlineDelta() {
                return "+" + amount + (amount == 1 ? " Slot" : " Slots") + (category == null ? " Each" : "");
            }

            public RewardPreview preview(Player p) {
                return new RewardPreview(
                        category == null ? "All bag slots" : "Bag slots",
                        capacityText(p, 0),
                        capacityText(p, amount),
                        getHeadlineDelta());
            }

            String apply(Player p) {
                if (p == null || !p.isAlive()) {
                    return "Cannot upgrade while defeated.";
                }
                for (InventoryPolicy.Category c : InventoryPolicy.Category.values()) {
                    if (c != InventoryPolicy.Category.KEY && c != InventoryPolicy.Category.ACCESSORY && (category == null || c == category)) {
                        p.increaseInventoryCapacity(c, amount);
                    }
                }
                return category == null
                        ? getHeadlineDelta() + " for weapons, armor, and consumables."
                        : getName() + " " + getHeadlineDelta() + ".";
            }
        };
    }

    private String capacityText(Player p, int add) {
        if (category != null) {
            return Long.toString((long) p.getInventoryCapacity(category) + add);
        }
        return "Weapons " + ((long) p.getInventoryCapacity(InventoryPolicy.Category.WEAPON) + add)
                + ", Armor " + ((long) p.getInventoryCapacity(InventoryPolicy.Category.ARMOR) + add)
                + ", Consumables " + ((long) p.getInventoryCapacity(InventoryPolicy.Category.CONSUMABLE) + add);
    }
}
