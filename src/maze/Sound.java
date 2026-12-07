package maze;

import java.io.ByteArrayInputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;

/**
 * Sound effects synthesised in code, so the project needs no audio files.
 * Every call is safe on a machine without audio: failures are ignored.
 */
public final class Sound {
    static final float RATE = 44100f;
    private static volatile boolean muted;
    private static final ExecutorService PLAYER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "sound");
        t.setDaemon(true);
        return t;
    });

    private Sound() { }

    public static boolean toggleMute() { muted = !muted; return muted; }
    public static boolean muted() { return muted; }

    public static void move()    { play("move"); }
    public static void bump()    { play("bump"); }
    public static void hint()    { play("hint"); }
    public static void win()     { play("win"); }
    public static void restart() { play("restart"); }
    public static void level()   { play("level"); }

    private static void play(String name) {
        if (muted) return;
        PLAYER.execute(() -> {
            try {
                byte[] pcm = render(name);
                AudioFormat fmt = new AudioFormat(RATE, 16, 1, true, false);
                Clip clip = AudioSystem.getClip();
                clip.open(new AudioInputStream(new ByteArrayInputStream(pcm), fmt, pcm.length / 2));
                clip.addLineListener(e -> { if (e.getType() == LineEvent.Type.STOP) clip.close(); });
                clip.start();
            } catch (Exception | LinkageError ignored) {
                // no audio device: the game still works silently
            }
        });
    }

    /** 16-bit little-endian mono PCM for a named effect. */
    static byte[] render(String name) {
        switch (name) {
            case "move":    return pcm(tone(560, 760, 55, 0.30, false));
            case "bump":    return pcm(tone(150, 90, 110, 0.40, true));
            case "hint":    return pcm(join(tone(740, 740, 80, 0.28, false), tone(988, 988, 120, 0.28, false)));
            case "restart": return pcm(tone(620, 260, 220, 0.30, false));
            case "level":   return pcm(join(tone(523, 523, 80, 0.28, false), tone(659, 659, 80, 0.28, false),
                                            tone(784, 784, 140, 0.28, false)));
            case "win":     return pcm(join(tone(523, 523, 110, 0.30, false), tone(659, 659, 110, 0.30, false),
                                            tone(784, 784, 110, 0.30, false), tone(1047, 1047, 420, 0.32, false)));
            default: throw new IllegalArgumentException(name);
        }
    }

    /** One note gliding from f0 to f1 Hz with a fast attack and an exponential decay. */
    private static double[] tone(double f0, double f1, int ms, double volume, boolean rough) {
        int n = (int) (RATE * ms / 1000);
        double[] out = new double[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            phase += 2 * Math.PI * (f0 + (f1 - f0) * t) / RATE;
            double wave = Math.sin(phase) + 0.25 * Math.sin(2 * phase);
            if (rough) wave = Math.signum(Math.sin(phase)) * 0.6 + 0.4 * Math.sin(3 * phase); // buzzy thud
            double attack = Math.min(1, i / (RATE * 0.004));
            out[i] = wave * attack * Math.exp(-3.5 * t) * volume;
        }
        return out;
    }

    private static double[] join(double[]... parts) {
        int total = 0;
        for (double[] p : parts) total += p.length;
        double[] all = new double[total];
        int at = 0;
        for (double[] p : parts) { System.arraycopy(p, 0, all, at, p.length); at += p.length; }
        return all;
    }

    private static byte[] pcm(double[] samples) {
        byte[] bytes = new byte[samples.length * 2];
        for (int i = 0; i < samples.length; i++) {
            int v = (int) Math.max(-32768, Math.min(32767, samples[i] * 32767));
            bytes[2 * i] = (byte) v;
            bytes[2 * i + 1] = (byte) (v >> 8);
        }
        return bytes;
    }
}
