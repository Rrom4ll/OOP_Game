package dungeon.reward;

import dungeon.game.Player;

/**
 * Base abstraction for a rolled reward card (status in Phase 1; equipment and
 * skill cards in later phases).
 *
 * Read-only getters and {@link #preview(Player)} are public for UI renderers;
 * {@link #apply(Player)} is package-private so only authoritative core reward
 * resolution in {@link Game} / {@link RewardOffer} can grant effects.
 */
public abstract class RewardCard {
    private final String definitionId;
    private final String title;
    private final String description;
    private final RewardCategory category;
    private final RewardRarity rarity;
    private final int magnitude;

    protected RewardCard(
            String definitionId,
            String title,
            String description,
            RewardCategory category,
            RewardRarity rarity,
            int magnitude) {
        this.definitionId = definitionId;
        this.title = title;
        this.description = description;
        this.category = category;
        this.rarity = rarity;
        this.magnitude = magnitude;
    }

    public String getDefinitionId() {
        return definitionId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public RewardCategory getCategory() {
        return category;
    }

    public RewardRarity getRarity() {
        return rarity;
    }

    public int getMagnitude() {
        return magnitude;
    }

    /** Short headline value such as "+8" or "+20%". */
    public abstract String getHeadlineDelta();

    /**
     * Player-aware short headline value for revealed card UI and reveal/select logs.
     * Defaults to {@link #getHeadlineDelta()}; skill cards override this so duplicate
     * upgrades prominently display the actual half-base gain instead of raw incoming base.
     */
    public String getHeadlineDeltaForPlayer(Player player) {
        return getHeadlineDelta();
    }

    /** Player-aware card body text (defaults to static description). */
    public String getDescriptionForPlayer(Player player) {
        return description;
    }

    /** Pure read-only before/after preview; must never mutate Player state. */
    public abstract RewardPreview preview(Player player);

    /** Package-private authoritative application invoked only once on claim. */
    abstract String apply(Player player);
}
