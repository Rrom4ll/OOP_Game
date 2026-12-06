package dungeon;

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
                "Learn free (0 WP). Uses " + skill.getManaCost() + " Mana.",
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
        if (player != null && player.hasLearnedSkill(skill)) {
            String halfText = SkillProgress.formatHalves(getDuplicateBonusHalves());
            return "Duplicate upgrade: +" + halfText + " " + skill.getPowerLabel() + ". Costs " + player.getSkillManaCost(skill) + " Mana to use.";
        }
        if (skill instanceof TacticalSkill) return "Learn free (0 WP). Power " + getCardBasePower() + ". " + skill.getDescription()
                + " Costs " + (player == null ? skill.getManaCost() : player.getSkillManaCost(skill)) + " Mana."
                + (player != null && player.getEquippedSkillIds().size() >= player.getSkillCapacity() ? " Slots full: select it in Skills and press a slot number." : "");
        return "Learn free (0 WP). +" + getCardBasePower() + " ATK next hit (" + skill.getManaCost() + " Mana).";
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
                "Learn Free (" + skill.getManaCost() + " Mana)",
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
