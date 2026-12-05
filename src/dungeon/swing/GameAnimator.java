package dungeon.swing;

import dungeon.ChestType;
import dungeon.Direction;
import dungeon.Game;
import dungeon.GameMode;
import dungeon.Player;

import java.awt.Color;

/**
 * Drives independent animated camera pose, phased combat beats, floating damage numbers,
 * HUD stat staging (so player HP updates at the counterattack beat, never before),
 * and deferred Victory / Game Over overlay timing.
 *
 * View-only animation state: never alters core {@link Game} domain rules or reapplies damage.
 */
public final class GameAnimator {

    public static final double STEP_DURATION = 0.16;
    public static final double TURN_DURATION = 0.18;
    public static final double BUMP_DURATION = 0.13;
    public static final double UNLOCK_DURATION = 0.18;
    public static final double CHEST_OPEN_DURATION = 0.48;
    public static final double VICTORY_HOLD_DURATION = 0.24;

    // Combat phase durations (seconds)
    public static final double COMBAT_WINDUP_DURATION = 0.16;
    public static final double COMBAT_IMPACT_DURATION = 0.20;
    public static final double COMBAT_DEATH_DURATION = 0.42;
    public static final double COMBAT_LUNGE_DURATION = 0.18;
    public static final double COMBAT_HURT_DURATION = 0.24;
    public static final double COMBAT_FATAL_HURT_DURATION = 0.48;

    private static final double FLOATING_LIFETIME = 1.15;
    private static final double HUD_FLASH_DURATION = 0.55;

    private static final Color COLOR_DAMAGE = new Color(255, 86, 86);
    private static final Color COLOR_EXP = new Color(72, 224, 240);
    private static final Color COLOR_GOLD = new Color(245, 204, 84);
    private static final Color COLOR_HEAL = new Color(88, 228, 134);

    public enum Phase {
        IDLE,
        MOVE_STEP,
        TURN,
        BUMP,
        DOOR_UNLOCK,
        CHEST_OPEN,
        VICTORY_HOLD,
        COMBAT_WINDUP,
        COMBAT_IMPACT,
        COMBAT_ENEMY_DEATH,
        COMBAT_ENEMY_LUNGE,
        COMBAT_PLAYER_HURT
    }

    public interface BeatListener {
        void onEnemyDefeatedBeat(ActionOutcome outcome);
        void onPlayerCounterattackBeat(ActionOutcome outcome);
        void onAnimationSequenceFinished(ActionOutcome outcome);
    }

    private final Presentation presentation;
    private Phase phase = Phase.IDLE;
    private double phaseElapsed = 0.0;
    private double phaseDuration = 0.0;

    // Camera interpolation endpoints
    private double startCamX, startCamY, targetCamX, targetCamY;
    private double startAngle, targetAngle;
    private double bumpDirX, bumpDirY;

    // Active outcome being animated
    private ActionOutcome activeOutcome;
    private BeatListener beatListener;
    private boolean victoryPendingAfterStep = false;

    // Staged HUD values during combat so player HP/EXP/Level update on their visual beats
    private boolean useStagedHud = false;
    private int displayedHp;
    private int displayedMaxHp;
    private int displayedExp;
    private int displayedLevel;
    private int displayedMana, displayedMaxMana, displayedWishdomPoints, displayedPendingAttackBonus;

    // HUD delta badges & flash feedback
    private double hpDamageFlash = 0.0;
    private double hpHealFlash = 0.0;
    private String hpDeltaLabel = null;
    private Color hpDeltaColor = COLOR_DAMAGE;
    private double hpDeltaAge = 0.0;

    // End overlay gating (false while Victory step or fatal Game Over hit plays out)
    private boolean endOverlayReady = false;

    public GameAnimator(Presentation presentation) {
        this.presentation = presentation;
    }

    public void setBeatListener(BeatListener listener) {
        this.beatListener = listener;
    }

    public Presentation getPresentation() {
        return presentation;
    }

    public Phase getPhase() {
        return phase;
    }

    public boolean isAnimating() {
        return phase != Phase.IDLE;
    }

    public boolean isInputLocked() {
        return phase != Phase.IDLE;
    }

    public boolean isEndOverlayReady(Game game) {
        GameMode mode = game.getMode();
        if (mode != GameMode.VICTORY && mode != GameMode.GAME_OVER) {
            return false;
        }
        return endOverlayReady && phase == Phase.IDLE;
    }

