package dungeon.reward;

import dungeon.game.Player;

/**
 * Concrete Phase 1 status reward card for one of the seven {@link StatusStatType}s.
 */
public final class StatusRewardCard extends RewardCard {
    private final StatusStatType statType;

    public StatusRewardCard(
            String definitionId,
            String title,
            String description,
            RewardRarity rarity,
            StatusStatType statType,
            int magnitude) {
        super(definitionId, title, description, RewardCategory.STATUS, rarity, magnitude);
        this.statType = statType;
    }

    public StatusStatType getStatType() {
        return statType;
    }

    @Override
    public String getHeadlineDelta() {
        return statType == StatusStatType.EXP_BONUS
                ? "+" + getMagnitude() + "%"
                : "+" + getMagnitude();
    }

    @Override
    public RewardPreview preview(Player player) {
        int mag = getMagnitude();
        switch (statType) {
            case MAX_HP:
                return new RewardPreview(
                        "Max HP",
                        String.valueOf(player.getMaxHp()),
                        String.valueOf(player.getMaxHp() + mag),
                        "+" + mag
                );
            case HEAL_HP: {
                int after = Math.min(player.getMaxHp(), player.getHp() + mag);
                int actual = Math.max(0, after - player.getHp());
                return new RewardPreview(
                        "HP",
                        player.getHp() + "/" + player.getMaxHp(),
                        after + "/" + player.getMaxHp(),
                        "+" + actual
                );
            }
            case MAX_MANA:
                return new RewardPreview(
                        "Max Mana",
                        String.valueOf(player.getMaxMana()),
                        String.valueOf(player.getMaxMana() + mag),
                        "+" + mag
                );
            case RESTORE_MANA: {
                int after = Math.min(player.getMaxMana(), player.getMana() + mag);
                int actual = Math.max(0, after - player.getMana());
                return new RewardPreview(
                        "Mana",
                        player.getMana() + "/" + player.getMaxMana(),
                        after + "/" + player.getMaxMana(),
                        "+" + actual
                );
            }
            case BASE_ATK:
                if (player.getWeaponAttackBonus() > 0) {
                    return new RewardPreview(
                            "ATK (Base/Total)",
                            player.getBaseAttack() + "/" + player.getAttack(),
                            (player.getBaseAttack() + mag) + "/" + (player.getAttack() + mag),
                            "+" + mag
                    );
                }
                return new RewardPreview(
                        "Base ATK",
                        String.valueOf(player.getBaseAttack()),
                        String.valueOf(player.getBaseAttack() + mag),
                        "+" + mag
                );
            case BASE_DEF:
                if (player.getArmorDefenseBonus() > 0) {
                    return new RewardPreview(
                            "DEF (Base/Total)",
                            player.getBaseDefense() + "/" + player.getDefense(),
                            (player.getBaseDefense() + mag) + "/" + (player.getDefense() + mag),
                            "+" + mag
                    );
                }
                return new RewardPreview(
                        "Base DEF",
                        String.valueOf(player.getBaseDefense()),
                        String.valueOf(player.getBaseDefense() + mag),
                        "+" + mag
                );
            case EXP_BONUS: {
                int beforePct = player.getExpMultiplierPercent();
                int cappedAfterBonus = Math.min(player.getMaxExpBonusPercent(), player.getExpBonusPercent() + mag);
                int afterPct = 100 + cappedAfterBonus;
                int actual = Math.max(0, afterPct - beforePct);
                return new RewardPreview(
                        "EXP Rate",
                        beforePct + "%",
                        afterPct + "%",
                        "+" + actual + "%"
                );
            }
            default:
                return new RewardPreview(getTitle(), "-", "-", getHeadlineDelta());
        }
    }

    @Override
    String apply(Player player) {
        if (player == null || !player.isAlive()) {
            return "Cannot apply reward while defeated.";
        }
        int mag = getMagnitude();
        switch (statType) {
            case MAX_HP: {
                int before = player.getMaxHp();
                int added = player.increaseMaxHp(mag);
                return "Max HP +" + added + " (" + before + " -> " + player.getMaxHp()
                        + ", HP " + player.getHp() + "/" + player.getMaxHp() + ").";
            }
            case HEAL_HP: {
                int before = player.getHp();
                int healed = player.heal(mag);
                return "Restored +" + healed + " HP (" + before + " -> " + player.getHp()
                        + "/" + player.getMaxHp() + ").";
            }
            case MAX_MANA: {
                int before = player.getMaxMana();
                int added = player.increaseMaxMana(mag);
                return "Max Mana +" + added + " (" + before + " -> " + player.getMaxMana()
                        + ", Mana " + player.getMana() + "/" + player.getMaxMana() + ").";
            }
            case RESTORE_MANA: {
                int before = player.getMana();
                int restored = player.restoreMana(mag);
                return "Restored +" + restored + " Mana (" + before + " -> " + player.getMana()
                        + "/" + player.getMaxMana() + ").";
            }
            case BASE_ATK: {
                int beforeBase = player.getBaseAttack();
                int added = player.addBaseAttack(mag);
                return "Base ATK +" + added + " (" + beforeBase + " -> " + player.getBaseAttack()
                        + ", Total ATK " + player.getAttack() + ").";
            }
            case BASE_DEF: {
                int beforeBase = player.getBaseDefense();
                int added = player.addBaseDefense(mag);
                return "Base DEF +" + added + " (" + beforeBase + " -> " + player.getBaseDefense()
                        + ", Total DEF " + player.getDefense() + ").";
            }
            case EXP_BONUS: {
                int beforePct = player.getExpMultiplierPercent();
                int added = player.addExpBonusPercent(mag);
                return "EXP Rate +" + added + "% (" + beforePct + "% -> "
                        + player.getExpMultiplierPercent() + "% for future EXP).";
            }
            default:
                return "Applied " + getTitle() + ".";
        }
    }
}
