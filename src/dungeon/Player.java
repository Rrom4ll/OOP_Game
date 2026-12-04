package dungeon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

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
    private int mana = 10;
    private int maxMana = 10;
    private int wishdomPoints;
    private final Set<String> learnedSkillIds = new HashSet<>();
    private final Set<String> viewedSkillIds = new HashSet<>();
    private PendingSkillEffect pendingSkillEffect;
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

    public int getMana() { return mana; }
    public int getMaxMana() { return maxMana; }
    public int getWishdomPoints() { return wishdomPoints; }
    public PendingSkillEffect getPendingSkillEffect() { return pendingSkillEffect; }

    public int getPendingAttackBonus() {
        return pendingSkillEffect == null ? 0 : pendingSkillEffect.getAttackBonus();
    }

    public String getAttackDisplay() {
        int bonus = getPendingAttackBonus();
        return Integer.toString(getAttack()) + (bonus > 0 ? " (+" + bonus + ")" : "");
    }

    public int restoreMana(int amount) {
        if (!isAlive() || amount <= 0) return 0;
        int restored = Math.min(amount, maxMana - mana);
        mana += restored;
        return restored;
    }

    public boolean spendMana(int amount) {
        if (!isAlive() || amount < 0 || amount > mana) return false;
        mana -= amount;
        return true;
    }

    public void addWishdomPoints(int amount) {
        if (isAlive() && amount > 0) wishdomPoints += amount;
    }

    public List<Skill> getAvailableSkills() {
        List<Skill> available = new ArrayList<>();
        for (Skill skill : SkillCatalog.getAll()) {
            if (level >= skill.getRequiredLevel()) available.add(skill);
        }
        return Collections.unmodifiableList(available);
    }

    public List<Skill> getLearnedSkills() {
        List<Skill> learned = new ArrayList<>();
        for (Skill skill : SkillCatalog.getAll()) {
            if (hasLearnedSkill(skill)) learned.add(skill);
        }
        return Collections.unmodifiableList(learned);
    }

    public boolean hasLearnedSkill(Skill skill) {
        return skill != null && learnedSkillIds.contains(skill.getId());
    }

    public boolean hasViewedSkill(Skill skill) {
        return skill != null && viewedSkillIds.contains(skill.getId());
    }

    public void markSkillViewed(Skill skill) {
        if (isAlive() && skill != null && level >= skill.getRequiredLevel()
                && SkillCatalog.findById(skill.getId()) == skill) viewedSkillIds.add(skill.getId());
    }

    public boolean learnSkill(Skill skill) {
        if (!isAlive() || skill == null || SkillCatalog.findById(skill.getId()) != skill
                || level < skill.getRequiredLevel() || hasLearnedSkill(skill)
                || wishdomPoints < skill.getWpCost()) return false;
        wishdomPoints -= skill.getWpCost();
        learnedSkillIds.add(skill.getId());
        return true;
    }

    public boolean activateSkill(Skill skill) {
        if (!isAlive() || skill == null || SkillCatalog.findById(skill.getId()) != skill
                || !hasLearnedSkill(skill) || pendingSkillEffect != null || mana < skill.getManaCost()) return false;
        PendingSkillEffect effect = skill.createEffect();
        if (!spendMana(skill.getManaCost())) return false;
        pendingSkillEffect = effect;
        return true;
    }

    /** Only Game.resolveCombat calls this, after checking that a living enemy is attacked. */
    public int consumePendingAttackBonus() {
        int bonus = getPendingAttackBonus();
        pendingSkillEffect = null;
        return bonus;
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
        if (!isAlive()) pendingSkillEffect = null;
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
            maxMana += 2;
            restoreMana(5);
            addWishdomPoints(1);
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
