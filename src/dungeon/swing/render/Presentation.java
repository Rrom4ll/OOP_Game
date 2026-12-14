package dungeon.swing.render;

import dungeon.world.ChestType;

import java.awt.Color;
import java.util.LinkedHashMap;

/**
 * View-only mutable presentation state consumed by {@link SceneRenderer} on the Swing EDT.
 * Tracks enemies by stable IDs with continuous world coordinates for smooth multi-enemy
 * movement, windup telegraphs, and combat animations. Contains no business or domain rules.
 */
public final class Presentation {
    public double cameraX = 3.5, cameraY = 21.5;
    public double cameraAngle = -Math.PI / 2; // NORTH; EAST=0, SOUTH=PI/2, WEST=PI
    public double timeSeconds = 0;
    public double walkBob = 0; // 0..1, visual step progress
    public double swordSwing = -1; // -1 idle, 0..1 swing/strike progress (also for unarmed)
    public double playerHurt = 0; // 0..1 intensity
    /** Active transient enemy visuals keyed by stable Enemy ID for smooth multi-enemy interpolation. */
    public final LinkedHashMap<String, EnemyVisual> enemyVisuals = new LinkedHashMap<>();
    /** Primary active combat target snapshot (backwards-compatible reference into enemyVisuals). */
    public EnemyVisual combatEnemy = null;
    public ChestBurstVisual chestBurst = null;
    public DragonBreathVisual dragonBreath = null;
    public dungeon.game.ProjectileShot projectile = null;
    public double projectileProgress;
    public double gunKick;
    public String floatingText = null;
    public Color floatingColor = Color.RED;
    public double floatingAge = 0; // seconds since impact
    public int floatingWorldX = -1, floatingWorldY = -1;

    public static final class EnemyVisual {
        public final String id;
        public double x, y;
        public int hp, maxHp;
        public String name;
        public double opacity = 1, recoil = 0, lunge = 0;
        public boolean windingUp = false;
        public boolean alerted = false;
        public boolean guard = false;
        public boolean elite = false;
        public boolean dormant = false;

        /** Legacy coordinate-only constructor retained for headless visual verifiers. */
        public EnemyVisual(int x, int y, String name, int hp, int maxHp) {
            this(null, x, y, name, hp, maxHp, false, false, false, false, false);
        }

        public EnemyVisual(String id, double x, double y, String name, int hp, int maxHp,
                           boolean windingUp, boolean alerted, boolean guard) {
            this(id, x, y, name, hp, maxHp, windingUp, alerted, guard, false, false);
        }

        public EnemyVisual(String id, double x, double y, String name, int hp, int maxHp,
                           boolean windingUp, boolean alerted, boolean guard, boolean elite) {
            this(id, x, y, name, hp, maxHp, windingUp, alerted, guard, elite, false);
        }

        public EnemyVisual(String id, double x, double y, String name, int hp, int maxHp,
                           boolean windingUp, boolean alerted, boolean guard, boolean elite, boolean dormant) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.name = name;
            this.hp = hp;
            this.maxHp = maxHp;
            this.windingUp = windingUp;
            this.alerted = alerted;
            this.guard = guard;
            this.elite = elite;
            this.dormant = dormant;
        }
    }

    public static final class DragonBreathVisual {
        public final int originX, originY;
        public final int targetX, targetY;
        public double progress = 0.0;

        public DragonBreathVisual(int originX, int originY, int targetX, int targetY) {
            this.originX = originX;
            this.originY = originY;
            this.targetX = targetX;
            this.targetY = targetY;
        }
    }

    public static final class ChestBurstVisual {
        public final int x;
        public final int y;
        public final ChestType chestType;
        public double progress = 0.0; // 0..1 opening burst progress

        public ChestBurstVisual(int x, int y, ChestType chestType) {
            this.x = x;
            this.y = y;
            this.chestType = chestType;
        }
    }
}
