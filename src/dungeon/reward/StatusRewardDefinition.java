package dungeon.reward;

import dungeon.game.Player;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Catalog definition for one status reward stat with per-rarity values.
 */
public final class StatusRewardDefinition implements RewardDefinition {
    private final String id;
    private final String name;
    private final String description;
    private final StatusStatType statType;
    private final Map<RewardRarity, Integer> valuesByRarity;

    public StatusRewardDefinition(
            String id,
            String name,
            String description,
            StatusStatType statType,
            int normalValue,
            int rareValue,
            int epicValue,
            int legendaryValue) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.statType = statType;
        EnumMap<RewardRarity, Integer> values = new EnumMap<>(RewardRarity.class);
        values.put(RewardRarity.NORMAL, normalValue);
        values.put(RewardRarity.RARE, rareValue);
        values.put(RewardRarity.EPIC, epicValue);
        values.put(RewardRarity.LEGENDARY, legendaryValue);
        this.valuesByRarity = Collections.unmodifiableMap(values);
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public StatusStatType getStatType() {
        return statType;
    }

    @Override
    public RewardCategory getCategory() {
        return RewardCategory.STATUS;
    }

    public int getValueForRarity(RewardRarity rarity) {
        if (rarity == null) {
            return valuesByRarity.get(RewardRarity.NORMAL);
        }
        return valuesByRarity.getOrDefault(rarity, valuesByRarity.get(RewardRarity.NORMAL));
    }

    @Override
    public boolean isEligible(Player player, RewardConfig config) {
        if (player == null || !player.isAlive()) {
            return false;
        }
        switch (statType) {
            case HEAL_HP:
                return player.getHp() < player.getMaxHp();
            case RESTORE_MANA:
                return player.getMana() < player.getMaxMana();
            case EXP_BONUS:
                int cap = config != null ? config.getMaxExpBonusPercent() : player.getMaxExpBonusPercent();
                return player.getExpBonusPercent() < cap;
            default:
                return true;
        }
    }

    @Override
    public RewardCard createCard(RewardRarity rarity, RewardConfig config) {
        RewardRarity resolved = rarity != null ? rarity : RewardRarity.NORMAL;
        return new StatusRewardCard(
                id,
                name,
                description,
                resolved,
                statType,
                getValueForRarity(resolved)
        );
    }
}
