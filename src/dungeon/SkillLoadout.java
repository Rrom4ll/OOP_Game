package dungeon;

import java.util.ArrayList;
import java.util.List;

/**
 * Ordered list of equipped skill IDs with a limited number of slots.
 * It does not own learned skills or check threats; callers (Player/Game) validate those.
 */
public final class SkillLoadout {
    public static final int INITIAL_CAPACITY = 1;
    public static final int MAX_CAPACITY = 4;

    private final List<String> equipped = new ArrayList<>(MAX_CAPACITY);
    private int capacity = INITIAL_CAPACITY;

    /** Returns an immutable snapshot of the equipped skill IDs, in slot order. */
    public List<String> equipped() {
        return List.copyOf(equipped);
    }

    public int capacity() {
        return capacity;
    }

    public boolean contains(String id) {
        return id != null && equipped.contains(id);
    }

    /** Adds one slot. Returns false if already at maximum capacity. */
    public boolean unlock() {
        if (capacity >= MAX_CAPACITY) {
            return false;
        }
        capacity++;
        return true;
    }

    /**
     * Equips a skill. Rejects null/blank IDs and IDs already equipped.
     * If there is room, the ID is appended and replacementIndex is ignored.
     * If full, the ID replaces the slot at the zero-based replacementIndex,
     * which must be valid; other IDs keep their order.
     */
    public boolean equip(String id, int replacementIndex) {
        if (id == null || id.isBlank() || equipped.contains(id)) {
            return false;
        }
        if (equipped.size() < capacity) {
            equipped.add(id);
            return true;
        }
        if (replacementIndex < 0 || replacementIndex >= equipped.size()) {
            return false;
        }
        equipped.set(replacementIndex, id);
        return true;
    }
}
