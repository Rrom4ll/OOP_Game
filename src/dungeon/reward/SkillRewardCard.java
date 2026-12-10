package dungeon.reward;

import dungeon.game.Player;
import dungeon.skill.AttackBoostSkill;
import dungeon.skill.Skill;
import dungeon.skill.SkillProgress;
import dungeon.skill.TacticalSkill;

/**
 * Concrete Skill Chest reward card backed by an immutable {@link Skill} definition
 * and rarity-scaled base power.
 *
 * - If unlearned: teaches the skill immediately with 0 WP cost (Mana cost on cast unchanged).
 * - If already learned: upgrades existing per-player power by HALF of this card's
 *   original base power (including card rarity), non-compounding, stored in exact half-units.
 * - Never calls the regular WP purchase path and never mutates the shared Skill definition.
 */
public final class SkillRewardCard extends RewardCard {
    private final Skill skill;

    public SkillRewardCard(Skill skill, RewardRarity rarity, int cardBasePower) {
        super(
                "skill_" + skill.getId(),
                skill.getName(),
                effectText(skill),
                RewardCategory.SKILL,
                rarity != null ? rarity : RewardRarity.NORMAL,
                Math.max(1, cardBasePower)
        );
        this.skill = skill;
    }

    public Skill getSkill() {
        return skill;
    }

    public int getCardBasePower() {
        return getMagnitude();
    }

    /** Half of this incoming card's base power expressed in half-units (exact integer). */
    public int getDuplicateBonusHalves() {
        return getMagnitude();
    }

    @Override
    public String getHeadlineDelta() {
        return skill.getPowerLabel() + " +" + getCardBasePower();
    }

    @Override
    public String getHeadlineDeltaForPlayer(Player player) {
        if (player != null && player.hasLearnedSkill(skill)) {
            return skill.getPowerLabel() + " " + preview(player).deltaText();
        }
        return getHeadlineDelta();
    }

    @Override
    public String getDescriptionForPlayer(Player player) {
        return effectText(skill);
    }

    public String getManaLabel(Player player) {
        int mana = player == null ? skill.getManaCost() : player.getSkillManaCost(skill);
        return mana + " Mana";
    }

    private static String effectText(Skill skill) {
        if (skill instanceof AttackBoostSkill) return "Boosts your next basic attack.";
        if (!(skill instanceof TacticalSkill tactical)) return skill.getDescription();
        return switch (tactical.getEffect()) {
            case CLEAVE -> "Strikes three tiles ahead.";
            case BRACE -> "Reduces damage from the next hit.";
            case FROST_BIND -> "Roots a visible enemy ahead.";
            case FIRE_BOLT -> "Hits the first visible enemy ahead.";
            case LIFE_DRAIN -> "Deals damage and heals you for half.";
            case PINNING_SHOT -> "Hits the first enemy ahead and roots it for 2 turns.";
            case SHOCKWAVE -> "Hits the four tiles directly around you.";
            case GRAPPLING_VINE -> "Hits and pulls a mobile enemy one tile closer.";
            case SPORE_CLOUD -> "Poisons enemies on the marked tiles for 3 turns.";
        };
    }

    @Override
    public RewardPreview preview(Player player) {
        int cardBase = getCardBasePower();
        if (player != null && player.hasLearnedSkill(skill)) {
            SkillProgress progress = player.getSkillProgress(skill);
            int beforeHalves = progress.getCurrentPowerHalves();
            int deltaHalves = getDuplicateBonusHalves();
            int afterHalves = beforeHalves + deltaHalves;
            String beforeStr = "+" + SkillProgress.formatHalves(beforeHalves);
            String afterStr = "+" + SkillProgress.formatHalves(afterHalves);
            String deltaStr = "+" + SkillProgress.formatHalves(deltaHalves);
            return new RewardPreview(
                    "Upgrade (" + deltaStr + " " + skill.getPowerLabel() + ", " + player.getSkillManaCost(skill) + " Mana)",
                    beforeStr + " " + skill.getPowerLabel(),
                    afterStr + " " + skill.getPowerLabel(),
                    deltaStr
            );
        }
        return new RewardPreview(
                getManaLabel(player),
                "Locked",
                "+" + cardBase + " " + skill.getPowerLabel(),
                "0 WP"
        );
    }

    @Override
    String apply(Player player) {
        if (player == null || !player.isAlive()) {
            return "Cannot claim skill while defeated.";
        }
        return player.acquireOrUpgradeSkillFromChest(skill, getRarity(), getCardBasePower());
    }
}
