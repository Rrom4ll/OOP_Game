package dungeon.game;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.enemy.RoleBehavior;
import dungeon.item.Accessory;
import dungeon.item.EquipmentSlot;
import dungeon.world.DungeonMap;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import static dungeon.item.Accessory.Kind.*;

/** Turn windows use the number of the paid action, including its enemy phase. */
final class AccessoryEffects {
    private final Player owner;
    private int third, spells, lastHit, lastCost, lastMove, moves, guarded, nextHeal;
    private int bell, dodge, anchorUntil, phase;
    private String attacker, previousSpell;
    private Enemy previousTarget, fallen;
    private int fire, poison;
    private boolean bossWarning;
    private final Set<String> incomingMarks = new HashSet<>();

    AccessoryEffects(Player player) { owner = player; }

    private int power(Accessory.Kind kind) {
        Accessory a = owner.accessory(kind.slot);
        return a != null && a.kind() == kind ? a.power() : 0;
    }

    void changed(EquipmentSlot slot) {
        switch (slot) {
            case RING -> { third = bell = 0; attacker = null; }
            case HANDS -> { previousTarget = null; previousSpell = null; guarded = 0; }
            case FEET -> { dodge = moves = lastMove = anchorUntil = 0; incomingMarks.clear(); bossWarning = false; }
            case NECK -> { spells = 0; fallen = null; }
            default -> { }
        }
    }

    void newFloor() {
        for (EquipmentSlot slot : EquipmentSlot.values()) changed(slot);
    }

    String progress(EquipmentSlot slot, int turn) {
        Accessory a = owner.accessory(slot);
        if (a == null) return "";
        return switch (a.kind()) {
            case BRIAR -> third + "/3";
            case ECHO -> spells + "/3";
            case BELL -> bell == turn + 1 ? "Counter" : "";
            case CINDER -> previousTarget != null && previousTarget.isAlive() && lastHit == turn
                    ? previousTarget.burnLeft(turn) > 0 ? "Burn +" + a.power() : "Repeat +1" : "";
            case PRISM -> previousSpell != null && lastHit == turn ? "> " + lastCost + " Mana" : "";
            case SLIP -> dodge == turn + 1 ? "Dodge +" + a.power() : "";
            case OATH -> nextHeal > turn + 1 ? "CD " + (nextHeal - turn - 1) : guarded == turn + 1 ? "Counter" : "";
            case ANCHOR -> anchorUntil > turn ? "Guard " + (anchorUntil - turn) : "";
            case ROOT -> lastMove != turn || moves == 0 ? "" : moves >= 2 ? "Root ready" : "1/2";
            case VOW -> owner.getHp() <= owner.getMaxHp()/3 ? "Active" : "HP <= " + owner.getMaxHp()/3;
            default -> "";
        };
    }

    void moving(DungeonMap map, int turn) {
        moves = lastMove == turn - 1 ? moves + 1 : 1;
        lastMove = turn;
        anchorUntil = 0;
        if (power(SLIP) == 0) return;
        int x = owner.getX(), y = owner.getY();
        bossWarning = map.isChargeWarning(x,y) || map.isDragonWarning(x,y) || map.isTreantWarning(x,y);
        incomingMarks.clear();
        for (Enemy e : map.getEnemies()) {
            if ((e.getBehavior() == RoleBehavior.MAGE || e.getBehavior() == RoleBehavior.THORNSPITTER)
                    && e.getWindupProgress() >= 2 && e.getAimedX() == x && e.getAimedY() == y) {
                incomingMarks.add(e.getId());
            }
        }
    }

    void startPhase(int turn) { phase = turn; }

    int incoming(int damage, boolean blocked) {
        if (blocked && power(OATH) > 0) guarded = phase + 1;
        if (phase > 0 && power(ANCHOR) > 0 && lastMove != phase) {
            if (anchorUntil >= phase) {
                anchorUntil = 0;
                return Math.max(1, damage - power(ANCHOR));
            }
            anchorUntil = phase + 2;
        }
        return damage;
    }

    void observe(EnemyTurnEvent e, Consumer<String> log) {
        if (e.damageToPlayer() > 0 && power(BELL) > 0) {
            bell = phase + 1;
            attacker = e.enemyId();
        }
        if (lastMove != phase || e.hitPlayer() || power(SLIP) == 0 || dodge == phase + 1) return;
        boolean avoided = switch (e.kind()) {
            case WARDEN_BRAKE, WARDEN_CRASH, WARDEN_PILLAR, DRAGON_BREATH, TREANT_SWEEP, TREANT_SLAM -> bossWarning;
            case ALERTED -> incomingMarks.contains(e.enemyId());
            default -> false;
        };
        if (avoided) {
            dodge = phase + 1;
            log.accept("Slipstep  +" + power(SLIP) + " next hit this turn.");
        }
    }

