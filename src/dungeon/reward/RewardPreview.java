package dungeon.reward;

/**
 * Pure read-only before/after preview of a reward card's effect on the player.
 * Computed without mutating any game or player state.
 */
public record RewardPreview(
        String statLabel,
        String beforeValue,
        String afterValue,
        String deltaText
) {
    public String formatTransition() {
        return beforeValue + " -> " + afterValue;
    }
}