    public int getDisplayedHp(Player player) {
        return useStagedHud ? displayedHp : player.getHp();
    }

    public int getDisplayedMaxHp(Player player) {
        return useStagedHud ? displayedMaxHp : player.getMaxHp();
    }

    public int getDisplayedExp(Player player) {
        return useStagedHud ? displayedExp : player.getExp();
    }

    public int getDisplayedLevel(Player player) {
        return useStagedHud ? displayedLevel : player.getLevel();
    }

    public int getDisplayedExpThreshold(Player player) {
        int lv = getDisplayedLevel(player);
        return 10 + 5 * (lv - 1);
    }

    public int getDisplayedMana(Player player) {
        return useStagedHud ? displayedMana : player.getMana();
    }

    public int getDisplayedMaxMana(Player player) {
        return useStagedHud ? displayedMaxMana : player.getMaxMana();
    }

    public int getDisplayedWishdomPoints(Player player) {
        return useStagedHud ? displayedWishdomPoints : player.getWishdomPoints();
    }

    public int getDisplayedPendingAttackBonus(Player player) {
        return useStagedHud ? displayedPendingAttackBonus : player.getPendingAttackBonus();
    }

    public double getHpDamageFlash() {
        return hpDamageFlash;
    }

    public double getHpHealFlash() {
        return hpHealFlash;
    }

    public String getHpDeltaLabel() {
        return hpDeltaLabel;
    }

    public Color getHpDeltaColor() {
        return hpDeltaColor;
    }

    public double getHpDeltaOpacity() {
        if (hpDeltaLabel == null) {
            return 0.0;
        }
        double rem = 1.2 - hpDeltaAge;
        return Math.max(0.0, Math.min(1.0, rem / 0.4));
    }

    public void syncImmediately(Game game) {
        Player p = game.getPlayer();
        presentation.cameraX = p.getX() + 0.5;
        presentation.cameraY = p.getY() + 0.5;
        presentation.cameraAngle = angleFor(p.getDirection());
        presentation.walkBob = 0.0;
        presentation.swordSwing = -1.0;
        presentation.playerHurt = 0.0;
        presentation.combatEnemy = null;
        presentation.chestBurst = null;
        presentation.floatingText = null;
        presentation.floatingAge = 0.0;
        presentation.floatingWorldX = -1;
        presentation.floatingWorldY = -1;

        phase = Phase.IDLE;
        phaseElapsed = 0.0;
        phaseDuration = 0.0;
        activeOutcome = null;
        victoryPendingAfterStep = false;
        useStagedHud = false;
        displayedHp = p.getHp();
        displayedMaxHp = p.getMaxHp();
        displayedExp = p.getExp();
        displayedLevel = p.getLevel();
        displayedMana = p.getMana();
        displayedMaxMana = p.getMaxMana();
        displayedWishdomPoints = p.getWishdomPoints();
        displayedPendingAttackBonus = p.getPendingAttackBonus();
        hpDamageFlash = 0.0;
        hpHealFlash = 0.0;
        hpDeltaLabel = null;
        hpDeltaAge = 0.0;
        endOverlayReady = (game.getMode() == GameMode.VICTORY || game.getMode() == GameMode.GAME_OVER);
    }

    public void triggerHealFeedback(int restoredHp) {
        if (restoredHp <= 0) {
            return;
        }
        hpHealFlash = 1.0;
        hpDeltaLabel = "+" + restoredHp + " HP";
        hpDeltaColor = COLOR_HEAL;
        hpDeltaAge = 0.0;
    }

    public void startOutcome(ActionOutcome outcome, Game game) {
        if (outcome == null) {
            return;
        }
        switch (outcome.type) {
            case RESET:
                syncImmediately(game);
                break;

            case MOVED:
                startMove(outcome);
                break;

            case TURNED_LEFT:
            case TURNED_RIGHT:
                startTurn(outcome);
                break;

            case BUMPED_WALL:
            case DOOR_LOCKED:
                startBump(outcome);
                break;

            case DOOR_UNLOCKED:
                startDoorUnlock(outcome);
                break;

            case CHEST_OPENED:
                startChestOpen(outcome);
                break;

            case COMBAT:
                startCombat(outcome);
                break;

            case INVENTORY_ACTION:
            case REWARD_ACTION:
                if (outcome.hpHealed > 0) {
                    triggerHealFeedback(outcome.hpHealed);
                }
                break;

            default:
                break;
        }
    }

