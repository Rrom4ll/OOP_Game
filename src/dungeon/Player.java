package dungeon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Player {
    private static final int START_LEVEL = 1;
    private static final int START_MAX_HP = 20;
    private static final int BASE_ATTACK_AT_LEVEL_1 = 2;

    private int x;
    private int y;
    private Direction direction;
    private int level;
    private int hp;
    private int maxHp;
    private int exp;
    private Weapon equippedWeapon;
    private Armor equippedArmor;
    private final ArrayList<Item> inventory;

    public Player(int startX, int startY, Direction startDirection) {
        this.x = startX;
        this.y = startY;
        this.direction = startDirection;
        this.level = START_LEVEL;
        this.maxHp = START_MAX_HP;
        this.hp = START_MAX_HP;
        this.exp = 0;
        this.equippedWeapon = null;
        this.equippedArmor = null;
        this.inventory = new ArrayList<>();
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public Direction getDirection() {
        return direction;
    }

    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public void turnLeft() {
        this.direction = direction.turnLeft();
    }

    public void turnRight() {
        this.direction = direction.turnRight();
    }

    public int getLevel() {
        return level;
    }

    public int getHp() {
        return hp;
    }

    public int getMaxHp() {
        return maxHp;
    }

    public int getExp() {
        return exp;
    }

    public int getExpThreshold() {
        return 10 + 5 * (level - 1);
    }

    public int getBaseAttack() {
        return BASE_ATTACK_AT_LEVEL_1 + (level - 1);
    }

    public int getAttack() {
        int bonus = equippedWeapon != null ? equippedWeapon.getAttackBonus() : 0;
        return getBaseAttack() + bonus;
    }

    public int getDefense() {
        return equippedArmor != null ? equippedArmor.getDefenseBonus() : 0;
    }

    public Weapon getEquippedWeapon() {
        return equippedWeapon;
    }

    public Armor getEquippedArmor() {
        return equippedArmor;
    }

    public boolean isAlive() {
        return hp > 0;
    }

    public List<Item> getInventory() {
        return Collections.unmodifiableList(inventory);
    }

    public void addItem(Item item) {
        if (item != null) {
            inventory.add(item);
        }
    }

    public boolean removeItem(Item item) {
        return inventory.remove(item);
    }

    public void equipWeapon(Weapon weapon) {
        this.equippedWeapon = weapon;
    }

    public void equipArmor(Armor armor) {
        this.equippedArmor = armor;
    }

    public int takeDamage(int rawDamage) {
        if (!isAlive() || rawDamage <= 0) {
            return 0;
        }
        int actual = Math.min(rawDamage, hp);
        hp = Math.max(0, hp - actual);
        return actual;
    }

    public int heal(int amount) {
        if (!isAlive() || amount <= 0 || hp >= maxHp) {
            return 0;
        }
        int actual = Math.min(amount, maxHp - hp);
        hp = Math.min(maxHp, hp + actual);
        return actual;
    }

    /**
     * Grants EXP and performs any resulting level-ups.
     * Current HP intentionally remains unchanged on level-up.
     */
    public int gainExp(int amount) {
        if (amount <= 0 || !isAlive()) {
            return 0;
        }
        exp += amount;
        int levelsGained = 0;
        while (exp >= getExpThreshold()) {
            exp -= getExpThreshold();
            level++;
            maxHp += 5;
            levelsGained++;
        }
        return levelsGained;
    }

    public KeyItem findKey(String keyType) {
        if (keyType == null) {
            return null;
        }
        for (Item item : inventory) {
            if (item instanceof KeyItem) {
                KeyItem key = (KeyItem) item;
                if (keyType.equalsIgnoreCase(key.getKeyType())) {
                    return key;
                }
            }
        }
        return null;
    }

    public KeyItem consumeKey(String keyType) {
        KeyItem key = findKey(keyType);
        if (key != null) {
            inventory.remove(key);
        }
        return key;
    }

    public int countKeys(String keyType) {
        int count = 0;
        for (Item item : inventory) {
            if (item instanceof KeyItem) {
                KeyItem key = (KeyItem) item;
                if (keyType.equalsIgnoreCase(key.getKeyType())) {
                    count++;
                }
            }
        }
        return count;
    }
}
