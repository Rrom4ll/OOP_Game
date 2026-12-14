package dungeon.swing;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.swing.render.Presentation;
import dungeon.swing.render.UiTheme;
import dungeon.world.ChestType;
import dungeon.world.Direction;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Drives independent animated camera pose, phased combat beats, smooth multi-enemy step
 * interpolation keyed by stable enemy IDs, sequential multi-enemy strike beats, floating
 * damage numbers, HUD stat staging, and deferred Victory / Game Over / Reward overlay timing.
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
    public static final double ENEMY_STEP_DURATION = 0.18;

    // Combat phase durations (seconds)
    public static final double COMBAT_WINDUP_DURATION = 0.16;
    public static final double COMBAT_IMPACT_DURATION = 0.20;
    public static final double COMBAT_DEATH_DURATION = 0.42;
    public static final double COMBAT_LUNGE_DURATION = 0.18;
    public static final double COMBAT_HURT_DURATION = 0.24;
    public static final double COMBAT_FATAL_HURT_DURATION = 0.48;
    private static final double DRAGON_BREATH_DURATION = 0.42;
    private static final double DRAGON_RETREAT_SECONDS_PER_TILE = 0.09;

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
        ENEMY_STEP,
        COMBAT_WINDUP,
        COMBAT_IMPACT,
        COMBAT_ENEMY_DEATH,
        COMBAT_ENEMY_LUNGE,
        DRAGON_BREATH,
        PROJECTILE,
        COMBAT_PLAYER_HURT
    }

    public interface BeatListener {
        default void onFootstepFinished(ActionOutcome outcome) { }
        default void onEnemyImpactBeat(ActionOutcome outcome) { }
        default void onDragonBreathBeat(ActionOutcome outcome, EnemyTurnEvent breath) { }
        void onEnemyDefeatedBeat(ActionOutcome outcome);
        void onPlayerCounterattackBeat(ActionOutcome outcome);
        default void onEnemyStrikeBeat(ActionOutcome outcome, EnemyTurnEvent strike) {
            onPlayerCounterattackBeat(outcome);
        }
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

    // Active outcome & multi-enemy event queues
    private ActionOutcome activeOutcome;
    private BeatListener beatListener;
    private boolean victoryPendingAfterStep = false;
    private final List<EnemyTurnEvent> pendingEnemyMoves = new ArrayList<>();
    private final ArrayDeque<EnemyTurnEvent> pendingEnemyStrikes = new ArrayDeque<>();
    private EnemyTurnEvent activeEnemyStrike = null;
    private boolean enemyMovesAnimated = false;

    // Staged HUD values during combat / enemy strikes so HP/EXP/Level update on visual beats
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
        presentation.enemyVisuals.clear();
        presentation.combatEnemy = null;
        presentation.dragonBreath = null;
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
        pendingEnemyMoves.clear();
        pendingEnemyStrikes.clear();
        activeEnemyStrike = null;
        enemyMovesAnimated = false;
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
        if (outcome.type == ActionOutcome.Type.RESET || outcome.type == ActionOutcome.Type.FLOOR_DESCENDED) {
            syncImmediately(game);
            return;
        }
        presentation.enemyVisuals.clear();
        presentation.combatEnemy = null;
        presentation.dragonBreath = null;
        presentation.projectile = null;
        presentation.gunKick = 0;
        pendingEnemyMoves.clear();
        pendingEnemyStrikes.clear();
        activeEnemyStrike = null;
        enemyMovesAnimated = false;

        switch (outcome.type) {
            case MOVED:
                prepareEnemyTurnVisuals(outcome, game);
                startMove(outcome);
                break;

            case TURNED_LEFT:
            case TURNED_RIGHT:
                prepareEnemyTurnVisuals(outcome, game);
                startTurn(outcome);
                break;

            case BUMPED_WALL:
            case DOOR_LOCKED:
                startBump(outcome);
                break;

            case DOOR_UNLOCKED:
                prepareEnemyTurnVisuals(outcome, game);
                startDoorUnlock(outcome);
                break;

            case CHEST_OPENED:
                startChestOpen(outcome);
                break;

            case COMBAT:
                startCombat(outcome, game);
                break;

            case PROJECTILE:
                activeOutcome = outcome;
                prepareEnemyTurnVisuals(outcome, game);
                presentation.projectile = outcome.projectileShot;
                presentation.projectileProgress = 0;
                presentation.gunKick = projectileKick(outcome.projectileShot);
                phase = Phase.PROJECTILE;
                phaseElapsed = 0;
                phaseDuration = outcome.projectileShot.firearm() == dungeon.item.Firearm.Model.SNIPER_RIFLE ? 0.31 : 0.24;
                break;

            case RELOAD:
            case INVENTORY_ACTION:
            case REWARD_ACTION:
            case SKILL_ACTION:
                if (outcome.type == ActionOutcome.Type.SKILL_ACTION
                        && outcome.command.equals("W") && outcome.worldTurnAdvanced) {
                    setFloatingText("AXE READY", COLOR_GOLD, outcome.afterX, outcome.afterY);
                }
                if (outcome.skillActivated && outcome.usedSkill != null) {
                    setFloatingText(outcome.usedSkill.getName().toUpperCase(java.util.Locale.ROOT), COLOR_GOLD,
                            outcome.afterX, outcome.afterY);
                }
                if ("G".equals(outcome.command) && outcome.manaRestored > 0) {
                    setFloatingText("+" + outcome.manaRestored + " MANA", COLOR_GOLD, outcome.afterX, outcome.afterY);
                }
                if (outcome.hpHealed > 0) {
                    triggerHealFeedback(outcome.hpHealed);
                }
                if (outcome.hasEnemyVisualEvents()) {
                    activeOutcome = outcome;
                    Player p = game.getPlayer();
                    presentation.cameraX = p.getX() + 0.5;
                    presentation.cameraY = p.getY() + 0.5;
                    presentation.cameraAngle = angleFor(p.getDirection());
                    presentation.walkBob = 0.0;
                    prepareEnemyTurnVisuals(outcome, game);
                    beginEnemyPhaseOrFinish(game);
                }
                break;

            default:
                break;
        }
        if (phase == Phase.IDLE && outcome.playerDefeated) endOverlayReady = true;
    }

    private void prepareEnemyTurnVisuals(ActionOutcome outcome, Game game) {
        for (EnemyTurnEvent ev : outcome.enemyEvents) {
            boolean dragonBreath = ev.kind() == EnemyTurnEvent.Kind.DRAGON_BREATH;
            if (ev.moved() && !dragonBreath) {
                pendingEnemyMoves.add(ev);
                if (!presentation.enemyVisuals.containsKey(ev.enemyId())) {
                    Enemy live = game.getMap().getEnemyById(ev.enemyId());
                    boolean guard = live != null && live.isGuard();
                    boolean elite = live != null && live.isElite();
                    presentation.enemyVisuals.put(ev.enemyId(), new Presentation.EnemyVisual(
                            ev.enemyId(), ev.fromX(), ev.fromY(), ev.enemyName(),
                            ev.enemyHp(), ev.enemyMaxHp(), false, true, guard, elite));
                }
            }
            if (ev.hitPlayer() || dragonBreath) {
                pendingEnemyStrikes.addLast(ev);
                if (!presentation.enemyVisuals.containsKey(ev.enemyId())) {
                    Enemy live = game.getMap().getEnemyById(ev.enemyId());
                    boolean guard = live != null && live.isGuard();
                    boolean elite = live != null && live.isElite();
                    presentation.enemyVisuals.put(ev.enemyId(), new Presentation.EnemyVisual(
                            ev.enemyId(), ev.fromX(), ev.fromY(), ev.enemyName(),
                            ev.enemyHp(), ev.enemyMaxHp(), true, true, guard, elite));
                }
            }
        }

        if (outcome.totalEnemyDamageTaken > 0 && !useStagedHud) {
            useStagedHud = true;
            displayedHp = outcome.afterHp + outcome.totalEnemyDamageTaken;
            displayedMaxHp = outcome.afterMaxHp;
            displayedExp = outcome.afterExp;
            displayedLevel = outcome.afterLevel;
            displayedMana = outcome.afterMana;
            displayedMaxMana = outcome.afterMaxMana;
            displayedWishdomPoints = outcome.afterWishdomPoints;
            displayedPendingAttackBonus = outcome.afterPendingAttackBonus;
        }
        if (outcome.playerDefeated) {
            endOverlayReady = false;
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
        if (outcome.curseHpPaid > 0) {
            hpDamageFlash = 1.0;
            hpDeltaLabel = "-" + outcome.curseHpPaid + " HP";
            hpDeltaColor = COLOR_DAMAGE;
            hpDeltaAge = 0.0;
        }
        String label = type.getLabel().toUpperCase();
        setFloatingText(label, burstColor, outcome.openedChestX, outcome.openedChestY);
        enterPhase(Phase.CHEST_OPEN, CHEST_OPEN_DURATION);
    }

    private void startCombat(ActionOutcome outcome, Game game) {
        activeOutcome = outcome;
        presentation.cameraX = outcome.beforeX + 0.5;
        presentation.cameraY = outcome.beforeY + 0.5;
        presentation.cameraAngle = angleFor(outcome.beforeDirection);
        presentation.walkBob = 0.0;
        presentation.playerHurt = 0.0;
        presentation.swordSwing = 0.0;

        // Preserve attacked target at PRE-hit HP with stable enemy ID so impact drops HP cleanly.
        Presentation.EnemyVisual targetVis = new Presentation.EnemyVisual(
                outcome.enemyId,
                outcome.enemyX,
                outcome.enemyY,
                outcome.enemyName,
                outcome.enemyBeforeHp,
                outcome.enemyMaxHp,
                outcome.enemyWasWindingUp,
                true,
                outcome.enemyWasGuard,
                outcome.enemyWasElite
        );
        targetVis.opacity = 1.0;
        targetVis.recoil = 0.0;
        targetVis.lunge = 0.0;
        if (outcome.enemyId != null) {
            presentation.enemyVisuals.put(outcome.enemyId, targetVis);
        }
        presentation.combatEnemy = targetVis;

        // Stage player HUD values at PRE-combat state; player HP updates only on enemy strike beats.
        useStagedHud = true;
        displayedHp = outcome.beforeHp;
        displayedMaxHp = outcome.beforeMaxHp;
        displayedExp = outcome.beforeExp;
        displayedLevel = outcome.beforeLevel;
        displayedMana = outcome.beforeMana;
        displayedMaxMana = outcome.beforeMaxMana;
        displayedWishdomPoints = outcome.beforeWishdomPoints;
        displayedPendingAttackBonus = outcome.beforePendingAttackBonus;

        // Queue any other enemy moves/strikes that occurred during this committed world turn.
        prepareEnemyTurnVisuals(outcome, game);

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
     * Advances idle timers, floating labels, HUD flashes, and any active camera/combat/enemy phase.
     */
    public void update(double dtSeconds, Game game) {
        if (dtSeconds <= 0.0) {
            return;
        }
        double dt = Math.min(dtSeconds, 0.25);
        presentation.timeSeconds += dt;

        if (presentation.floatingText != null) {
            presentation.floatingAge += dt;
            if (presentation.floatingAge >= FLOATING_LIFETIME) {
                presentation.floatingText = null;
                presentation.floatingAge = 0.0;
            }
        }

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
            case ENEMY_STEP:
                updateEnemyStep(t, game);
                break;
            case COMBAT_WINDUP:
                updateCombatWindup(t);
                break;
            case COMBAT_IMPACT:
                updateCombatImpact(t, game);
                break;
            case COMBAT_ENEMY_DEATH:
                updateCombatEnemyDeath(t, game);
                break;
            case COMBAT_ENEMY_LUNGE:
                updateCombatEnemyLunge(t);
                break;
            case DRAGON_BREATH:
                updateDragonBreath(t, game);
                break;
            case PROJECTILE:
                updateProjectile(t, game);
                break;
            case COMBAT_PLAYER_HURT:
                updateCombatPlayerHurt(t, game);
                break;
            default:
                break;
        }
    }

    private static double projectileKick(dungeon.game.ProjectileShot shot) {
        return switch (shot.firearm()) {
            case REVOLVER -> 1.0;
            case SNIPER_RIFLE -> 1.35;
            case null -> 0.0;
        };
    }

    private void updateProjectile(double t, Game game) {
        presentation.projectileProgress = t;
        presentation.gunKick = projectileKick(activeOutcome.projectileShot) * (1 - t) * (1 - t);
        if (t < 1) return;
        presentation.projectile = null;
        presentation.gunKick = 0;
        if (!activeOutcome.projectileShot.impacts().isEmpty()) {
            var hit = activeOutcome.projectileShot.impacts().getFirst();
            setFloatingText("-" + hit.damage(), COLOR_DAMAGE, hit.x(), hit.y());
        }
        beginEnemyPhaseOrFinish(game);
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
            if (beatListener != null) {
                beatListener.onFootstepFinished(activeOutcome);
            }
            if (victoryPendingAfterStep) {
                victoryPendingAfterStep = false;
                setFloatingText("FLOOR 1 CLEAR!", COLOR_GOLD, activeOutcome.afterX, activeOutcome.afterY);
                enterPhase(Phase.VICTORY_HOLD, VICTORY_HOLD_DURATION);
            } else {
                beginEnemyPhaseOrFinish(game);
            }
        }
    }

    private void updateTurn(double t, Game game) {
        double eased = smoothstep(t);
        presentation.cameraAngle = normalizeAngle(lerp(startAngle, targetAngle, eased));
        if (t >= 1.0) {
            presentation.cameraAngle = angleFor(game.getPlayer().getDirection());
            beginEnemyPhaseOrFinish(game);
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
            beginEnemyPhaseOrFinish(game);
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

    private void updateEnemyStep(double t, Game game) {
        double eased = smoothstep(t);
        for (EnemyTurnEvent ev : pendingEnemyMoves) {
            Presentation.EnemyVisual vis = presentation.enemyVisuals.get(ev.enemyId());
            if (vis != null) {
                vis.x = lerp(ev.fromX(), ev.toX(), eased);
                vis.y = lerp(ev.fromY(), ev.toY(), eased);
            }
        }
        if (t >= 1.0) {
            for (EnemyTurnEvent ev : pendingEnemyMoves) {
                Presentation.EnemyVisual vis = presentation.enemyVisuals.get(ev.enemyId());
                if (vis != null) {
                    vis.x = ev.toX();
                    vis.y = ev.toY();
                }
            }
            beginEnemyPhaseOrFinish(game);
        }
    }

    private void updateCombatWindup(double t) {
        presentation.swordSwing = lerp(0.0, 0.55, smoothstep(t));
        if (t >= 1.0) {
            if (presentation.combatEnemy != null && activeOutcome != null) {
                presentation.combatEnemy.hp = activeOutcome.enemyAfterHp;
                displayedPendingAttackBonus = activeOutcome.afterPendingAttackBonus;
                displayedMana = activeOutcome.enemyDefeated
                        ? Math.min(activeOutcome.beforeMaxMana, activeOutcome.beforeMana
                                + (activeOutcome.beforePendingAttackBonus == 0 ? 2 : 0))
                        : activeOutcome.afterMana;
                setFloatingText(
                        (activeOutcome.usedSkill == null ? "" : activeOutcome.usedSkill.getName() + " ") + "-" + activeOutcome.enemyDamageDealt,
                        COLOR_DAMAGE,
                        activeOutcome.enemyX,
                        activeOutcome.enemyY
                );
                if (beatListener != null) {
                    beatListener.onEnemyImpactBeat(activeOutcome);
                }
            }
            enterPhase(Phase.COMBAT_IMPACT, COMBAT_IMPACT_DURATION);
        }
    }

    private void updateCombatImpact(double t, Game game) {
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
                // Surviving target (and any other enemies) act according to authoritative enemyEvents.
                beginEnemyPhaseOrFinish(game);
            }
        }
    }

    private void updateCombatEnemyDeath(double t, Game game) {
        if (presentation.combatEnemy != null) {
            presentation.combatEnemy.opacity = Math.max(0.0, 1.0 - smoothstep(t));
            presentation.combatEnemy.recoil = t * 0.45;
        }
        if (t >= 1.0) {
            if (presentation.combatEnemy != null && presentation.combatEnemy.id != null) {
                presentation.enemyVisuals.remove(presentation.combatEnemy.id);
            }
            presentation.combatEnemy = null;
            // Even when target died, finish any remaining enemy-phase moves/strikes before reward/idle!
            beginEnemyPhaseOrFinish(game);
        }
    }

    private void beginEnemyPhaseOrFinish(Game game) {
        if (!enemyMovesAnimated && !pendingEnemyMoves.isEmpty()) {
            enemyMovesAnimated = true;
            double duration = ENEMY_STEP_DURATION;
            for (EnemyTurnEvent move : pendingEnemyMoves) {
                if (move.kind() == EnemyTurnEvent.Kind.DRAGON_RETREAT) {
                    int distance = Math.abs(move.toX() - move.fromX()) + Math.abs(move.toY() - move.fromY());
                    duration = Math.max(duration, distance * DRAGON_RETREAT_SECONDS_PER_TILE);
                }
            }
            enterPhase(Phase.ENEMY_STEP, duration);
            return;
        }
        if (!pendingEnemyStrikes.isEmpty()) {
            activeEnemyStrike = pendingEnemyStrikes.pollFirst();
            Presentation.EnemyVisual striker = presentation.enemyVisuals.get(activeEnemyStrike.enemyId());
            if (striker == null) {
                Enemy live = game.getMap().getEnemyById(activeEnemyStrike.enemyId());
                striker = new Presentation.EnemyVisual(
                        activeEnemyStrike.enemyId(),
                        activeEnemyStrike.toX(),
                        activeEnemyStrike.toY(),
                        activeEnemyStrike.enemyName(),
                        activeEnemyStrike.enemyHp(),
                        activeEnemyStrike.enemyMaxHp(),
                        false,
                        true,
                        live != null && live.isGuard(),
                        live != null && live.isElite()
                );
                presentation.enemyVisuals.put(activeEnemyStrike.enemyId(), striker);
            }
            boolean dragonBreath = activeEnemyStrike.kind() == EnemyTurnEvent.Kind.DRAGON_BREATH;
            striker.x = dragonBreath ? activeEnemyStrike.fromX() : activeEnemyStrike.toX();
            striker.y = dragonBreath ? activeEnemyStrike.fromY() : activeEnemyStrike.toY();
            striker.hp = activeEnemyStrike.enemyHp();
            striker.windingUp = false;
            striker.recoil = 0.0;
            striker.lunge = 0.0;
            presentation.combatEnemy = striker;
            if (dragonBreath) {
                presentation.dragonBreath = new Presentation.DragonBreathVisual(activeEnemyStrike.fromX(),
                        activeEnemyStrike.fromY(), activeEnemyStrike.targetX(), activeEnemyStrike.targetY());
                enterPhase(Phase.DRAGON_BREATH, DRAGON_BREATH_DURATION);
                if (beatListener != null) beatListener.onDragonBreathBeat(activeOutcome, activeEnemyStrike);
            } else {
                enterPhase(Phase.COMBAT_ENEMY_LUNGE, COMBAT_LUNGE_DURATION);
            }
            return;
        }
        presentation.enemyVisuals.clear();
        presentation.combatEnemy = null;
        useStagedHud = false;
        if (activeOutcome != null && activeOutcome.playerDefeated) {
            endOverlayReady = true;
        }
        finishSequence(game);
    }

    private void updateCombatEnemyLunge(double t) {
        if (presentation.combatEnemy != null) {
            presentation.combatEnemy.lunge = smoothstep(t);
        }
        if (t >= 1.0 && activeOutcome != null && activeEnemyStrike != null) {
            startEnemyStrikeHurt();
        }
    }

    private void updateDragonBreath(double t, Game game) {
        presentation.dragonBreath.progress = t;
        if (t < 1.0) return;

        presentation.dragonBreath = null;
        if (activeEnemyStrike.hitPlayer()) {
            startEnemyStrikeHurt();
        } else {
            activeEnemyStrike = null;
            beginEnemyPhaseOrFinish(game);
        }
    }

    private void startEnemyStrikeHurt() {
        displayedHp = activeEnemyStrike.playerHpAfter();
        presentation.playerHurt = 1.0;
        hpDamageFlash = 1.0;
        hpDeltaLabel = "-" + activeEnemyStrike.damageToPlayer() + " HP";
        hpDeltaColor = COLOR_DAMAGE;
        hpDeltaAge = 0.0;
        if (beatListener != null) beatListener.onEnemyStrikeBeat(activeOutcome, activeEnemyStrike);
        enterPhase(Phase.COMBAT_PLAYER_HURT, activeEnemyStrike.playerDefeated()
                ? COMBAT_FATAL_HURT_DURATION : COMBAT_HURT_DURATION);
    }

    private void updateCombatPlayerHurt(double t, Game game) {
        if (presentation.combatEnemy != null && activeEnemyStrike != null
                && activeEnemyStrike.kind() != EnemyTurnEvent.Kind.DRAGON_BREATH) {
            presentation.combatEnemy.lunge = Math.max(0.0, 1.0 - smoothstep(t));
        }
        boolean fatal = activeEnemyStrike != null && activeEnemyStrike.playerDefeated();
        presentation.playerHurt = fatal
                ? lerp(1.0, 0.35, t)
                : Math.max(0.0, 1.0 - t);
        if (t >= 1.0) {
            activeEnemyStrike = null;
            if (fatal) {
                presentation.enemyVisuals.clear();
                presentation.combatEnemy = null;
                useStagedHud = false;
                presentation.playerHurt = 0.35;
                endOverlayReady = true;
                finishSequence(game);
            } else {
                presentation.playerHurt = 0.0;
                beginEnemyPhaseOrFinish(game);
            }
        }
    }

    private void finishSequence(Game game) {
        ActionOutcome finished = activeOutcome;
        phase = Phase.IDLE;
        phaseElapsed = 0.0;
        phaseDuration = 0.0;
        activeOutcome = null;
        pendingEnemyMoves.clear();
        pendingEnemyStrikes.clear();
        activeEnemyStrike = null;
        enemyMovesAnimated = false;
        useStagedHud = false;
        presentation.enemyVisuals.clear();
        presentation.combatEnemy = null;
        presentation.dragonBreath = null;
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
        while (phase != Phase.IDLE && guard < 400) {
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
