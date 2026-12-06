package dungeon.skill;

import java.util.ArrayList;
import java.util.List;

/**
 * Ordered list of equipped skill IDs with a limited number of slots.
 * It does not own learned skills or check threats; callers (Player/Game) validate those.
 */
public final class SkillLoadout {
    public static final int INITIAL_CAPACITY = 1;
    public static final int MAX_CAPACITY = 4;

    private final String[] slots = new String[MAX_CAPACITY];
    private int capacity = INITIAL_CAPACITY;

    /** Returns an immutable compact snapshot of equipped IDs (no gaps), sorted by slot. */
    public List<String> equipped() {
        List<String> result = new ArrayList<>(MAX_CAPACITY);
        for (int i = 0; i < capacity; i++) {
            if (slots[i] != null) {
                result.add(slots[i]);
            }
        }
        return List.copyOf(result);
    }

    public int capacity() {
        return capacity;
    }

    public boolean contains(String id) {
        return indexOf(id) >= 0;
    }

    /** Returns the ID in the slot, or null if empty or outside unlocked capacity. */
    public String at(int index) {
        return index < 0 || index >= capacity ? null : slots[index];
    }

    /** Returns the slot index of the ID, or -1 if unassigned or null. */
    public int indexOf(String id) {
        if (id == null) {
            return -1;
        }
        for (int i = 0; i < capacity; i++) {
            if (id.equals(slots[i])) {
                return i;
            }
        }
        return -1;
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
     * Equips a skill into a stable slot. Rejects null/blank IDs.
     * Index -1 auto-fills the earliest empty slot (false if full or already equipped).
     * A valid explicit index (0..capacity-1) targets that exact slot: it replaces the
     * occupant, or moves an already assigned skill there, swapping with the prior
     * occupant if any. Assigning to its current slot is an idempotent success.
     * Any other index is rejected.
     */
    public boolean equip(String id, int index) {
        if (id == null || id.isBlank() || index < -1 || index >= capacity) {
            return false;
        }
        int current = indexOf(id);
        if (index == -1) {
            if (current >= 0) {
                return false;
            }
            for (int i = 0; i < capacity; i++) {
                if (slots[i] == null) {
                    slots[i] = id;
                    return true;
                }
            }
            return false;
        }
        if (current == index) {
            return true;
        }
        if (current >= 0) {
            slots[current] = slots[index];
        }
        slots[index] = id;
        return true;
    }
}
