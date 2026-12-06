package dungeon.reward;

import dungeon.game.Player;

/** A Rare-only choice; rarity is still rolled once, with no forced slot-card rolls. */
public final class SkillSlotRewardDefinition implements RewardDefinition {
    public String getId() { return "status_skill_slot"; }
    public String getName() { return "Skill Slot"; }
    public RewardCategory getCategory() { return RewardCategory.STATUS; }
    public boolean isEligible(Player p, RewardConfig c) { return p != null && p.isAlive() && p.getLevel() >= 3 && p.getSkillCapacity() < 4; }
    public boolean supportsRarity(RewardRarity r) { return r == RewardRarity.RARE; }
    public int selectionWeight(Player p) { return 3; }
    public RewardCard createCard(RewardRarity r, RewardConfig c) {
        return new RewardCard(getId(), getName(), "One extra equipped skill. Maximum four slots.", RewardCategory.STATUS, RewardRarity.RARE, 1) {
            public String getHeadlineDelta() { return "+1 Slot"; }
            public RewardPreview preview(Player p) { return new RewardPreview("Skill capacity", "" + p.getSkillCapacity(), "" + Math.min(4, p.getSkillCapacity() + 1), "+1 Slot"); }
            String apply(Player p) { return p.unlockSkillSlot() ? "Unlocked one skill slot (" + p.getSkillCapacity() + "/4)." : "Skill slots already full."; }
        };
    }
}
