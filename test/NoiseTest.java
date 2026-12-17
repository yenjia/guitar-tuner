import com.meda.tuner.*;
import java.util.Random;

/** Runs synthetic audio scenes through PitchDetector + NoteTracker exactly like the app's audio loop. */
public class NoiseTest {
    static final int SR = 44100, WIN = 4096, HOP = 2048;
    static int fails = 0;

    interface Scene { double at(int i); }

    static class Result { int frames, activeFrames, oldFrames, notes; long firstActiveMs = -1; int lastString = -1; double lastCents; boolean everInTune; boolean[] done; }

    static Result run(Scene sc, double seconds, boolean auto, int manualString) {
        PitchDetector pd = new PitchDetector(SR, WIN, 60, 1000);
        // "v1.1" behaviour for comparison: fixed gate 0.006, threshold 0.15, fallback to 0.35
        NoteTracker nt = new NoteTracker();
        if (!auto) nt.select(manualString);
        int total = (int) (seconds * SR);
        float[] win = new float[WIN];
        Result r = new Result();
        boolean wasActive = false;
        for (int start = 0; start + WIN <= total; start += HOP) {
            for (int i = 0; i < WIN; i++) win[i] = (float) sc.at(start + i);
            long now = (long) ((start + WIN) * 1000.0 / SR);
            double hz = pd.detect(win);
            nt.process(hz, pd.lastRms(), now);
            r.frames++;
            if (oldWouldShow(win)) r.oldFrames++;
            if (nt.active && !wasActive) r.notes++;
            wasActive = nt.active;
            if (nt.active) {
                r.activeFrames++;
                if (r.firstActiveMs < 0) r.firstActiveMs = now;
                r.lastString = nt.current; r.lastCents = nt.cents;
                if (nt.inTune) r.everInTune = true;
            }
        }
        r.done = nt.done.clone();
        return r;
    }

    // v1.1 detector settings, to show the before/after difference
    static PitchDetector old = new PitchDetector(SR, WIN, 60, 1000);
    static boolean oldWouldShow(float[] w) {
        old.threshold = 0.15f; old.rmsGate = 0.006f;
        double hz = old.detect(w);
        if (hz > 0) return true;
        return old.lastRms() >= 0.006f && old.lastAperiodicity() <= 0.35f;
    }

    static double tone(double f, double t, double fund) {
        double v = 0;
        for (int h = 1; h <= 8; h++) v += (h == 1 ? fund : 1.0 / h) * Math.sin(2 * Math.PI * f * h * 1 * t + h * 1.7);
        return v / 3;
    }

    static void check(String name, boolean ok, String detail) {
        System.out.printf("%-44s %s  %s%n", name, ok ? "PASS" : "FAIL", detail);
        if (!ok) fails++;
    }

