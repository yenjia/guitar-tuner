import com.meda.tuner.I18n;
public class I18nTest {
    public static void main(String[] a) throws Exception {
        java.lang.reflect.Field f = I18n.class.getDeclaredField("S"); f.setAccessible(true);
        String[][] S = (String[][]) f.get(null);
        int bad = 0;
        if (S.length != I18n.CODES.length || I18n.BADGE.length != I18n.CODES.length || I18n.NATIVE.length != I18n.CODES.length) { System.out.println("array length mismatch"); bad++; }
        for (int l = 0; l < S.length; l++) {
            if (S[l].length != 24) { System.out.println(I18n.CODES[l] + " has " + S[l].length + " strings"); bad++; continue; }
            I18n.setLang(l);
            for (int k = 0; k < 24; k++) for (int s = 0; s < 6; s++) {
                try { String r = I18n.t(k, s); if (r.contains("%")) { System.out.println("leftover % " + I18n.CODES[l] + " " + k); bad++; } }
                catch (Exception e) { System.out.println("format error " + I18n.CODES[l] + " key " + k + ": " + e); bad++; }
            }
            System.out.println(I18n.CODES[l] + ": " + I18n.t(I18n.FLAT, 1) + " | " + I18n.t(I18n.IDLE_MANUAL, 5));
        }
        System.out.println(bad == 0 ? "I18N OK" : "I18N FAIL " + bad); if (bad > 0) System.exit(1);
    }
}
