package com.meda.tuner;

import java.util.Arrays;

/**
 * Turns per-frame pitch estimates into a stable tuner reading, rejecting non-guitar sound.
 * Pure Java (no android.*) so it can be tested on a desktop JVM.
 *
 * Noise rejection:
 *  1. Adaptive noise floor: a note must be clearly louder than the room (not a fixed level).
 *  2. Only clearly periodic frames count (aperiodicity checked by the detector).
 *  3. AUTO only accepts pitches near one of the six open strings.
 *  4. A note must be confirmed by several consecutive, agreeing frames before it is shown.
 *  5. A sound that never decays (hum, fan, music) is absorbed into the noise floor:
 *     a plucked string always fades.
 */
public final class NoteTracker {
    public static final double[] FREQ = {82.41, 110.00, 146.83, 196.00, 246.94, 329.63};

    // --- tuning constants
    static final float MIN_GATE = 0.003f;      // absolute minimum RMS for a note
    static final float OPEN_RATIO = 2.0f;      // note must be clearly louder than the room (+6 dB)
    static final float HOLD_RATIO = 1.4f;      // ... and stays open while above this
    static final int ACQUIRE_FRAMES = 4;       // consecutive steady frames to start a note (~190 ms)
    static final double AGREE_CENTS = 12;      // frame-to-frame change allowed while acquiring
    static final double SPREAD_CENTS = 20;     // max spread across the acquiring frames (rejects glides)
    static final double UNSTABLE_CENTS = 30;   // frame-to-frame change that counts as "gliding" once active
    static final double JUMP_CENTS = 70;       // a bigger change is a new note
    static final double AUTO_RANGE_CENTS = 300; // AUTO: max distance from nearest open string
    static final double MANUAL_RANGE_CENTS = 1200;
    static final long HOLD_MS = 700;           // keep showing the last reading this long
    static final long SUSTAIN_CHECK_MS = 4000; // a note that hasn't decayed by then is background
    static final float SUSTAIN_RATIO = 0.85f;
    static final float TAIL_RATIO = 0.12f;     // below this fraction of the note's peak, freeze the reading
    static final float TAIL_SNR = 3.0f;        // ... or below ~10 dB above the room

    /** In-tune window with hysteresis (cents). */
    public static final double IN_TUNE_ENTER = 10, IN_TUNE_EXIT = 14;
    static final long DONE_MS = 500;

    // --- mode
    public boolean auto = true;
    public int current = -1;          // selected string

    // --- outputs
    public boolean active;
    public double cents, hz;
    public boolean inTune;
    public final boolean[] done = new boolean[6];

    // --- internal
    private float floor = -1;
    private boolean gateOpen;
    private long gateOpenedAt, lastValid, inTuneSince;
    private float notePeak;
    private final double[] pending = new double[ACQUIRE_FRAMES];
    private int pendingN;
    private final double[] hist = new double[7];
    private int histN;
    private double smoothCents, prevF;
    private int unstable;

    public static double centsOf(double f, double ref) { return 1200.0 * Math.log(f / ref) / Math.log(2); }

    public float noiseFloor() { return floor; }
    public boolean gateOpen() { return gateOpen; }

    /** Select a string manually (AUTO off). */
    public void select(int s) {
        auto = false; current = s; reset();
    }

    public void setAuto(boolean a) {
        auto = a;
        if (!a && current < 0) current = 0;
        reset();
    }

    public void reset() {
        active = false; inTune = false; pendingN = 0; histN = 0; inTuneSince = 0;
    }