    private void startMove(ActionOutcome outcome) {
        activeOutcome = outcome;
        startCamX = outcome.beforeX + 0.5;
        startCamY = outcome.beforeY + 0.5;
        targetCamX = outcome.afterX + 0.5;
        targetCamY = outcome.afterY + 0.5;
        presentation.cameraX = startCamX;
        presentation.cameraY = startCamY;
        presentation.cameraAngle = angleFor(outcome.afterDirection);
        presentation.walkBob = 0.0;

        victoryPendingAfterStep = outcome.reachedStairs || outcome.afterMode == GameMode.VICTORY;
        if (victoryPendingAfterStep) {
            endOverlayReady = false;
        }
        enterPhase(Phase.MOVE_STEP, STEP_DURATION);
    }

    private void startTurn(ActionOutcome outcome) {
        activeOutcome = outcome;
        presentation.cameraX = outcome.afterX + 0.5;
        presentation.cameraY = outcome.afterY + 0.5;
        presentation.walkBob = 0.0;
        startAngle = angleFor(outcome.beforeDirection);
        double delta = outcome.type == ActionOutcome.Type.TURNED_RIGHT ? (Math.PI / 2.0) : (-Math.PI / 2.0);
        targetAngle = startAngle + delta;
        presentation.cameraAngle = startAngle;
        enterPhase(Phase.TURN, TURN_DURATION);
    }

    private void startBump(ActionOutcome outcome) {
        activeOutcome = outcome;
        startCamX = outcome.beforeX + 0.5;
        startCamY = outcome.beforeY + 0.5;
        bumpDirX = outcome.beforeDirection.getDx();
        bumpDirY = outcome.beforeDirection.getDy();
        presentation.cameraX = startCamX;
        presentation.cameraY = startCamY;
        presentation.cameraAngle = angleFor(outcome.beforeDirection);
        enterPhase(Phase.BUMP, BUMP_DURATION);
    }

    private void startDoorUnlock(ActionOutcome outcome) {
        activeOutcome = outcome;
        startCamX = outcome.beforeX + 0.5;
        startCamY = outcome.beforeY + 0.5;
        bumpDirX = outcome.beforeDirection.getDx();
        bumpDirY = outcome.beforeDirection.getDy();
        presentation.cameraX = startCamX;
        presentation.cameraY = startCamY;
        presentation.cameraAngle = angleFor(outcome.beforeDirection);
        setFloatingText("UNLOCKED", COLOR_GOLD, outcome.doorX, outcome.doorY);
        enterPhase(Phase.DOOR_UNLOCK, UNLOCK_DURATION);
    }

    private void startChestOpen(ActionOutcome outcome) {
        activeOutcome = outcome;
        presentation.cameraX = outcome.beforeX + 0.5;
        presentation.cameraY = outcome.beforeY + 0.5;
        presentation.cameraAngle = angleFor(outcome.beforeDirection);
        presentation.walkBob = 0.0;

        ChestType type = outcome.openedChestType != null ? outcome.openedChestType : ChestType.STATUS;
        presentation.chestBurst = new Presentation.ChestBurstVisual(outcome.openedChestX, outcome.openedChestY, type);
        Color burstColor;
        switch (type) {
            case EQUIPMENT:
                burstColor = UiTheme.CHEST_EQUIPMENT_RED;
                break;
            case SKILL:
                burstColor = UiTheme.CHEST_SKILL_BLUE;
                break;
            case STATUS:
            default:
                burstColor = UiTheme.CHEST_STATUS_GREEN;
                break;
        }
        String label = type.getLabel().toUpperCase();
        setFloatingText(label, burstColor, outcome.openedChestX, outcome.openedChestY);
        enterPhase(Phase.CHEST_OPEN, CHEST_OPEN_DURATION);
    }

