package dungeon;

public class Enemy {
    private final int x;
    private final int y;
    private final String name;
    private final int maxHp;
    private int hp;
    private final int attack;
    private final int expReward;
    private final int wpReward;
    private boolean rewardGranted;

    public Enemy(int x, int y, String name, int maxHp, int attack, int expReward) {
        this(x, y, name, maxHp, attack, expReward, 1);
    }

    public Enemy(int x, int y, String name, int maxHp, int attack, int expReward, int wpReward) {
        this.x = x;
        this.y = y;
        this.name = name;
        this.maxHp = maxHp;
        this.hp = maxHp;
        this.attack = attack;
        this.expReward = expReward;
        this.wpReward = Math.max(0, wpReward);
        this.rewardGranted = false;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public String getName() {
        return name;
    }

    public int getMaxHp() {
        return maxHp;
    }

    public int getHp() {
        return hp;
    }

    public int getAttack() {
        return attack;
    }

    public int getExpReward() {
        return expReward;
    }

    public int getWpReward() { return wpReward; }

    public record Reward(int exp, int wp) {}

    /** Claims both resources atomically, at most once for each defeated enemy. */
    public Reward claimReward() {
        if (isAlive() || rewardGranted) return new Reward(0, 0);
        rewardGranted = true;
        return new Reward(expReward, wpReward);
    }

    public boolean isAlive() {
        return hp > 0;
    }

    public int takeDamage(int rawDamage) {
        if (!isAlive() || rawDamage <= 0) {
            return 0;
        }
        int actual = Math.min(rawDamage, hp);
        hp -= actual;
        if (hp < 0) {
            hp = 0;
        }
        return actual;
    }

    public int claimExpReward() {
        return claimReward().exp();
    }
}
