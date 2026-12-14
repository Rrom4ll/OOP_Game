package dungeon.swing.audio;

import java.awt.GraphicsEnvironment;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Mixes background music and short event sounds on one Java Sound worker. */
public final class SoundManager implements AutoCloseable {
    public enum BackgroundTrack { AMBIENCE, BOSS_FIGHT, SILENT }

    public enum Cue {
        REVOLVER("revolver"), RIFLE("rifle"), RELOAD("revolver-reload"), DART("dart"),
        BOW("bow"), CROSSBOW("crossbow"),
        STEP("step"), SWORD("sword"), ENEMY_HIT("enemy-hit"), PLAYER_HURT("player-hurt"),
        DOOR("door"), CHEST_OPEN("chest-unlock"), PICKUP("pickup"), POTION("potion"),
        SURGE("surge"), CLEAVE("cleave"), BRACE("brace"), FROST_BIND("frost-bind"),
        FIRE_BOLT("fire-bolt"), LIFE_DRAIN("life-drain"),
        DRAGON_ATTACK("dragon-attack"), DRAGON_HURT("dragon-hurt"), BUY("buy"), SELL("sell"),
        LEVEL_UP("level-up"), VICTORY("victory"), DEFEAT("defeat"),
        UI_CLICK("ui-click"), UI_EQUIP("ui-equip"), UI_UNEQUIP("ui-unequip"),
        UI_INVENTORY("ui-inventory"), UI_SKILL("ui-skill");

        private final String fileName;

        Cue(String fileName) {
            this.fileName = fileName;
        }
    }

    private static final AudioFormat FORMAT = new AudioFormat(22_050, 16, 1, true, false);
    private static final int BLOCK_FRAMES = 256;
    private static final int MAX_REQUESTS = 16;
    private static final int MAX_VOICES = 8;
    private static final double BACKGROUND_GAIN = 0.65;
    private static final System.Logger LOG = System.getLogger(SoundManager.class.getName());

    private final Deque<Cue> requests = new ArrayDeque<>();
    private boolean started;
    private boolean workerRunning;
    private boolean closed;
    private BackgroundTrack backgroundTrack = BackgroundTrack.AMBIENCE;
    private boolean muted;
    static final int DEFAULT_VOLUME = 65;
    private int volume = DEFAULT_VOLUME;
    private int playbackGeneration;

    /** Starts loading and playing sound in the background. Headless games keep only the settings. */
    public synchronized void start() {
        if (started || closed) return;
        started = true;
        if (GraphicsEnvironment.isHeadless()) return;

        Thread worker = new Thread(this::runAudio, "dungeon-audio");
        worker.setDaemon(true);
        workerRunning = true;
        worker.start();
    }

    public synchronized boolean play(Cue cue) {
        if (cue == null || !workerRunning || closed || muted || volume == 0) return false;
        if (requests.size() == MAX_REQUESTS) requests.removeFirst();
        requests.addLast(cue);
        notifyAll();
        return true;
    }

    public synchronized void startAmbience() {
        selectBackground(BackgroundTrack.AMBIENCE);
    }

    public synchronized void startBossMusic() {
        selectBackground(BackgroundTrack.BOSS_FIGHT);
    }

    /** Fades out the current background while leaving event cues intact. */
    public synchronized void stopAmbience() {
        selectBackground(BackgroundTrack.SILENT);
    }

    /** The selected background, independent of mute, volume, or audio device availability. */
    public synchronized BackgroundTrack getBackgroundTrack() {
        return backgroundTrack;
    }

    private void selectBackground(BackgroundTrack track) {
        if (closed || backgroundTrack == track) return;
        boolean restart = backgroundTrack == BackgroundTrack.SILENT && track != BackgroundTrack.SILENT;
        backgroundTrack = track;
        if (restart) {
            // Leaving an end screen also cuts off any unfinished victory or defeat cue.
            cutPlayback();
            return;
        }
        notifyAll();
    }

    public synchronized boolean isMuted() {
        return muted;
    }

    public synchronized void setMuted(boolean muted) {
        if (this.muted == muted) return;
        this.muted = muted;
        if (muted) cutPlayback();
        else notifyAll();
    }

    public synchronized int getVolume() {
        return volume;
    }

    public synchronized void setVolume(int percent) {
        volume = Math.clamp(percent, 0, 100);
        if (volume == 0) cutPlayback();
        else notifyAll();
    }

    @Override
    public synchronized void close() {
        if (closed) return;
        closed = true;
        backgroundTrack = BackgroundTrack.SILENT;
        requests.clear();
        notifyAll();
    }

    // Called with the manager lock held. A generation also invalidates voices already being mixed.
    private void cutPlayback() {
        requests.clear();
        playbackGeneration++;
        notifyAll();
    }

