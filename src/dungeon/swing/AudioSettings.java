package dungeon.swing;

import java.util.prefs.Preferences;

record AudioSettings(int volume, boolean muted) {
    private static final String KEY = "audio";

    AudioSettings {
        volume = Math.clamp(volume, 0, 100);
    }

    static AudioSettings load() {
        String value = Preferences.userNodeForPackage(AudioSettings.class).get(KEY, "");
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

    void save() {
        Preferences.userNodeForPackage(AudioSettings.class).put(KEY, volume + "," + muted);
    }
}