    private void startCombat(ActionOutcome outcome) {
        activeOutcome = outcome;
        presentation.cameraX = outcome.beforeX + 0.5;
        presentation.cameraY = outcome.beforeY + 0.5;
        presentation.cameraAngle = angleFor(outcome.beforeDirection);
        presentation.walkBob = 0.0;
        presentation.playerHurt = 0.0;
        presentation.swordSwing = 0.0;

        // Preserve enemy snapshot at PRE-hit HP so impact drops HP visibly at the hit beat.
        presentation.combatEnemy = new Presentation.EnemyVisual(
                outcome.enemyX,
                outcome.enemyY,
                outcome.enemyName,
                outcome.enemyBeforeHp,
                outcome.enemyMaxHp
        );
        presentation.combatEnemy.opacity = 1.0;
        presentation.combatEnemy.recoil = 0.0;
        presentation.combatEnemy.lunge = 0.0;

        // Stage player HUD values at PRE-combat state; player HP changes only on counterattack beat.
        useStagedHud = true;
        displayedHp = outcome.beforeHp;
        displayedMaxHp = outcome.beforeMaxHp;
        displayedExp = outcome.beforeExp;
        displayedLevel = outcome.beforeLevel;
        displayedMana = outcome.beforeMana;
        displayedMaxMana = outcome.beforeMaxMana;
        displayedWishdomPoints = outcome.beforeWishdomPoints;
        displayedPendingAttackBonus = outcome.beforePendingAttackBonus;

        if (outcome.playerDefeated) {
            endOverlayReady = false;
        }
        enterPhase(Phase.COMBAT_WINDUP, COMBAT_WINDUP_DURATION);
    }

    private void enterPhase(Phase next, double duration) {
        this.phase = next;
        this.phaseElapsed = 0.0;
        this.phaseDuration = duration;
    }

    private void setFloatingText(String text, Color color, int worldX, int worldY) {
        presentation.floatingText = text;
        presentation.floatingColor = color;
        presentation.floatingAge = 0.0;
        presentation.floatingWorldX = worldX;
        presentation.floatingWorldY = worldY;
    }

    /**
     * Advances idle timers, floating labels, HUD flashes, and any active camera/combat phase.
     */
    public void update(double dtSeconds, Game game) {
        if (dtSeconds <= 0.0) {
            return;
        }
        // Clamp huge frame spikes (e.g. window drag or system pause) while keeping test steps accurate.
        double dt = Math.min(dtSeconds, 0.25);
        presentation.timeSeconds += dt;

        // Advance floating world text
        if (presentation.floatingText != null) {
            presentation.floatingAge += dt;
            if (presentation.floatingAge >= FLOATING_LIFETIME) {
                presentation.floatingText = null;
                presentation.floatingAge = 0.0;
            }
        }

        // Decay HUD flashes
        if (hpDamageFlash > 0.0) {
            hpDamageFlash = Math.max(0.0, hpDamageFlash - dt / HUD_FLASH_DURATION);
        }
        if (hpHealFlash > 0.0) {
            hpHealFlash = Math.max(0.0, hpHealFlash - dt / HUD_FLASH_DURATION);
        }
        if (hpDeltaLabel != null) {
            hpDeltaAge += dt;
            if (hpDeltaAge >= 1.2) {
                hpDeltaLabel = null;
                hpDeltaAge = 0.0;
            }
        }

        if (phase == Phase.IDLE) {
            // Keep camera anchored to canonical player pose when idle.
            Player p = game.getPlayer();
            presentation.cameraX = p.getX() + 0.5;
            presentation.cameraY = p.getY() + 0.5;
            presentation.cameraAngle = angleFor(p.getDirection());
            presentation.walkBob = 0.0;
            presentation.swordSwing = -1.0;
            if (game.getMode() != GameMode.GAME_OVER) {
                presentation.playerHurt = 0.0;
            }
            return;
        }

        phaseElapsed += dt;
        double t = phaseDuration > 0.0 ? Math.min(1.0, phaseElapsed / phaseDuration) : 1.0;

        switch (phase) {
            case MOVE_STEP:
                updateMoveStep(t, game);
                break;
            case TURN:
                updateTurn(t, game);
                break;
            case BUMP:
                updateBump(t, game);
                break;
            case DOOR_UNLOCK:
                updateDoorUnlock(t, game);
                break;
            case CHEST_OPEN:
                updateChestOpen(t, game);
                break;
            case VICTORY_HOLD:
                updateVictoryHold(t, game);
                break;
            case COMBAT_WINDUP:
                updateCombatWindup(t);
                break;
            case COMBAT_IMPACT:
                updateCombatImpact(t);
                break;
            case COMBAT_ENEMY_DEATH:
                updateCombatEnemyDeath(t, game);
                break;
            case COMBAT_ENEMY_LUNGE:
                updateCombatEnemyLunge(t);
                break;
            case COMBAT_PLAYER_HURT:
                updateCombatPlayerHurt(t, game);
                break;
            default:
                break;
        }
    }

