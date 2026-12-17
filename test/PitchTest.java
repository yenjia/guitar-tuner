import com.meda.tuner.PitchDetector;
import java.util.Random;

public class PitchTest {
    static final int SR = 44100, N = 4096;
    static final double[] F = {82.41, 110.00, 146.83, 196.00, 246.94, 329.63};
    static final String[] NAME = {"E2","A2","D3","G3","B3","E4"};

    static double B = 0.00008;
    static float[] tone(double f, double fundAmp, double noise, long seed, double phaseOff) {
        Random r = new Random(seed);
        float[] x = new float[N];
        double[] amps = {fundAmp, 1.0, 0.8, 0.6, 0.45, 0.35, 0.25, 0.2};
        double[] ph = new double[amps.length];
        for (int k = 0; k < ph.length; k++) ph[k] = r.nextDouble() * 6.283;
        for (int i = 0; i < N; i++) {
            double t = i / (double) SR + phaseOff, s = 0;
            // slight inharmonicity like a real string
            for (int k = 0; k < amps.length; k++) {
                int h = k + 1;
                double fh = f * h * Math.sqrt(1 + B * h * h);
                s += amps[k] * Math.sin(2 * Math.PI * fh * t + ph[k]);
            }
            x[i] = (float) (0.05 * s / 3 + noise * r.nextGaussian());
        }
        return x;
    }

    public static void main(String[] a) {
      for (double bb : new double[]{0, 0.00008}) { B = bb; double tol = bb == 0 ? 1.0 : 3.0; System.out.println("inharmonicity B=" + bb + " tolerance " + tol + " cents");
        PitchDetector pd = new PitchDetector(SR, N, 60, 1000);
        int fail = 0, total = 0; double worst = 0;
        int[] cents = {-30, -15, -5, 0, 5, 15, 30};
        double[] fundAmps = {1.0, 0.3, 0.1};
        for (int s = 0; s < 6; s++) for (int c : cents) for (double fa : fundAmps) for (int seed = 0; seed < 3; seed++) {
            double f = F[s] * Math.pow(2, c / 1200.0);
            double got = pd.detect(tone(f, fa, 0.002, seed * 31 + s, seed * 0.013));
            double err = got > 0 ? 1200 * Math.log(got / f) / Math.log(2) : 9999;
            total++;
            worst = Math.max(worst, Math.abs(err));
            if (Math.abs(err) > tol) { fail++; System.out.printf("FAIL %s %+d c fund=%.1f -> %.2f Hz (err %.1f c)%n", NAME[s], c, fa, got, err); }
        }
        // silence must be rejected
        float[] sil = new float[N]; Random r = new Random(1);
        for (int i = 0; i < N; i++) sil[i] = (float) (0.001 * r.nextGaussian());
        boolean silOk = pd.detect(sil) < 0;
        float[] noise = new float[N];
        for (int i = 0; i < N; i++) noise[i] = (float) (0.05 * r.nextGaussian());
        double nz = pd.detect(noise);
        long t0 = System.nanoTime(); float[] tt = tone(82.41, 0.3, 0.002, 7, 0);
        for (int i = 0; i < 200; i++) pd.detect(tt);
        double ms = (System.nanoTime() - t0) / 1e6 / 200;
        System.out.printf("cases=%d fail=%d worstErr=%.3f cents  silenceRejected=%b  whiteNoise=%.1f  %.2f ms/frame%n", total, fail, worst, silOk, nz, ms);
        if (fail > 0 || !silOk) System.exit(1);
      }
    }
}
