package dungeon.swing;

import dungeon.game.Game;
import dungeon.game.Player;
import dungeon.skill.PendingSkillEffect;
import dungeon.skill.Skill;
import dungeon.skill.TacticalSkill;
import dungeon.swing.render.UiTheme;

/** Read-only skill status helper for the GUI. Never mutates game state. */
public final class SkillStatusView {

    public enum State { READY, ACTIVE, COOLDOWN, NO_MANA, NO_TARGET, UNEQUIPPED, BLOCKED }

    public record Status(State state, String text) {
        public boolean usable() {
            return state == State.READY;
        }
    }

    public static java.awt.Color color(Status status) {
        return switch(status.state()) {
            case READY -> UiTheme.ACCENT_GREEN;
            case ACTIVE -> UiTheme.ACCENT_CYAN;
            case COOLDOWN -> UiTheme.ACCENT_GOLD;
            case NO_MANA -> UiTheme.ACCENT_RED;
            default -> UiTheme.TEXT_MUTED;
        };
    }

    private SkillStatusView() {
    }

    /** Returns the 1..4 hotkey slot if the skill is equipped, otherwise 0. */
    public static int key(Player player, Skill skill) {
        if (player == null || skill == null) {
            return 0;
        }
        return player.getEquippedSkillSlot(skill) + 1;
    }

    public static Status status(Game game, Skill skill) {
        Player player = game.getPlayer();
        if (key(player, skill) == 0) {
            return new Status(State.UNEQUIPPED, "Not equipped");
        }
        if (!player.isAlive() || game.isGameOver()) {
            return new Status(State.BLOCKED, "Unavailable");
        }

        TacticalSkill tactical = skill instanceof TacticalSkill t ? t : null;
        boolean isBrace = tactical != null && tactical.getEffect() == TacticalSkill.Effect.BRACE;
        PendingSkillEffect pending = player.getPendingSkillEffect();
        boolean samePending = pending != null && pending.getSkill().getId().equals(skill.getId());

        if (samePending || (isBrace && player.getBracePower() > 0)) {
            return new Status(State.ACTIVE, "Active");
        }
        if (pending != null && tactical == null) {
            return new Status(State.BLOCKED, "Buff active");
        }

        int cooldown = player.getSkillCooldown(skill, game.getWorldTurn());
        if (cooldown > 0) {
            return new Status(State.COOLDOWN, "CD " + cooldown);
        }
        if (player.getMana() < player.getSkillManaCost(skill)) {
            return new Status(State.NO_MANA, "No mana");
        }
        if (tactical != null && !isBrace && game.getSkillTargets(skill).isEmpty()) {
            return new Status(State.NO_TARGET, "No target");
        }
        return new Status(State.READY, "Ready");
    }
}