    boolean firstHit(int turn) { return lastHit != turn; }

    int direct(Enemy target, int turn, String spell, int cost, boolean melee, Consumer<String> log) {
        if (lastHit == turn) return 0; // one primary target per action
        boolean consecutive = lastHit == turn - 1;
        int counter = bell == turn && target.getId().equals(attacker) ? power(BELL) : 0;
        int step = dodge == turn ? power(SLIP) : 0;
        int vow = owner.getHp() <= owner.getMaxHp()/3 ? power(VOW) : 0;
        int grips = 0, prism = 0;
        if (power(CINDER) > 0 && consecutive && previousTarget == target) {
            if (target.burnLeft(turn - 1) > 0) {
                target.extinguish();
                grips = power(CINDER);
                log.accept("Cinder Grips consumed Burn.");
            } else grips = 1;
        }
        if (melee && guarded == turn && nextHeal <= turn && power(OATH) > 0) {
            int heal = owner.heal(power(OATH));
            if (heal > 0) {
                nextHeal = turn + 4;
                log.accept("Oath  +" + heal + " HP");
            }
        }
        if (spell != null) {
            if (consecutive && previousSpell != null && !spell.equals(previousSpell) && cost > lastCost) prism = power(PRISM);
            if (power(ECHO) > 0 && ++spells == 3) {
                spells = 0;
                int restored = owner.restoreMana(power(ECHO));
                if (restored > 0) log.accept("Echo  +" + restored + " Mana");
            }
        }
        lastHit = turn;
        previousTarget = target;
        previousSpell = spell;
        lastCost = cost;
        int bonus = counter + step + vow + grips + prism;
        if (bonus == 0) return 0;
        int cap = 4;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            Accessory a = owner.accessory(slot);
            if (a != null) cap = Math.max(cap, 4 + a.getRarity().ordinal());
        }
        int capped = Math.min(cap, bonus);
        String source = bonus == counter ? "Bell Ring" : bonus == step ? "Slipstep" : bonus == vow ? "Last Vow"
                : bonus == grips ? "Cinder Grips" : bonus == prism ? "Prism Wraps" : "Gear combo";
        log.accept(source + "  +" + capped + " damage");
        return capped;
    }

    void afterHit(Enemy target, DungeonMap map, int turn, java.util.Random rng, Consumer<String> log) {
        boolean poison = power(BRIAR) > 0 && ++third == 3;
        if (poison) third = 0;
        if (!target.isAlive()) return;
        if (power(EMBER) > 0 && rng.nextInt(100) < power(EMBER)) {
            target.burn(turn, 2);
            log.accept("Ember  Burn 2 turns");
        }
        if (poison) {
            target.poison(turn, power(BRIAR));
            log.accept("Briar  Poison " + power(BRIAR) + " turns");
        }
        if (power(ROOT) > 0 && moves >= 2 && lastMove == turn - 1 && target != map.getBoss()) {
            target.rootUntil(turn + power(ROOT) - 1);
            log.accept("Rootwalk  Rooted " + power(ROOT) + (power(ROOT) == 1 ? " turn" : " turns"));
        }
    }

    void defeated(Enemy enemy, int turn) {
        if (fallen != null || power(ASH) == 0) return;
        fallen = enemy;
        fire = enemy.burnLeft(turn);
        poison = enemy.poisonLeft(turn);
    }

    // Resolve after all primary targets to avoid hitting a corpse twice in a sweep.
    void spread(DungeonMap map, int turn, Consumer<Enemy> onDeath, Consumer<String> log) {
        Enemy source = fallen;
        if (source == null) return;
        Enemy other = map.getEnemies().stream().filter(e -> e.isAlive()
                && Math.abs(e.getX()-source.getX()) + Math.abs(e.getY()-source.getY()) == 1)
                .min(Comparator.comparing(Enemy::getId)).orElse(null);
        if (other != null) {
            if (fire > 0) other.burn(turn, fire);
            else if (poison > 0) other.poison(turn, poison);
            else if (other.takeDamage(power(ASH)) > 0 && !other.isAlive()) onDeath.accept(other);
            log.accept("Ash Locket  " + (fire > 0 ? "Burn" : poison > 0 ? "Poison" : "Spark") + " on " + other.getName());
        }
        fallen = null;
    }
}
