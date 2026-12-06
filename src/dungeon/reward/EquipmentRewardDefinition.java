package dungeon.reward;

import dungeon.game.Player;
import dungeon.item.ItemDefinition;

/**
 * Reward catalog adapter wrapping an {@link ItemDefinition} so equipment chests
 * reuse the exact same RewardGenerator / RewardOffer / RewardOverlayRenderer flow.
 */
public final class EquipmentRewardDefinition implements RewardDefinition {
    private final ItemDefinition itemDefinition;

    public EquipmentRewardDefinition(ItemDefinition itemDefinition) {
        if (itemDefinition == null) {
            throw new IllegalArgumentException("itemDefinition must not be null");
        }
        this.itemDefinition = itemDefinition;
    }

    public ItemDefinition getItemDefinition() {
        return itemDefinition;
    }

    @Override
    public String getId() {
        return itemDefinition.getId();
    }

    @Override
    public String getName() {
        return itemDefinition.getName();
    }

    @Override
    public RewardCategory getCategory() {
        return RewardCategory.EQUIPMENT;
    }

    @Override
    public boolean isEligible(Player player, RewardConfig config) {
        return player != null && player.isAlive();
    }

    @Override
    public RewardCard createCard(RewardRarity rarity, RewardConfig config) {
        return new EquipmentRewardCard(itemDefinition, rarity);
    }
    @Override public RewardCard createCardFor(Player player, RewardRarity rarity, RewardConfig config) {
        return new EquipmentRewardCard(itemDefinition, rarity, player.getItemLevel());
    }
}