    private void updateMoveStep(double t, Game game) {
        double eased = smoothstep(t);
        presentation.cameraX = lerp(startCamX, targetCamX, eased);
        presentation.cameraY = lerp(startCamY, targetCamY, eased);
        presentation.walkBob = t;

        if (t >= 1.0) {
            presentation.cameraX = targetCamX;
            presentation.cameraY = targetCamY;
            presentation.walkBob = 0.0;
            if (victoryPendingAfterStep) {
                victoryPendingAfterStep = false;
                setFloatingText("FLOOR 1 CLEAR!", COLOR_GOLD, activeOutcome.afterX, activeOutcome.afterY);
                enterPhase(Phase.VICTORY_HOLD, VICTORY_HOLD_DURATION);
            } else {
                finishSequence(game);
            }
        }
    }

    private void updateTurn(double t, Game game) {
        double eased = smoothstep(t);
        presentation.cameraAngle = normalizeAngle(lerp(startAngle, targetAngle, eased));
        if (t >= 1.0) {
            presentation.cameraAngle = angleFor(game.getPlayer().getDirection());
            finishSequence(game);
        }
    }

    private void updateBump(double t, Game game) {
        double offset = Math.sin(t * Math.PI) * 0.085;
        presentation.cameraX = startCamX + bumpDirX * offset;
        presentation.cameraY = startCamY + bumpDirY * offset;
        if (t >= 1.0) {
            presentation.cameraX = startCamX;
            presentation.cameraY = startCamY;
            finishSequence(game);
        }
    }

    private void updateDoorUnlock(double t, Game game) {
        double offset = Math.sin(t * Math.PI) * 0.06;
        presentation.cameraX = startCamX + bumpDirX * offset;
        presentation.cameraY = startCamY + bumpDirY * offset;
        if (t >= 1.0) {
            presentation.cameraX = startCamX;
            presentation.cameraY = startCamY;
            finishSequence(game);
        }
    }

    private void updateChestOpen(double t, Game game) {
        if (presentation.chestBurst != null) {
            presentation.chestBurst.progress = t;
        }
        if (t >= 1.0) {
            presentation.chestBurst = null;
            finishSequence(game);
        }
    }

    private void updateVictoryHold(double t, Game game) {
        if (t >= 1.0) {
            endOverlayReady = true;
            finishSequence(game);
        }
    }

    private void updateCombatWindup(double t) {
        // Swing rises from 0.0 -> 0.55 during windup/strike (both armed and unarmed)
        presentation.swordSwing = lerp(0.0, 0.55, smoothstep(t));
        if (t >= 1.0) {
            // IMPACT BEAT: apply visual enemy HP drop and floating damage ONCE
            if (presentation.combatEnemy != null && activeOutcome != null) {
                presentation.combatEnemy.hp = activeOutcome.enemyAfterHp;
                displayedPendingAttackBonus = activeOutcome.afterPendingAttackBonus;
                displayedMana = activeOutcome.enemyDefeated
                        ? Math.min(activeOutcome.beforeMaxMana, activeOutcome.beforeMana
                                + (activeOutcome.beforePendingAttackBonus == 0 ? 2 : 0))
                        : activeOutcome.afterMana;
                setFloatingText(
                        "-" + activeOutcome.enemyDamageDealt,
                        COLOR_DAMAGE,
                        activeOutcome.enemyX,
                        activeOutcome.enemyY
                );
            }
            enterPhase(Phase.COMBAT_IMPACT, COMBAT_IMPACT_DURATION);
        }
    }

    private void updateCombatImpact(double t) {
        // Follow-through 0.55 -> 1.0
        presentation.swordSwing = lerp(0.55, 1.0, t);
        if (presentation.combatEnemy != null) {
            presentation.combatEnemy.recoil = Math.sin(t * Math.PI);
        }
        if (t >= 1.0) {
            presentation.swordSwing = -1.0;
            if (presentation.combatEnemy != null) {
                presentation.combatEnemy.recoil = 0.0;
            }
            if (activeOutcome != null && activeOutcome.enemyDefeated) {
                // Enemy dies -> collapse/fade + EXP beat (NO counterattack)
                displayedExp = activeOutcome.afterExp;
                displayedLevel = activeOutcome.afterLevel;
                displayedMaxHp = activeOutcome.afterMaxHp;
                displayedMana = activeOutcome.afterMana;
                displayedMaxMana = activeOutcome.afterMaxMana;
                displayedWishdomPoints = activeOutcome.afterWishdomPoints;
                String expText = activeOutcome.levelsGained > 0
                        ? "+" + activeOutcome.expGained + " EXP  LV UP!"
                        : "+" + activeOutcome.expGained + " EXP";
                setFloatingText(expText, COLOR_EXP, activeOutcome.enemyX, activeOutcome.enemyY);
                if (beatListener != null) {
                    beatListener.onEnemyDefeatedBeat(activeOutcome);
                }
                enterPhase(Phase.COMBAT_ENEMY_DEATH, COMBAT_DEATH_DURATION);
            } else {
                // Surviving enemy lunges to counterattack
                enterPhase(Phase.COMBAT_ENEMY_LUNGE, COMBAT_LUNGE_DURATION);
            }
        }
    }

