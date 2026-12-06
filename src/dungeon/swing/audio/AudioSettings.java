package dungeon.swing.audio;

import java.util.prefs.Preferences;

public record AudioSettings(int volume, boolean muted) {
    private static final String KEY = "audio";
    private static final String PREFERENCES_NODE = "/dungeon/swing";

    public AudioSettings {
        volume = Math.clamp(volume, 0, 100);
    }

    public static AudioSettings load() {
        String value = Preferences.userRoot().node(PREFERENCES_NODE).get(KEY, "");
        String[] parts = value.split(",");
        if (parts.length == 2) {
            try {
                return new AudioSettings(Integer.parseInt(parts[0]), Boolean.parseBoolean(parts[1]));
            } catch (NumberFormatException ignored) {
                // Older or invalid preferences use the default audio profile.
            }
        }
        return new AudioSettings(SoundManager.DEFAULT_VOLUME, false);
    }

    public void save() {
        Preferences.userRoot().node(PREFERENCES_NODE).put(KEY, volume + "," + muted);
    }
}
