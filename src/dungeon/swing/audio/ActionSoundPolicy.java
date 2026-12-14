package dungeon.swing.audio;

import dungeon.item.Antidote;
import dungeon.item.Bomb;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.skill.Skill;
import dungeon.skill.TacticalSkill;
import dungeon.swing.ActionOutcome;
import dungeon.swing.audio.SoundManager.Cue;

import java.util.ArrayList;
import java.util.List;

/**
 * Maps a typed {@link ActionOutcome} to the sound cues that should play immediately.
 *
 * <p>This class is pure: it performs no playback, threading or turn-state changes, and it
 * never inspects log text. Cues are derived only from the outcome's typed fields.
 *
 * <p>Skill, chest and merchant cues follow the committed action. Animated hits
 * play at impact, and damage outside a combat animation plays immediately.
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
    public static List<Cue> cuesFor(ActionOutcome o) {
        if (o == null || o.type == null) {
            return List.of();
        }
        List<Cue> cues = new ArrayList<>(3);
        if (o.skillActivated) {
            cues.add(skillCue(o.usedSkill));
        } else {
            switch (o.type) {
                case MOVED, FLOOR_DESCENDED -> cues.add(Cue.STEP);
                case PROJECTILE -> cues.add(switch (o.projectileShot.firearm()) {
                    case REVOLVER -> Cue.REVOLVER;
                    case SNIPER_RIFLE -> Cue.RIFLE;
                    case null -> switch (o.projectileShot.family()) {
                        case ARROW -> Cue.BOW;
                        case BOLT -> Cue.CROSSBOW;
                        default -> Cue.DART;
                    };
                });
                case RELOAD -> cues.add(Cue.RELOAD);
                case TURNED_LEFT, TURNED_RIGHT, BUMPED_WALL, DOOR_LOCKED,
                     RISK_PROMPT_OPENED, RISK_DECLINED, REWARD_ACTION, SKILL_ACTION -> cues.add(Cue.UI_CLICK);
                case DOOR_UNLOCKED -> cues.add(Cue.DOOR);
                case CHEST_OPENED -> cues.add(Cue.CHEST_OPEN);
                case COMBAT -> {
                    if (o.armedStrike) cues.add(Cue.SWORD);
                }
                case INVENTORY_ACTION -> addInventoryCues(o, cues);
                default -> { }
            }
        }
        if (o.tradeAction == ActionOutcome.TradeAction.BUY) cues.add(Cue.BUY);
        if (o.tradeAction == ActionOutcome.TradeAction.SELL) cues.add(Cue.SELL);
        if (o.type != ActionOutcome.Type.COMBAT && o.dragonDamageDealt > 0) {
            cues.add(Cue.DRAGON_HURT);
        }
        if (o.type != ActionOutcome.Type.COMBAT && o.afterLevel > o.beforeLevel) {
            cues.add(Cue.LEVEL_UP);
        }
        // Poison/environmental loss with no enemy strike beat. Curse payment is not a hit.
        if (o.afterHp < o.beforeHp && o.totalEnemyDamageTaken == 0 && o.curseHpPaid == 0) {
            cues.add(Cue.PLAYER_HURT);
        }
        return List.copyOf(cues);
    }

    private static Cue skillCue(Skill skill) {
        if (!(skill instanceof TacticalSkill tactical)) return Cue.SURGE;
        return switch (tactical.getEffect()) {
            case CLEAVE, SHOCKWAVE, SPORE_CLOUD -> Cue.CLEAVE;
            case BRACE -> Cue.BRACE;
            case FROST_BIND, PINNING_SHOT, GRAPPLING_VINE -> Cue.FROST_BIND;
            case FIRE_BOLT -> Cue.FIRE_BOLT;
            case LIFE_DRAIN -> Cue.LIFE_DRAIN;
        };
    }

    /** Plays damage cues when the player's attack reaches its target. */
    public static List<Cue> impactCuesFor(ActionOutcome o) {
        if (o == null || o.type != ActionOutcome.Type.COMBAT || o.enemyDamageDealt <= 0) return List.of();
        if (o.enemyIsDragon) return List.of(Cue.DRAGON_HURT);
        return o.dragonDamageDealt > 0 ? List.of(Cue.ENEMY_HIT, Cue.DRAGON_HURT) : List.of(Cue.ENEMY_HIT);
    }

    /** A Cleave side-target kill can level up while the primary animated target survives. */
    public static List<Cue> completionCuesFor(ActionOutcome o) {
        return o != null && o.type == ActionOutcome.Type.COMBAT && !o.enemyDefeated && o.afterLevel > o.beforeLevel
                ? List.of(Cue.LEVEL_UP) : List.of();
    }

    private static void addInventoryCues(ActionOutcome o, List<Cue> cues) {
        if (o.weaponChanged || o.armorChanged || o.usedItem instanceof dungeon.item.Accessory) {
            cues.add(o.unequipped ? Cue.UI_UNEQUIP : Cue.UI_EQUIP);
            return;
        }
        cues.add(Cue.UI_CLICK);
        if (!o.itemConsumed) {
            return;
        }
        if (o.usedItem instanceof Potion || o.usedItem instanceof ManaPotion || o.usedItem instanceof Antidote) {
            cues.add(Cue.POTION);
        } else if (o.usedItem instanceof Bomb) {
            cues.add(Cue.SURGE);
            if (o.dragonDamageDealt == 0) cues.add(Cue.ENEMY_HIT);
        }
    }
}
