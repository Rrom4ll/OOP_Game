package dungeon.reward;

import dungeon.game.Player;
import dungeon.skill.Skill;
import dungeon.skill.TacticalSkill;

/**
 * Reward catalog adapter wrapping an immutable {@link Skill} for Skill Chests.
 * Skill Chests bypass regular minimum-level requirements and allow already-learned
 * skills so duplicates upgrade existing skill power by +half incoming card base.
 */
public final class SkillRewardDefinition implements RewardDefinition {
    private final Skill skill;

    public SkillRewardDefinition(Skill skill) {
        if (skill == null) {
            throw new IllegalArgumentException("skill must not be null");
        }
        this.skill = skill;
    }

    public Skill getSkill() {
        return skill;
    }

    @Override
    public String getId() {
        return "skill_" + skill.getId();
    }

    @Override
    public String getName() {
        return skill.getName();
    }

    @Override
    public RewardCategory getCategory() {
        return RewardCategory.SKILL;
    }

    @Override
    public boolean isEligible(Player player, RewardConfig config) {
        return player != null && player.isAlive()
                && (!(skill instanceof TacticalSkill tactical) || player.getFloorNumber() >= tactical.getChestFloor());
    }

    @Override
    public RewardCard createCard(RewardRarity rarity, RewardConfig config) {
        RewardRarity resolved = rarity != null ? rarity : RewardRarity.NORMAL;
        RewardConfig cfg = config != null ? config : RewardConfig.DEFAULT;
        int scaledBase = cfg.getSkillPowerForRarity(skill, resolved);
        return new SkillRewardCard(skill, resolved, scaledBase);
    }
}
