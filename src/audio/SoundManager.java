package audio;

import engine.GameEvent;
import io.SettingsManager;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

// All the sound in the game, synthesised in code (no audio files needed): chiptune effects and a looping
// background tune. Every effect has its own clip and restarts instead of stacking, so sounds never pile up.
// If the machine has no audio device the game simply runs silent.
public class SoundManager {
    private static final int RATE = 22050;
    private static final double MUSIC_LEVEL = 0.55;   // the tune sits under the effects
    private static final double DUCK = 0.35;          // music level while paused / unfocused
    private static final int CORRECT_VARIANTS = 5;    // the "sorted!" blip rises with the streak

    private enum Wave {SQUARE, PULSE, TRIANGLE, SAW, NOISE}
    private enum Sfx {CLICK, GRAB, COMBO, WRONG, MISS, SPLIT, LIFE, BONUS, LEVEL_UP, WIN, GAME_OVER, ACHIEVEMENT}

    private final Map<Sfx, Clip> clips = new EnumMap<>(Sfx.class);
    private final Clip[] correct = new Clip[CORRECT_VARIANTS];
    private Clip music;
    private boolean available = true;
    private double appliedSfx = -1;
    private double appliedMusic = -1;

    public SoundManager(){
        try{
            AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
            for(Sfx sfx : Sfx.values()){
                clips.put(sfx, open(format, buildSfx(sfx)));
            }
            for(int i = 0; i < CORRECT_VARIANTS; i++){
                correct[i] = open(format, buildCorrect(i));
            }
            music = open(format, buildMusic());
        }catch(Throwable t){
            available = false;
            System.err.println("Audio unavailable, running silent: " + t);
        }
    }

    // ================= control =================

    public void startMusic(){
        if(!available || music == null || music.isRunning()) return;
        try{
            music.setFramePosition(0);
            music.loop(Clip.LOOP_CONTINUOUSLY);
        }catch(Exception e){}
    }

    // call every tick: applies the volume settings when they change (cheap when nothing changed)
    public void sync(SettingsManager settings, boolean ducked){
        if(!available) return;

        double sfx = settings.isMuted() ? 0 : settings.getSfxVolume();
        double mus = settings.isMuted() ? 0 : settings.getMusicVolume() * MUSIC_LEVEL * (ducked ? DUCK : 1.0);

        if(sfx != appliedSfx){
            appliedSfx = sfx;
            for(Clip clip : clips.values()) setVolume(clip, sfx);
            for(Clip clip : correct) setVolume(clip, sfx);
        }
        if(mus != appliedMusic){
            appliedMusic = mus;
            setVolume(music, mus);
        }
    }

    public void close(){
        if(!available) return;
        try{
            if(music != null) music.close();
            for(Clip clip : clips.values()) clip.close();
            for(Clip clip : correct) if(clip != null) clip.close();
        }catch(Exception e){}
    }

    // ================= events -> sounds =================

    public void onEvent(GameEvent e){
        if(!available) return;

        switch(e.getType()){
            case UI_CLICK: play(clips.get(Sfx.CLICK)); break;
            case GRAB: play(clips.get(Sfx.GRAB)); break;
            case SORTED: play(correct[Math.max(0, Math.min(CORRECT_VARIANTS - 1, e.getExtra() - 1))]); break;
            case STREAK: play(clips.get(Sfx.COMBO)); break;
            case GOLDEN: play(clips.get(Sfx.BONUS)); break;
            case WRONG:
            case UNSPLIT:
            case NEEDS_SPLIT: play(clips.get(Sfx.WRONG)); break;
            case MISSED: play(clips.get(Sfx.MISS)); break;
            case SPLIT: play(clips.get(Sfx.SPLIT)); break;
            case EXTRA_LIFE: play(clips.get(Sfx.LIFE)); break;
            case STAGE_UP:
            case LEVEL_COMPLETE: play(clips.get(Sfx.LEVEL_UP)); break;
            case VICTORY:
            case RECORD: play(clips.get(Sfx.WIN)); break;
            case GAME_OVER: play(clips.get(Sfx.GAME_OVER)); break;
            case ACHIEVEMENT: play(clips.get(Sfx.ACHIEVEMENT)); break;
            default: break;
        }
    }

    private void play(Clip clip){
        if(clip == null) return;
        try{
            clip.stop();
            clip.setFramePosition(0);
            clip.start();
        }catch(Exception e){}
    }

