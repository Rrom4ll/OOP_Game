package dungeon.reward;

import dungeon.game.Player;

/**
 * Reusable catalog definition for a reward entry.
 * Future equipment and skill definitions implement this same contract so
 * RewardGenerator, RewardOffer, and RewardOverlayRenderer work unchanged.
 */
public interface RewardDefinition {
    String getId();
    String getName();
    RewardCategory getCategory();
    boolean isEligible(Player player, RewardConfig config);
    RewardCard createCard(RewardRarity rarity, RewardConfig config);
    default RewardCard createCardFor(Player player, RewardRarity rarity, RewardConfig config) { return createCard(rarity, config); }
    default boolean supportsRarity(RewardRarity rarity) { return true; }
    default int selectionWeight(Player player) { return 1; }
}
