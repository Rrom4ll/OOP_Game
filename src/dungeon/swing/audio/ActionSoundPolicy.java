package dungeon.swing.audio;

import dungeon.item.Antidote;
import dungeon.item.Bomb;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.swing.ActionOutcome;

import java.util.ArrayList;
import java.util.List;

/**
 * Maps a typed {@link ActionOutcome} to the sound cues that should play immediately.
 *
 * <p>This class is pure: it performs no playback, threading or turn-state changes, and it
 * never inspects log text. Cues are derived only from the outcome's typed fields.
 *
 * <p><b>Shared magic sound:</b> {@link SoundManager.Cue#SURGE} is one shared magic asset. It is
 * not a unique sound per skill. Every skill activation, and the bomb blast, reuses it.
 *
 * <p>Enemy-hit and enemy-strike hurt cues stay at their animation beats. Unaccompanied
 * environmental/poison HP loss is routed separately. A level-up from a
 * non-combat action is emitted here, because those kills get no defeat animation beat.
 *
 * <p>RESET ambience is handled by the controller, so RESET yields no cues.
 */
public final class ActionSoundPolicy {

    private ActionSoundPolicy() {
    }

    /**
     * Returns the cues for an outcome, in play order.
     *
     * @param o the outcome, may be null
     * @return an immutable list; empty when {@code o} is null or has no sound
     */
    public static List<SoundManager.Cue> cuesFor(ActionOutcome o) {
        if (o == null || o.type == null) {
            return List.of();
        }
        List<SoundManager.Cue> cues = new ArrayList<>(3);
        switch (o.type) {
            case MOVED, FLOOR_DESCENDED -> cues.add(SoundManager.Cue.STEP);
            case TURNED_LEFT, TURNED_RIGHT, BUMPED_WALL, DOOR_LOCKED,
                 RISK_PROMPT_OPENED, RISK_DECLINED, REWARD_ACTION ->
                    cues.add(SoundManager.Cue.UI_CLICK);
            case DOOR_UNLOCKED -> cues.add(SoundManager.Cue.DOOR);
            case CHEST_OPENED -> cues.add(SoundManager.Cue.CHEST_OPEN);
            case COMBAT -> {
                if (o.skillActivated) {
                    cues.add(SoundManager.Cue.SURGE);
                } else if (o.armedStrike) {
                    cues.add(SoundManager.Cue.SWORD);
                }
            }
            case INVENTORY_ACTION -> addInventoryCues(o, cues);
            case SKILL_ACTION -> {
                cues.add(SoundManager.Cue.UI_CLICK);
                if (o.skillActivated) {
                    cues.add(SoundManager.Cue.SURGE);
                }
            }
            default -> {
                // No sound. RESET ambience is handled by the controller.
            }
        }
        if (o.type != ActionOutcome.Type.COMBAT && o.afterLevel > o.beforeLevel) {
            cues.add(SoundManager.Cue.LEVEL_UP);
        }
        // Poison/environmental loss with no enemy strike beat. Curse payment is not a hit.
        if (o.afterHp < o.beforeHp && o.totalEnemyDamageTaken == 0 && o.curseHpPaid == 0) {
            cues.add(SoundManager.Cue.PLAYER_HURT);
        }
        return List.copyOf(cues);
    }

    /** A Cleave side-target kill can level up while the primary animated target survives. */
    public static List<SoundManager.Cue> completionCuesFor(ActionOutcome o) {
        return o != null && o.type == ActionOutcome.Type.COMBAT && !o.enemyDefeated && o.afterLevel > o.beforeLevel
                ? List.of(SoundManager.Cue.LEVEL_UP) : List.of();
    }

    private static void addInventoryCues(ActionOutcome o, List<SoundManager.Cue> cues) {
        if (o.weaponChanged || o.armorChanged) {
            cues.add(o.unequipped ? SoundManager.Cue.UI_UNEQUIP : SoundManager.Cue.UI_EQUIP);
            return;
        }
        cues.add(SoundManager.Cue.UI_CLICK);
        if (!o.itemConsumed) {
            return;
        }
        if (o.usedItem instanceof Potion || o.usedItem instanceof ManaPotion || o.usedItem instanceof Antidote) {
            cues.add(SoundManager.Cue.POTION);
        } else if (o.usedItem instanceof Bomb) {
            // Bomb is not combat-animated, so its blast and hit sounds play here.
            cues.add(SoundManager.Cue.SURGE);
            cues.add(SoundManager.Cue.ENEMY_HIT);
        }
    }
}