    // 0..1 -> decibels (squared so the slider feels even); 0 = silent
    private void setVolume(Clip clip, double volume){
        if(clip == null) return;
        try{
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            float db;
            if(volume <= 0.001){
                db = gain.getMinimum();
            }else{
                db = (float) (20 * Math.log10(volume * volume));
                db = Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db));
            }
            gain.setValue(db);
        }catch(Exception e){}
    }

    private Clip open(AudioFormat format, float[] samples) throws Exception {
        byte[] data = new byte[samples.length * 2];
        for(int i = 0; i < samples.length; i++){
            int v = (int) Math.max(-32767, Math.min(32767, samples[i] * 32767));
            data[2 * i] = (byte) (v & 0xFF);
            data[2 * i + 1] = (byte) ((v >> 8) & 0xFF);
        }
        Clip clip = AudioSystem.getClip();
        clip.open(format, data, 0, data.length);
        return clip;
    }

    // ================= synthesis =================

    private static double mtof(double midi){
        return 440.0 * Math.pow(2, (midi - 69) / 12.0);
    }

    // a little multi-note canvas: note(startSecond, freqFrom, freqTo, seconds, wave, volume, decay)
    private static final class Track {
        final float[] buf;
        private final Random noise = new Random(7);

        Track(double seconds){
            buf = new float[(int) (seconds * RATE)];
        }

        void note(double start, double f0, double f1, double dur, Wave wave, double vol, double decay){
            int s0 = (int) (start * RATE);
            int n = (int) (dur * RATE);
            double phase = 0;
            for(int i = 0; i < n && s0 + i < buf.length; i++){
                double p = (double) i / n;
                phase += (f0 + (f1 - f0) * p) / RATE;
                phase -= Math.floor(phase);

                double v;
                switch(wave){
                    case SQUARE: v = phase < 0.5 ? 1 : -1; break;
                    case PULSE: v = phase < 0.25 ? 1 : -1; break;
                    case TRIANGLE: v = 4 * Math.abs(phase - 0.5) - 1; break;
                    case SAW: v = 2 * phase - 1; break;
                    default: v = noise.nextDouble() * 2 - 1; break;
                }

                double attack = Math.min(1, i / (RATE * 0.003));
                double release = Math.min(1, (n - i) / (RATE * 0.01));   // no clicks at either end
                buf[s0 + i] += (float) (v * vol * attack * release * Math.exp(-decay * p));
            }
        }
    }

    private float[] buildCorrect(int variant){
        int[] scale = {0, 2, 4, 5, 7};
        double base = 72 + scale[variant];
        Track t = new Track(0.22);
        t.note(0, mtof(base), mtof(base), 0.08, Wave.SQUARE, 0.26, 1.5);
        t.note(0.05, mtof(base + 12), mtof(base + 12), 0.14, Wave.SQUARE, 0.24, 2.2);
        return t.buf;
    }

    private float[] buildSfx(Sfx sfx){
        Track t;
        switch(sfx){
            case CLICK:
                t = new Track(0.06);
                t.note(0, 1300, 900, 0.05, Wave.SQUARE, 0.2, 2);
                return t.buf;
            case GRAB:
                t = new Track(0.08);
                t.note(0, 420, 640, 0.06, Wave.PULSE, 0.2, 1.5);
                return t.buf;
            case COMBO:
                t = new Track(0.45);
                int[] arp = {72, 76, 79, 84};
                for(int i = 0; i < arp.length; i++){
                    t.note(i * 0.055, mtof(arp[i]), mtof(arp[i]), 0.1, Wave.PULSE, 0.26, 2);
                }
                return t.buf;
            case WRONG:
                t = new Track(0.4);
                t.note(0, 180, 70, 0.35, Wave.SQUARE, 0.28, 1.2);
                t.note(0, 90, 50, 0.35, Wave.SAW, 0.2, 1.2);
                return t.buf;
            case MISS:
                t = new Track(0.4);
                t.note(0, 1, 1, 0.25, Wave.NOISE, 0.16, 3);
                t.note(0, 330, 110, 0.35, Wave.TRIANGLE, 0.35, 1.5);
                return t.buf;
            case SPLIT:
                t = new Track(0.15);
                t.note(0, 1, 1, 0.05, Wave.NOISE, 0.2, 2);
                t.note(0.02, 700, 1400, 0.09, Wave.SQUARE, 0.2, 1.5);
                return t.buf;
            case LIFE:
                t = new Track(0.6);
                int[] heal = {67, 71, 74, 79, 83, 86};
                for(int i = 0; i < heal.length; i++){
                    t.note(i * 0.07, mtof(heal[i]), mtof(heal[i]), 0.12, Wave.TRIANGLE, 0.34, 1.6);
                }
                return t.buf;
            case BONUS:
                t = new Track(0.45);
                t.note(0, 1500, 2400, 0.09, Wave.SQUARE, 0.18, 1.5);
                t.note(0.08, 2000, 3200, 0.09, Wave.SQUARE, 0.18, 1.5);
                t.note(0.16, 2600, 3600, 0.2, Wave.PULSE, 0.18, 2.2);
                return t.buf;
            case LEVEL_UP:
                t = new Track(0.9);
                t.note(0, mtof(72), mtof(72), 0.11, Wave.PULSE, 0.26, 1);
                t.note(0.1, mtof(76), mtof(76), 0.11, Wave.PULSE, 0.26, 1);
                t.note(0.2, mtof(79), mtof(79), 0.11, Wave.PULSE, 0.26, 1);
                t.note(0.3, mtof(84), mtof(84), 0.55, Wave.PULSE, 0.28, 1.8);
                return t.buf;
            case WIN:
                t = new Track(1.6);
                int[] fan = {67, 72, 76, 79, 84, 79, 84, 88};
                for(int i = 0; i < fan.length; i++){
                    boolean last = i == fan.length - 1;
                    t.note(i * 0.12, mtof(fan[i]), mtof(fan[i]), last ? 0.6 : 0.14, Wave.PULSE, 0.26, last ? 1.6 : 1);
                    t.note(i * 0.12, mtof(fan[i] - 12), mtof(fan[i] - 12), last ? 0.6 : 0.14, Wave.TRIANGLE, 0.28, last ? 1.6 : 1);
                }
                return t.buf;
            case GAME_OVER:
                t = new Track(1.3);
                int[] fall = {67, 65, 64, 60};
                for(int i = 0; i < fall.length; i++){
                    boolean last = i == fall.length - 1;
                    t.note(i * 0.24, mtof(fall[i]), mtof(fall[i]) * (last ? 0.9 : 1), last ? 0.55 : 0.22, Wave.SAW, 0.2, 1.2);
                    t.note(i * 0.24, mtof(fall[i] - 12), mtof(fall[i] - 12), last ? 0.55 : 0.22, Wave.TRIANGLE, 0.3, 1.2);
                }
                return t.buf;
            default:   // ACHIEVEMENT
                t = new Track(0.6);
                t.note(0, mtof(81), mtof(81), 0.1, Wave.PULSE, 0.24, 1);
                t.note(0.09, mtof(88), mtof(88), 0.45, Wave.PULSE, 0.24, 2.4);
                t.note(0.09, mtof(76), mtof(76), 0.45, Wave.TRIANGLE, 0.28, 2.4);
                return t.buf;
        }
    }

    // 8 bars (~15 s) in A minor: Am - F - C - G, a bouncy bass, an arpeggio lead and a soft hi-hat.
    // The second half plays a different arpeggio so the loop doesn't feel like one bar on repeat.
    private float[] buildMusic(){
        double step = 60.0 / 132 / 2;   // one eighth note
        int bars = 8;
        Track t = new Track(bars * 8 * step);

        int[] bassRoot = {45, 41, 48, 43};
        int[][] chord = {{69, 72, 76}, {65, 69, 72}, {67, 72, 76}, {67, 71, 74}};
        int[] bassPattern = {0, 0, 12, 0, 0, 0, 12, 0};
        int[] arpA = {0, 1, 2, 1, 0, 1, 2, 1};
        int[] arpB = {0, 2, 1, 2, 0, 2, 1, 2};

        for(int bar = 0; bar < bars; bar++){
            int harmony = bar % 4;
            int[] arp = bar < 4 ? arpA : arpB;
            for(int s = 0; s < 8; s++){
                double start = (bar * 8 + s) * step;

                double bass = mtof(bassRoot[harmony] + bassPattern[s]);
                t.note(start, bass, bass, step * 0.9, Wave.TRIANGLE, 0.34, 1.2);

                int midi = chord[harmony][arp[s]] + ((bar == 7 && s >= 4) ? 12 : 0);
                t.note(start, mtof(midi), mtof(midi), step * 0.8, Wave.PULSE, 0.11, 2.2);

                if(s % 2 == 1){
                    t.note(start, 1, 1, step * 0.25, Wave.NOISE, 0.05, 4);
                }
            }
        }
        return t.buf;
    }
}
