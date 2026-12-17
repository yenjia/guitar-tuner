package com.meda.tuner;

/**
 * YIN pitch detector (de Cheveigné & Kawahara 2002) with parabolic interpolation.
 * Pure Java, no android.* imports, so it can be unit-tested on a desktop JVM.
 */
public final class PitchDetector {
    private final int sampleRate;
    private final int windowSize;
    private final int minTau;
    private final int maxTau;
    private final float[] diff;
    private final float[] buf;

    /** Below this RMS (full scale = 1.0) the frame counts as silence. */
    public float rmsGate = 0.002f;   // coarse; NoteTracker applies the adaptive gate
    /** YIN absolute threshold on the cumulative-mean-normalised difference. */
    public float threshold = 0.15f;
    /** Max aperiodicity accepted when no dip is under {@link #threshold}. */
    public float fallbackLimit = 0f;

    private float lastRms;
    private float lastAperiodicity = 1f;

    public PitchDetector(int sampleRate, int windowSize, double minHz, double maxHz) {
        this.sampleRate = sampleRate;
        this.windowSize = windowSize;
        this.maxTau = Math.min(windowSize / 2, (int) Math.ceil(sampleRate / minHz) + 2);
        this.minTau = Math.max(2, (int) Math.floor(sampleRate / maxHz));
        this.diff = new float[maxTau + 2];
        this.buf = new float[windowSize];
    }

    public float lastRms() { return lastRms; }
    public float lastAperiodicity() { return lastAperiodicity; }

    /** @return detected fundamental in Hz, or -1 for silence / no clear pitch. */
    public double detect(float[] in) {
        final int n = windowSize;
        double mean = 0;
        for (int i = 0; i < n; i++) mean += in[i];
        mean /= n;
        double energy = 0;
        for (int i = 0; i < n; i++) {
            float v = (float) (in[i] - mean);
            buf[i] = v;
            energy += v * v;
        }
        lastRms = (float) Math.sqrt(energy / n);
        lastAperiodicity = 1f;
        if (lastRms < rmsGate) return -1;

        final int w = n - maxTau - 1;
        final float[] x = buf;
        final float[] d = diff;
        // Difference function
        d[0] = 0;
        for (int tau = 1; tau <= maxTau; tau++) {
            float s = 0;
            for (int j = 0; j < w; j++) {
                float t = x[j] - x[j + tau];
                s += t * t;
            }
            d[tau] = s;
        }
        // Cumulative mean normalised difference
        d[0] = 1;
        float running = 0;
        for (int tau = 1; tau <= maxTau; tau++) {
            running += d[tau];
            d[tau] = running == 0 ? 1 : d[tau] * tau / running;
        }

        // Absolute threshold: first dip below threshold, then follow it to its local minimum
        int tauEst = -1;
        for (int tau = minTau; tau < maxTau; tau++) {
            if (d[tau] < threshold) {
                while (tau + 1 < maxTau && d[tau + 1] < d[tau]) tau++;
                tauEst = tau;
                break;
            }
        }
        if (tauEst < 0) {
            // No dip under the strict threshold: accept the global minimum only if it is still
            // reasonably periodic (a real note in a noisy room). Broadband noise sits near 1.0.
            int best = minTau;
            for (int tau = minTau + 1; tau < maxTau; tau++) if (d[tau] < d[best]) best = tau;
            lastAperiodicity = d[best];
            if (d[best] > fallbackLimit) return -1;
            tauEst = best;
        }
        lastAperiodicity = d[tauEst];

        // Parabolic interpolation around the minimum
        double better = tauEst;
        if (tauEst > 1 && tauEst < maxTau) {
            float s0 = d[tauEst - 1], s1 = d[tauEst], s2 = d[tauEst + 1];
            float denom = 2 * (2 * s1 - s2 - s0);
            if (denom != 0) better = tauEst + (s2 - s0) / denom;
        }
        return sampleRate / better;
    }

    public static float rmsOf(float[] x) {
        double e = 0;
        for (float v : x) e += v * v;
        return (float) Math.sqrt(e / x.length);
    }
}
