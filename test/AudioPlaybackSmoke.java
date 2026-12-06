import dungeon.swing.audio.SoundManager;

import java.awt.GraphicsEnvironment;
import javax.sound.sampled.*;

/** Optional real-device smoke test. Excluded from headless/CI suites; --play explicitly enables output. */
public final class AudioPlaybackSmoke {
    public static void main(String[] args) throws Exception {
        if(args.length!=1||!args[0].equals("--play"))throw new IllegalArgumentException("Use --play to enable a short audio smoke test");
        if(GraphicsEnvironment.isHeadless())throw new IllegalStateException("Requires -Djava.awt.headless=false");
        AudioFormat format=new AudioFormat(22_050,16,1,true,false);
        try(SourceDataLine line=AudioSystem.getSourceDataLine(format)) {
            line.open(format);System.out.println("Default output opened: "+line.getLineInfo());
        }
        try(SoundManager sound=new SoundManager()) {
            sound.start();Thread.sleep(1000);
            if(!sound.play(SoundManager.Cue.CHEST_OPEN))throw new AssertionError("Audio worker unavailable after startup");
            Thread.sleep(300);sound.setMuted(true);Thread.sleep(100);sound.setMuted(false);
            sound.setVolume(35);
            if(!sound.play(SoundManager.Cue.SURGE))throw new AssertionError("Audio worker unavailable after unmute");
            Thread.sleep(300);sound.stopAmbience();Thread.sleep(200);sound.startAmbience();Thread.sleep(150);
        }
        for(int i=0;i<100;i++) {
            boolean active=Thread.getAllStackTraces().keySet().stream().anyMatch(t->t.getName().equals("dungeon-audio")&&t.isAlive());
            if(!active){System.out.println("AudioPlaybackSmoke: device, playback requests, mute/volume, restart and worker shutdown passed.");return;}
            Thread.sleep(25);
        }
        throw new AssertionError("Audio worker did not close");
    }
}
