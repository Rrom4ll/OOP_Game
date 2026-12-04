package dungeon.swing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * Manages transient 4-second lower-left toasts and the persistent Journal message history.
 * Critical messages remain readable in the Journal after their toast expires.
 */
public final class MessageFeed {
    public static final double TOAST_DURATION_SECONDS = 4.0;
    public static final double TOAST_FADE_SECONDS = 0.6;
    private static final int MAX_VISIBLE_TOASTS = 4;
    private static final int MAX_JOURNAL_ENTRIES = 250;

    public enum Kind {
        INFO,
        COMBAT_HIT,
        COMBAT_HURT,
        HEAL,
        EXP,
        KEY_GOLD,
        WARNING,
        EQUIP,
        VICTORY,
        GAME_OVER
    }

    public static final class Entry {
        public final String text;
        public final Kind kind;
        public final int actionNumber;
        private double ageSeconds;

        public Entry(String text, Kind kind, int actionNumber) {
            this.text = text;
            this.kind = kind;
            this.actionNumber = actionNumber;
            this.ageSeconds = 0.0;
        }

        public double getAgeSeconds() {
            return ageSeconds;
        }

        public float getOpacity() {
            double remaining = TOAST_DURATION_SECONDS - ageSeconds;
            if (remaining <= 0.0) {
                return 0.0f;
            }
            if (remaining < TOAST_FADE_SECONDS) {
                return (float) Math.max(0.0, Math.min(1.0, remaining / TOAST_FADE_SECONDS));
            }
            return 1.0f;
        }
    }

    private final ArrayList<Entry> journal = new ArrayList<>();
    private final ArrayList<Entry> activeToasts = new ArrayList<>();

    public void clear() {
        journal.clear();
        activeToasts.clear();
    }

    /**
     * Records a message in both the persistent Journal and the transient toast stack.
     */
    public void post(String text, Kind kind, int actionNumber) {
        if (text == null || text.isEmpty()) {
            return;
        }
        Entry journalEntry = new Entry(text, kind, actionNumber);
        journal.add(journalEntry);
        while (journal.size() > MAX_JOURNAL_ENTRIES) {
            journal.remove(0);
        }
        addToastOnly(text, kind, actionNumber);
    }

    /**
     * Records a message in the persistent Journal without popping a HUD toast.
     */
    public void recordJournalOnly(String text, Kind kind, int actionNumber) {
        if (text == null || text.isEmpty()) {
            return;
        }
        journal.add(new Entry(text, kind, actionNumber));
        while (journal.size() > MAX_JOURNAL_ENTRIES) {
            journal.remove(0);
        }
    }

    /**
     * Shows a transient toast only (e.g., initial minimal control reminder or duplicate bump notice).
     */
    public void addToastOnly(String text, Kind kind, int actionNumber) {
        if (text == null || text.isEmpty()) {
            return;
        }
        // Avoid stacking identical consecutive toasts (e.g. bumping a wall repeatedly).
        if (!activeToasts.isEmpty()) {
            Entry last = activeToasts.get(activeToasts.size() - 1);
            if (last.text.equals(text) && last.kind == kind) {
                last.ageSeconds = 0.0;
                return;
            }
        }
        activeToasts.add(new Entry(text, kind, actionNumber));
        while (activeToasts.size() > MAX_VISIBLE_TOASTS) {
            activeToasts.remove(0);
        }
    }

    public void update(double dtSeconds) {
        if (dtSeconds <= 0.0) {
            return;
        }
        Iterator<Entry> it = activeToasts.iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            e.ageSeconds += dtSeconds;
            if (e.ageSeconds >= TOAST_DURATION_SECONDS) {
                it.remove();
            }
        }
    }

    public List<Entry> getActiveToasts() {
        return Collections.unmodifiableList(activeToasts);
    }

    public List<Entry> getJournalEntries() {
        return Collections.unmodifiableList(journal);
    }
}
