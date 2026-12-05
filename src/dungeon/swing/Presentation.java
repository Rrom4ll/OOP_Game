package dungeon.swing;

import dungeon.ChestType;

import java.awt.Color;

/**
 * View-only mutable presentation state consumed by {@link SceneRenderer} on the Swing EDT.
 * Contains no business or domain rules.
 */
public final class Presentation {
    public double cameraX = 3.5, cameraY = 21.5;
    public double cameraAngle = -Math.PI / 2; // NORTH; EAST=0, SOUTH=PI/2, WEST=PI
    public double timeSeconds = 0;
    public double walkBob = 0; // 0..1, visual step progress
    public double swordSwing = -1; // -1 idle, 0..1 swing/strike progress (also for unarmed)
    public double playerHurt = 0; // 0..1 intensity
    public EnemyVisual combatEnemy = null;
    public ChestBurstVisual chestBurst = null;
    public String floatingText = null;
    public Color floatingColor = Color.RED;
    public double floatingAge = 0; // seconds since impact
    public int floatingWorldX = -1, floatingWorldY = -1;

    public static final class EnemyVisual {
        public int x, y, hp, maxHp;
        public String name;
        public double opacity = 1, recoil = 0, lunge = 0;

        public EnemyVisual(int x, int y, String name, int hp, int maxHp) {
            this.x = x;
            this.y = y;
            this.name = name;
            this.hp = hp;
            this.maxHp = maxHp;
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