    private void updateCombatEnemyDeath(double t, Game game) {
        if (presentation.combatEnemy != null) {
            presentation.combatEnemy.opacity = Math.max(0.0, 1.0 - smoothstep(t));
            presentation.combatEnemy.recoil = t * 0.45;
        }
        if (t >= 1.0) {
            presentation.combatEnemy = null;
            useStagedHud = false;
            finishSequence(game);
        }
    }

    private void updateCombatEnemyLunge(double t) {
        if (presentation.combatEnemy != null) {
            presentation.combatEnemy.lunge = smoothstep(t);
        }
        if (t >= 1.0 && activeOutcome != null) {
            // COUNTERATTACK BEAT: update displayed player HP NOW (never before!)
            displayedHp = activeOutcome.afterHp;
            presentation.playerHurt = 1.0;
            hpDamageFlash = 1.0;
            hpDeltaLabel = "-" + activeOutcome.playerDamageTaken + " HP";
            hpDeltaColor = COLOR_DAMAGE;
            hpDeltaAge = 0.0;
            if (beatListener != null) {
                beatListener.onPlayerCounterattackBeat(activeOutcome);
            }
            double hurtDuration = activeOutcome.playerDefeated
                    ? COMBAT_FATAL_HURT_DURATION
                    : COMBAT_HURT_DURATION;
            enterPhase(Phase.COMBAT_PLAYER_HURT, hurtDuration);
        }
    }

    private void updateCombatPlayerHurt(double t, Game game) {
        if (presentation.combatEnemy != null) {
            presentation.combatEnemy.lunge = Math.max(0.0, 1.0 - smoothstep(t));
        }
        boolean fatal = activeOutcome != null && activeOutcome.playerDefeated;
        presentation.playerHurt = fatal
                ? lerp(1.0, 0.35, t)
                : Math.max(0.0, 1.0 - t);
        if (t >= 1.0) {
            presentation.combatEnemy = null;
            useStagedHud = false;
            if (fatal) {
                presentation.playerHurt = 0.35;
                endOverlayReady = true;
            } else {
                presentation.playerHurt = 0.0;
            }
            finishSequence(game);
        }
    }

    private void finishSequence(Game game) {
        ActionOutcome finished = activeOutcome;
        phase = Phase.IDLE;
        phaseElapsed = 0.0;
        phaseDuration = 0.0;
        activeOutcome = null;
        useStagedHud = false;
        if (beatListener != null && finished != null) {
            beatListener.onAnimationSequenceFinished(finished);
        }
    }

    /**
     * Advances the animator in fixed small steps until all active animations finish.
     * Useful for headless offscreen verification tests.
     */
    public void completeAnimations(Game game) {
        int guard = 0;
        while (phase != Phase.IDLE && guard < 200) {
            update(0.05, game);
            guard++;
        }
        if (phase != Phase.IDLE) {
            syncImmediately(game);
        }
    }

    public static double angleFor(Direction dir) {
        if (dir == null) {
            return -Math.PI / 2.0;
        }
        switch (dir) {
            case NORTH:
                return -Math.PI / 2.0;
            case EAST:
                return 0.0;
            case SOUTH:
                return Math.PI / 2.0;
            case WEST:
                return Math.PI;
            default:
                return -Math.PI / 2.0;
        }
    }

    public static double normalizeAngle(double angle) {
        double a = angle;
        while (a <= -Math.PI) {
            a += Math.PI * 2.0;
        }
        while (a > Math.PI) {
            a -= Math.PI * 2.0;
        }
        return a;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double smoothstep(double t) {
        double clamped = Math.max(0.0, Math.min(1.0, t));
        return clamped * clamped * (3.0 - 2.0 * clamped);
    }
}
