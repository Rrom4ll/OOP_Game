package dungeon.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable validation outcome produced by {@link DungeonValidator}, reporting actionable
 * invariant violations alongside computed graph metrics.
 */
public final class DungeonValidationResult {
    private final List<String> violations;
    private final int traversableCells;
    private final int criticalPathLength;
    private final int enemyCount;
    private final int chestCount;
    private final int healingPotionCount;
    private final int manaPotionCount;

    public DungeonValidationResult(
            List<String> violations,
            int traversableCells,
            int criticalPathLength,
            int enemyCount,
            int chestCount,
            int healingPotionCount,
            int manaPotionCount) {
        this.violations = violations == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(violations));
        this.traversableCells = traversableCells;
        this.criticalPathLength = criticalPathLength;
        this.enemyCount = enemyCount;
        this.chestCount = chestCount;
        this.healingPotionCount = healingPotionCount;
        this.manaPotionCount = manaPotionCount;
    }

    public boolean isValid() {
        return violations.isEmpty();
    }

    public List<String> getViolations() {
        return violations;
    }

    public int getTraversableCells() {
        return traversableCells;
    }

    public int getCriticalPathLength() {
        return criticalPathLength;
    }

    public int getEnemyCount() {
        return enemyCount;
    }

    public int getChestCount() {
        return chestCount;
    }

    public int getHealingPotionCount() {
        return healingPotionCount;
    }

    public int getManaPotionCount() {
        return manaPotionCount;
    }

    public String formatSummary() {
        if (isValid()) {
            return "VALID (traversable=" + traversableCells
                    + ", criticalPath=" + criticalPathLength
                    + ", enemies=" + enemyCount
                    + ", chests=" + chestCount
                    + ", hpPotions=" + healingPotionCount
                    + ", manaPotions=" + manaPotionCount + ")";
        }
        return "INVALID (" + violations.size() + " violation(s)): " + String.join("; ", violations);
    }
}