    public static void main(String[] a) {
        // 1) quiet room
        Random rn = new Random(1);
        Result r = run(i -> 0.003 * rn.nextGaussian(), 10, true, 0);
        check("quiet room noise", r.activeFrames == 0, "active=" + r.activeFrames + "/" + r.frames + "  (v1.1 shown=" + r.oldFrames + ")");

        // 2) loud broadband noise burst (fan / tap water / rustle)
        Random rn2 = new Random(2);
        r = run(i -> (i > 2 * SR && i < 6 * SR ? 0.06 : 0.003) * rn2.nextGaussian(), 8, true, 0);
        check("loud noise burst", r.activeFrames == 0, "active=" + r.activeFrames + "/" + r.frames + "  (v1.1 shown=" + r.oldFrames + ")");

        // 3) speech-like: syllables 120-300 ms, gliding pitch 100-250 Hz, with pauses
        Random rs = new Random(3);
        int n = 20 * SR; double[] sp = new double[n]; double ph = 0;
        for (int i = 0; i < n; ) {
            int len = (int) ((0.12 + rs.nextDouble() * 0.18) * SR);
            double f0 = 100 + rs.nextDouble() * 150, glide = (rs.nextDouble() - 0.5) * 600; // cents across syllable
            double amp = 0.03 + rs.nextDouble() * 0.05;
            for (int k = 0; k < len && i < n; k++, i++) {
                double frac = k / (double) len;
                double f = f0 * Math.pow(2, glide * frac / 1200) * (1 + 0.01 * Math.sin(2 * Math.PI * 5.5 * k / SR));
                ph += 2 * Math.PI * f / SR;
                double env = Math.sin(Math.PI * frac);
                double v = 0; for (int h = 1; h <= 10; h++) v += Math.sin(h * ph) / h;
                sp[i] = amp * env * v / 2 + 0.003 * rs.nextGaussian();
            }
            int gap = (int) ((0.05 + rs.nextDouble() * 0.25) * SR);
            for (int k = 0; k < gap && i < n; k++, i++) sp[i] = 0.003 * rs.nextGaussian();
        }
        r = run(i -> sp[i], 20, true, 0);
        double pct = 100.0 * r.activeFrames / r.frames, oldPct = 100.0 * r.oldFrames / r.frames;
        check("speech-like voice (20 s)", pct < oldPct * 0.3, String.format("active=%.1f%% of frames, %d false notes  (v1.1 needle moved on %.1f%% of frames)", pct, r.notes, oldPct));

        // 4) steady mains hum 120 Hz starting after silence (never decays)
        Random rh = new Random(4);
        r = run(i -> (i > SR ? 0.02 * tone(120, i / (double) SR, 1.0) : 0) + 0.002 * rh.nextGaussian(), 12, true, 0);
        Result late = run(i -> (i > SR ? 0.02 * tone(120, i / (double) SR, 1.0) : 0) + 0.002 * rh.nextGaussian(), 12, true, 0);
        // count active frames after 6 s
        int after = countActiveAfter(i -> (i > SR ? 0.02 * tone(120, i / (double) SR, 1.0) : 0) + 0.002 * new Random(i).nextGaussian(), 12, 6000);
        check("steady hum is absorbed after a few s", after == 0, "active frames after 6 s=" + after + "  (v1.1 shown=" + r.oldFrames + "/" + r.frames + ")");

        // 5) plucks: each string, a few offsets, decaying, over room noise
        double[] offs = {-30, -12, 0, 6, 18};
        int pluckFail = 0; long worstLatency = 0; double worstErr = 0;
        for (int s = 0; s < 6; s++) for (double off : offs) {
            final double f = NoteTracker.FREQ[s] * Math.pow(2, off / 1200);
            Random rp = new Random(s * 10 + (int) off);
            Result p = run(i -> { double t = i / (double) SR - 0.5; return (t > 0 ? 0.12 * Math.exp(-t / 1.2) * tone(f, t, 0.3) : 0) + 0.003 * rp.nextGaussian(); }, 3, true, 0);
            long lat = p.firstActiveMs - 500;
            double err = Math.abs(p.lastCents - off);
            boolean tuneOk = Math.abs(off) <= 6 ? p.everInTune && p.done[s] : !p.everInTune || Math.abs(off) <= 14;
            if (p.lastString != s || p.firstActiveMs < 0 || lat > 400 || err > 3 || !tuneOk) {
                pluckFail++;
                System.out.printf("   pluck %s %+.0f: string=%d lat=%d err=%.1f inTune=%b%n", NoteTracker.FREQ[s], off, p.lastString, lat, err, p.everInTune);
            }
            worstLatency = Math.max(worstLatency, lat); worstErr = Math.max(worstErr, err);
        }
        check("plucks, 6 strings x 5 offsets", pluckFail == 0, "fails=" + pluckFail + " worst latency=" + worstLatency + " ms, worst err=" + String.format("%.1f", worstErr) + " c");

        // 6) pluck in a noisy room (noise 4x louder)
        Random rq = new Random(9);
        Result p = run(i -> { double t = i / (double) SR - 1.0; return (t > 0 ? 0.12 * Math.exp(-t / 1.2) * tone(110 * Math.pow(2, -15 / 1200.0), t, 0.3) : 0) + 0.007 * rq.nextGaussian(); }, 4, true, 0);
        check("pluck A -15c, room noise 0.007 (~10 dB SNR)", p.lastString == 1 && Math.abs(p.lastCents + 15) < 3 && p.firstActiveMs > 1000, "string=" + p.lastString + " cents=" + String.format("%.1f", p.lastCents) + " lat=" + (p.firstActiveMs - 1000));

        // 7) quiet pluck (soft playing / phone further away)
        Random rw = new Random(11);
        p = run(i -> { double t = i / (double) SR - 0.5; return (t > 0 ? 0.04 * Math.exp(-t / 1.2) * tone(196, t, 0.3) : 0) + 0.002 * rw.nextGaussian(); }, 3, true, 0);
        check("soft pluck G (~11 dB above room)", p.lastString == 3 && p.firstActiveMs > 0, "string=" + p.lastString + " lat=" + (p.firstActiveMs - 500));

        // 8) long sustained real note still works for several seconds (decays)
        Random rl = new Random(12);
        int lateActive = countActiveAfter(i -> { double t = i / (double) SR - 0.5; return (t > 0 ? 0.15 * Math.exp(-t / 2.5) * tone(146.83, t, 0.3) : 0) + 0.002 * rl.nextGaussian(); }, 6, 4500);
        check("sustained D note still tracked at 4.5 s", lateActive > 0, "active frames after 4.5 s=" + lateActive);

        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
        if (fails > 0) System.exit(1);
    }

    static int countActiveAfter(Scene sc, double seconds, long afterMs) {
        PitchDetector pd = new PitchDetector(SR, WIN, 60, 1000);
        NoteTracker nt = new NoteTracker();
        float[] win = new float[WIN]; int c = 0;
        for (int start = 0; start + WIN <= seconds * SR; start += HOP) {
            for (int i = 0; i < WIN; i++) win[i] = (float) sc.at(start + i);
            long now = (long) ((start + WIN) * 1000.0 / SR);
            nt.process(pd.detect(win), pd.lastRms(), now);
            if (nt.active && now > afterMs) c++;
        }
        return c;
    }
}