    private void runAudio() {
        try {
            MusicLoop ambience = new MusicLoop(load("ambience"));
            MusicLoop bossFight = new MusicLoop(load("bossfight"));
            Map<Cue, short[]> effects = loadEffects();
            synchronized (this) {
                if (closed || (!ambience.isActive(true) && !bossFight.isActive(true) && effects.isEmpty())) return;
            }

            try (SourceDataLine line = AudioSystem.getSourceDataLine(FORMAT)) {
                line.open(FORMAT, BLOCK_FRAMES * FORMAT.getFrameSize() * 4);
                mix(line, ambience, bossFight, effects);
            }
        } catch (LineUnavailableException | RuntimeException e) {
            LOG.log(System.Logger.Level.DEBUG, "Game audio is unavailable", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            synchronized (this) {
                workerRunning = false;
                requests.clear();
            }
        }
    }

    private static Map<Cue, short[]> loadEffects() {
        Map<Cue, short[]> effects = new EnumMap<>(Cue.class);
        for (Cue cue : Cue.values()) {
            short[] samples = load(cue.fileName);
            if (samples.length > 0) effects.put(cue, samples);
        }
        if (!effects.containsKey(Cue.CHEST_OPEN)) {
            short[] legacyChest = load("chest-open");
            short[] fallback = legacyChest.length > 0 ? legacyChest : effects.get(Cue.DOOR);
            if (fallback != null) effects.put(Cue.CHEST_OPEN, fallback);
        }
        return effects;
    }

    private static short[] load(String name) {
        String path = "/audio/" + name + ".wav";
        InputStream resource = SoundManager.class.getResourceAsStream(path);
        if (resource == null) {
            LOG.log(System.Logger.Level.DEBUG, "Sound not found: {0}", path);
            return new short[0];
        }
        try (InputStream buffered = new BufferedInputStream(resource);
             AudioInputStream decoded = AudioSystem.getAudioInputStream(buffered)) {
            if (FORMAT.matches(decoded.getFormat())) return samples(decoded);
            try (AudioInputStream converted = AudioSystem.getAudioInputStream(FORMAT, decoded)) {
                return samples(converted);
            }
        } catch (IOException | UnsupportedAudioFileException | IllegalArgumentException e) {
            LOG.log(System.Logger.Level.DEBUG, "Cannot decode " + path, e);
            return new short[0];
        }
    }

    private static short[] samples(AudioInputStream stream) throws IOException {
        byte[] pcm = stream.readAllBytes();
        short[] samples = new short[pcm.length / FORMAT.getFrameSize()];
        ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);
        return samples;
    }

    private void mix(SourceDataLine line, MusicLoop ambience, MusicLoop bossFight, Map<Cue, short[]> effects)
            throws InterruptedException {
        int frameSize = FORMAT.getFrameSize();
        int frames = Math.min(BLOCK_FRAMES, line.getBufferSize() / frameSize);
        if (frames == 0) return;
        byte[] block = new byte[frames * frameSize];
        List<Voice> voices = new ArrayList<>(MAX_VOICES);
        int generation = 0;
        double masterGain = 0;
        boolean lineStarted = false;

        while (true) {
            int available = line.available();
            boolean flush;
            boolean audible;
            boolean playAmbience;
            boolean playBossFight;
            double targetMaster;
            synchronized (this) {
                if (closed) return;
                flush = generation != playbackGeneration;
                generation = playbackGeneration;
                if (flush) voices.clear();
                audible = !muted && volume > 0;
                playAmbience = backgroundTrack == BackgroundTrack.AMBIENCE;
                playBossFight = backgroundTrack == BackgroundTrack.BOSS_FIGHT;
                targetMaster = volume / 100.0;
                if (!flush) {
                    if (!audible || (!ambience.isActive(playAmbience) && !bossFight.isActive(playBossFight)
                            && voices.isEmpty() && requests.isEmpty())) {
                        wait();
                        continue;
                    }
                    if (lineStarted && available < block.length) {
                        wait(4);
                        continue;
                    }
                }
                while (audible && !requests.isEmpty()) {
                    short[] samples = effects.get(requests.removeFirst());
                    if (samples == null) continue;
                    if (voices.size() == MAX_VOICES) voices.removeFirst();
                    voices.add(new Voice(samples));
                }
            }

            if (flush) {
                line.stop();
                line.flush();
                lineStarted = false;
                masterGain = 0;
                ambience.reset();
                bossFight.reset();
            }
            if (!audible) continue;
            if (!lineStarted) {
                line.start();
                lineStarted = true;
                continue;
            }

            for (int frame = 0; frame < frames; frame++) {
                // Short gain ramps keep volume changes and track switches free of clicks.
                masterGain += Math.clamp(targetMaster - masterGain, -0.004, 0.004);
                double sample = ambience.nextSample(playAmbience) + bossFight.nextSample(playBossFight);
                for (int i = voices.size() - 1; i >= 0; i--) {
                    Voice voice = voices.get(i);
                    sample += voice.samples[voice.position++];
                    if (voice.position == voice.samples.length) voices.remove(i);
                }
                int value = (int) Math.clamp(sample * masterGain, Short.MIN_VALUE, Short.MAX_VALUE);
                int offset = frame * frameSize;
                block[offset] = (byte) value;
                block[offset + 1] = (byte) (value >> 8);
            }
            line.write(block, 0, block.length);
        }
    }

    private static final class MusicLoop {
        private final short[] samples;
        private int position;
        private double gain;

        MusicLoop(short[] samples) {
            this.samples = samples;
        }

        boolean isActive(boolean selected) {
            return gain > 0 || (selected && samples.length > 0);
        }

        double nextSample(boolean selected) {
            if (samples.length == 0) return 0;
            double targetGain = selected ? BACKGROUND_GAIN : 0;
            gain += Math.clamp(targetGain - gain, -0.0015, 0.0015);
            if (gain == 0) {
                position = 0;
                return 0;
            }
            double sample = samples[position] * gain;
            position = (position + 1) % samples.length;
            return sample;
        }

        void reset() {
            position = 0;
            gain = 0;
        }
    }

    private static final class Voice {
        final short[] samples;
        int position;

        Voice(short[] samples) {
            this.samples = samples;
        }
    }
}