    /**
     * Feed one analysis frame.
     * @param f    detected pitch in Hz, or <= 0 when the detector found no clear pitch
     * @param rms  frame RMS (full scale 1.0)
     * @param now  monotonic time in ms
     */
    public void process(double f, float rms, long now) {
        // ---- adaptive noise floor + gate with hysteresis
        if (floor < 0) floor = Math.max(rms, 0.0005f);
        float open = Math.max(MIN_GATE, floor * OPEN_RATIO);
        float hold = Math.max(MIN_GATE * 0.6f, floor * HOLD_RATIO);
        if (!gateOpen) {
            if (rms >= open) { gateOpen = true; gateOpenedAt = now; notePeak = rms; }
            else {
                // track the room: fall fast, rise slowly
                floor += (rms - floor) * (rms < floor ? 0.25f : 0.03f);
                floor = Math.max(floor, 0.0005f);
            }
        } else {
            notePeak = Math.max(notePeak, rms);
            if (rms < hold) gateOpen = false;
            else if (now - gateOpenedAt > SUSTAIN_CHECK_MS && rms > notePeak * SUSTAIN_RATIO) {
                // steady sound that never decays: background, not a plucked string
                floor = rms; gateOpen = false; pendingN = 0;
            } else if (now - gateOpenedAt > SUSTAIN_CHECK_MS) {
                notePeak = rms;               // re-arm the decay check for long notes
                gateOpenedAt = now - SUSTAIN_CHECK_MS / 2;
            }
        }

        boolean valid = gateOpen && f > 0 && inRange(f);
        if (!valid) {
            pendingN = 0;
            if (active && now - lastValid > HOLD_MS) { active = false; inTune = false; histN = 0; inTuneSince = 0; }
            return;
        }

        if (active && histN > 0 && rms < Math.max(notePeak * TAIL_RATIO, floor * TAIL_SNR) && Math.abs(centsOf(f, median())) <= JUMP_CENTS) {
            // faint tail of a dying note: noisy estimates, keep the last good reading on screen
            lastValid = now;
            return;
        }
        if (active && histN > 0 && Math.abs(centsOf(f, median())) <= JUMP_CENTS) {
            // pitch that keeps gliding is a voice / whistle, not a ringing string: drop it
            if (prevF > 0 && Math.abs(centsOf(f, prevF)) > UNSTABLE_CENTS) {
                if (++unstable >= 2) { active = false; inTune = false; histN = 0; pendingN = 0; inTuneSince = 0; unstable = 0; prevF = f; return; }
            } else unstable = 0;
            prevF = f;
            pendingN = 0;
            push(f);
        } else {
            // acquiring a (new) note: need consecutive steady frames
            if (pendingN > 0 && Math.abs(centsOf(f, pending[pendingN - 1])) > AGREE_CENTS) pendingN = 0;
            pending[pendingN++] = f;
            if (pendingN == ACQUIRE_FRAMES) {
                double lo = pending[0], hi = pending[0];
                for (int i = 1; i < pendingN; i++) { lo = Math.min(lo, pending[i]); hi = Math.max(hi, pending[i]); }
                if (centsOf(hi, lo) > SPREAD_CENTS) {          // slow glide: slide the window
                    System.arraycopy(pending, 1, pending, 0, pendingN - 1);
                    pendingN--;
                }
            }
            if (pendingN < ACQUIRE_FRAMES) {
                if (active && now - lastValid > HOLD_MS) { active = false; inTune = false; }
                return;
            }
            histN = 0;
            for (int i = 0; i < pendingN; i++) push(pending[i]);
            pendingN = 0;
            if (auto) current = nearestString(median());
            else if (current < 0) current = 0;
            smoothCents = centsOf(median(), FREQ[current]);
            prevF = f; unstable = 0;
            inTuneSince = 0;
            inTune = false;
        }
        lastValid = now;
        hz = median();
        double c = centsOf(hz, FREQ[current]);
        // smooth more when the note is weak relative to the room (noisier estimates)
        float snr = floor > 0 ? rms / floor : 100f;
        double alpha = 0.45 * Math.max(0.2, Math.min(1.0, (snr - TAIL_SNR) / 5.0));
        smoothCents += (c - smoothCents) * alpha;
        cents = smoothCents;
        active = true;

        // in-tune with hysteresis
        double a = Math.abs(cents);
        if (inTune ? a <= IN_TUNE_EXIT : a <= IN_TUNE_ENTER) {
            inTune = true;
            if (inTuneSince == 0) inTuneSince = now;
            else if (now - inTuneSince >= DONE_MS) done[current] = true;
        } else {
            inTune = false;
            inTuneSince = 0;
            if (a > 20 && a < 60) done[current] = false;   // same string drifted out of tune
        }
    }

    private boolean inRange(double f) {
        if (f < 60 || f > 700) return false;
        if (auto) return Math.abs(centsOf(f, FREQ[nearestString(f)])) <= AUTO_RANGE_CENTS;
        int s = current < 0 ? 0 : current;
        return Math.abs(centsOf(f, FREQ[s])) <= MANUAL_RANGE_CENTS;
    }

    static int nearestString(double f) {
        int best = 0;
        double bd = Double.MAX_VALUE;
        for (int s = 0; s < 6; s++) {
            double d = Math.abs(centsOf(f, FREQ[s]));
            if (d < bd) { bd = d; best = s; }
        }
        return best;
    }

    private void push(double f) {
        System.arraycopy(hist, 0, hist, 1, hist.length - 1);
        hist[0] = f;
        if (histN < hist.length) histN++;
    }

    private double median() {
        double[] t = Arrays.copyOf(hist, histN);
        Arrays.sort(t);
        return t[t.length / 2];
    }
}
