package com.meda.tuner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** Whole tuner screen drawn on one Canvas: header, cents gauge, status line, headstock. */
public final class TunerView extends View {

    public interface Listener {
        void onPegTapped(int string);
        void onAutoToggled();
        void onMessageTapped();
        void onLanguageTapped();
    }

    // Strings indexed 0..5 = 6th (low E) .. 1st (high e)
    static final String[] LETTER = I18n.LETTER;
    // 3+3 headstock seen from the front: left column top->bottom D, A, E ; right column G, B, e
    private static final int[] LEFT = {2, 1, 0};
    private static final int[] RIGHT = {3, 4, 5};

    static final int BG = 0xFF0E1116;
    static final int SURFACE = 0xFF1A1F27;
    static final int SURFACE2 = 0xFF242B35;
    static final int TEXT = 0xFFE8EAED;
    static final int MUTED = 0xFF8A93A0;
    static final int GREEN = 0xFF3DDC97;
    static final int AMBER = 0xFFFFB547;
    static final int RED = 0xFFFF6B6B;

    private final float dp;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    private Listener listener;
    private boolean auto = true;
    private int selected = -1;        // string shown/targeted
    private boolean active;           // a live reading is present
    private float cents;              // target cents
    private float shownCents;         // animated needle position
    private float hz;
    private boolean inTune;
    private final boolean[] done = new boolean[6];
    private int message = -1;         // overlay message key (permission / error), -1 = none
    private int messageAction = -1;

    // hit areas
    private final RectF autoHit = new RectF();
    private final RectF langHit = new RectF();
    private final RectF msgHit = new RectF();
    private final float[] pegX = new float[6], pegY = new float[6];
    private float pegR;
    private long lastFrame;

    public TunerView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        tp.setTextAlign(Paint.Align.CENTER);
        setBackgroundColor(BG);
        setClickable(true);
    }

    public void setListener(Listener l) { listener = l; }
    public void setAuto(boolean a) { auto = a; invalidate(); }
    public void setSelected(int s) { selected = s; invalidate(); }
    public void setDone(int s, boolean d) { if (done[s] != d) { done[s] = d; invalidate(); } }
    /** Keys from {@link I18n}; -1 clears. Stored as keys so a language switch re-translates them. */
    public void setMessage(int msg, int action) { message = msg; messageAction = action; invalidate(); }
    public void clearMessage() { setMessage(-1, -1); }

    public void setReading(int string, float c, float freq, boolean tuned) {
        selected = string; cents = c; hz = freq; active = true; inTune = tuned;
        postInvalidateOnAnimation();
    }

    public void setIdle() {
        if (!active) return;
        active = false; cents = 0;
        postInvalidateOnAnimation();
    }

    // ------------------------------------------------------------------ drawing

    private int stateColor() {
        if (!active) return MUTED;
        float a = Math.abs(cents);
        if (inTune) return GREEN;
        if (a <= 30) return AMBER;
        return RED;
    }

    @Override protected void onDraw(Canvas cv) {
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 16 : Math.min(64, now - lastFrame);
        lastFrame = now;
        float target = active ? Math.max(-50, Math.min(50, cents)) : 0;
        float k = 1f - (float) Math.exp(-dt / 70f);
        shownCents += (target - shownCents) * k;
        boolean animating = Math.abs(target - shownCents) > 0.05f;

        float L = getPaddingLeft(), T = getPaddingTop();
        float W = getWidth() - L - getPaddingRight();
        float H = getHeight() - T - getPaddingBottom();
        float cx = L + W / 2f;

        // ---- header
        float headerH = 64 * dp;
        tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setColor(TEXT);
        tp.setTextSize(20 * dp);
        String title = I18n.t(I18n.TITLE);
        cv.drawText(title, L + 20 * dp, T + 40 * dp, tp);
        float titleEnd = L + 20 * dp + tp.measureText(title) + 10 * dp;

        // AUTO pill
        float pw = 92 * dp, ph = 34 * dp;
        autoHit.set(L + W - 20 * dp - pw, T + 16 * dp, L + W - 20 * dp, T + 16 * dp + ph);
        p.setStyle(Paint.Style.FILL);
        p.setColor(auto ? 0x263DDC97 : SURFACE);
        cv.drawRoundRect(autoHit, ph / 2, ph / 2, p);
        float kn = ph - 8 * dp;
        float knX = auto ? autoHit.right - 4 * dp - kn / 2 : autoHit.left + 4 * dp + kn / 2;
        p.setColor(auto ? GREEN : MUTED);
        cv.drawCircle(knX, autoHit.centerY(), kn / 2, p);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(13 * dp);
        tp.setColor(auto ? GREEN : MUTED);
        float labelX = auto ? autoHit.left + (pw - kn - 4 * dp) / 2 : autoHit.right - (pw - kn - 4 * dp) / 2;
        cv.drawText("AUTO", labelX, autoHit.centerY() + 4.5f * dp, tp);

        // language pill (left of AUTO)
        tp.setTextSize(13 * dp);
        String badge = I18n.BADGE[I18n.lang()];
        float lw = 30 * dp + tp.measureText(badge) + 14 * dp;
        langHit.set(autoHit.left - 10 * dp - lw, autoHit.top, autoHit.left - 10 * dp, autoHit.bottom);
        p.setStyle(Paint.Style.FILL);
        p.setColor(SURFACE);
        cv.drawRoundRect(langHit, ph / 2, ph / 2, p);
        float gx = langHit.left + 20 * dp, gy = langHit.centerY(), gr = 7 * dp;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * dp);
        p.setColor(MUTED);
        cv.drawCircle(gx, gy, gr, p);                      // globe
        r.set(gx - gr * 0.45f, gy - gr, gx + gr * 0.45f, gy + gr);
        cv.drawOval(r, p);
        cv.drawLine(gx - gr, gy, gx + gr, gy, p);
        p.setStyle(Paint.Style.FILL);
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setColor(TEXT);
        cv.drawText(badge, gx + gr + 7 * dp, autoHit.centerY() + 4.5f * dp, tp);
        tp.setTextAlign(Paint.Align.CENTER);

        // subtitle only if there is room between title and the pills
        tp.setTypeface(Typeface.DEFAULT);
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setTextSize(13 * dp);
        tp.setColor(MUTED);
        String subtitle = I18n.t(I18n.SUBTITLE);
        if (titleEnd + tp.measureText(subtitle) < langHit.left - 8 * dp) cv.drawText(subtitle, titleEnd, T + 40 * dp, tp);
        tp.setTextAlign(Paint.Align.CENTER);

        // ---- split remaining area: gauge (top) and headstock (bottom)
        float top = T + headerH;
        float avail = H - headerH;
        float radius = Math.min(W * 0.40f, avail * 0.27f);
        float gaugeBottom = drawGauge(cv, cx, top, radius);
        float statusY = gaugeBottom + 14 * dp;
        drawStatus(cv, cx, statusY);
        float hsTop = statusY + 50 * dp;
        cv.save();
        cv.clipRect(L, hsTop - 4 * dp, L + W, T + H);
        drawHeadstock(cv, cx, hsTop, W, T + H - hsTop);
        cv.restore();

        if (message >= 0) drawMessage(cv, L, T, W, H);

        if (animating) postInvalidateOnAnimation();
    }

    /** @return bottom y of the gauge block */
    private float drawGauge(Canvas cv, float cx, float top, float radius) {
        float cy = top + radius + 18 * dp;
        float sweep = 120f;                 // -50..+50 cents
        float start = -90 - sweep / 2;
        int col = stateColor();

        // track
        r.set(cx - radius, cy - radius, cx + radius, cy + radius);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(6 * dp);
        p.setColor(SURFACE2);
        cv.drawArc(r, start, sweep, false, p);
        // in-tune zone (±5 cents)
        p.setColor(0x553DDC97);
        float z = (float) NoteTracker.IN_TUNE_ENTER;
        cv.drawArc(r, -90 - sweep * z / 100f, sweep * 2 * z / 100f, false, p);

        // ticks
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int c = -50; c <= 50; c += 5) {
            double a = Math.toRadians(-90 + c * sweep / 100.0);
            boolean major = c % 25 == 0;
            float r0 = radius - (major ? 22 : 15) * dp, r1 = radius - 10 * dp;
            p.setStrokeWidth((major ? 2.5f : 1.5f) * dp);
            p.setColor(c == 0 ? GREEN : (major ? MUTED : 0xFF3A424E));
            cv.drawLine(cx + (float) Math.cos(a) * r0, cy + (float) Math.sin(a) * r0,
                    cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1, p);
        }
        tp.setTextSize(12 * dp);
        tp.setColor(MUTED);
        tp.setTypeface(Typeface.DEFAULT);
        double al = Math.toRadians(-90 - sweep / 2), ar = Math.toRadians(-90 + sweep / 2);
        float lr = radius + 18 * dp;
        cv.drawText(I18n.t(I18n.LOW), cx + (float) Math.cos(al) * lr, cy + (float) Math.sin(al) * lr + 4 * dp, tp);
        cv.drawText(I18n.t(I18n.HIGH), cx + (float) Math.cos(ar) * lr, cy + (float) Math.sin(ar) * lr + 4 * dp, tp);

        // needle
        double an = Math.toRadians(-90 + shownCents * sweep / 100.0);
        float nl = radius - 28 * dp;
        p.setStrokeWidth(4 * dp);
        p.setColor(col);
        cv.drawLine(cx, cy, cx + (float) Math.cos(an) * nl, cy + (float) Math.sin(an) * nl, p);
        // tip dot on the arc
        p.setStyle(Paint.Style.FILL);
        if (active) cv.drawCircle(cx + (float) Math.cos(an) * radius, cy + (float) Math.sin(an) * radius, 8 * dp, p);
        p.setColor(BG);
        cv.drawCircle(cx, cy, 11 * dp, p);
        p.setColor(col);
        cv.drawCircle(cx, cy, 7 * dp, p);

        // big note + numbers inside the arc
        String note = selected >= 0 ? LETTER[selected] : "–";
        tp.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        float noteSize = Math.min(radius * 0.50f, 72 * dp);
        tp.setTextSize(noteSize);
        tp.setColor(active ? col : TEXT);
        float noteBase = cy + 18 * dp + noteSize * 0.78f;
        cv.drawText(note, cx, noteBase, tp);
        tp.setTypeface(Typeface.DEFAULT);
        tp.setTextSize(13 * dp);
        tp.setColor(MUTED);
        String sub;
        if (active) sub = String.format(java.util.Locale.US, "%+.0f %s · %.1f Hz", cents, I18n.t(I18n.CENTS), hz);
        else if (selected >= 0) sub = I18n.t(I18n.STRING_INFO, selected);
        else sub = I18n.t(I18n.WAITING);
        cv.drawText(sub, cx, noteBase + 24 * dp, tp);
        return noteBase + 30 * dp;
    }

    private void drawStatus(Canvas cv, float cx, float y) {
        String s; int col;
        if (message >= 0) return;
        if (!active) {
            col = MUTED;
            if (!auto && selected >= 0) s = I18n.t(I18n.IDLE_MANUAL, selected);
            else s = I18n.t(auto ? I18n.IDLE_AUTO : I18n.IDLE_PICK);
        } else {
            if (inTune) { s = I18n.t(I18n.IN_TUNE); col = GREEN; }
            else if (cents < 0) { s = I18n.t(I18n.FLAT, selected); col = stateColor(); }
            else { s = I18n.t(I18n.SHARP, selected); col = stateColor(); }
        }
        tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tp.setTextSize(18 * dp);
        float maxW = getWidth() - getPaddingLeft() - getPaddingRight() - 72 * dp;
        float tw = tp.measureText(s);
        if (tw > maxW) { tp.setTextSize(18 * dp * maxW / tw); tw = tp.measureText(s); }
        float bh = 40 * dp;
        r.set(cx - tw / 2 - 20 * dp, y, cx + tw / 2 + 20 * dp, y + bh);
        p.setStyle(Paint.Style.FILL);
        p.setColor(active ? (col & 0x00FFFFFF) | 0x22000000 : SURFACE);
        cv.drawRoundRect(r, bh / 2, bh / 2, p);
        tp.setColor(active ? col : MUTED);
        cv.drawText(s, cx, y + bh / 2 + 6.5f * dp, tp);
    }

    private void drawHeadstock(Canvas cv, float cx, float top, float W, float h) {
        if (h < 120 * dp) return;
        float neckW = Math.min(W * 0.20f, 72 * dp);
        float hsW = Math.min(W * 0.36f, h * 0.55f);
        float hsTop = top + 6 * dp;
        float nutY = top + h * 0.86f;
        float hsBot = nutY - 2 * dp;
        float hsH = hsBot - hsTop;

        // neck below nut
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(cx - neckW / 2, 0, cx + neckW / 2, 0,
                0xFF2A313B, 0xFF1F252D, Shader.TileMode.CLAMP));
        r.set(cx - neckW / 2, nutY, cx + neckW / 2, top + h + 40 * dp);
        cv.drawRect(r, p);

        // headstock body (original shape: gently flared, open-book-ish top)
        path.reset();
        float bw = hsW / 2, tw = hsW / 2 * 1.08f;
        path.moveTo(cx - neckW / 2, hsBot);
        path.cubicTo(cx - bw, hsBot - hsH * 0.10f, cx - bw, hsBot - hsH * 0.35f, cx - tw, hsTop + hsH * 0.18f);
        path.quadTo(cx - tw, hsTop, cx - tw * 0.55f, hsTop + hsH * 0.02f);
        path.quadTo(cx, hsTop + hsH * 0.10f, cx + tw * 0.55f, hsTop + hsH * 0.02f);
        path.quadTo(cx + tw, hsTop, cx + tw, hsTop + hsH * 0.18f);
        path.cubicTo(cx + bw, hsBot - hsH * 0.35f, cx + bw, hsBot - hsH * 0.10f, cx + neckW / 2, hsBot);
        path.close();
        p.setShader(new LinearGradient(0, hsTop, 0, hsBot, 0xFF2E3640, 0xFF222831, Shader.TileMode.CLAMP));
        cv.drawPath(path, p);
        p.setShader(null);

        // nut
        p.setColor(0xFFD9D4C7);
        r.set(cx - neckW / 2, nutY - 3 * dp, cx + neckW / 2, nutY + 3 * dp);
        cv.drawRoundRect(r, 2 * dp, 2 * dp, p);

        // pegs
        pegR = Math.min(24 * dp, hsH * 0.12f);
        float postInset = hsW * 0.24f;
        float buttonX = bw + pegR * 1.9f;
        for (int row = 0; row < 3; row++) {
            float y = hsTop + hsH * (0.22f + row * 0.25f);
            placePeg(LEFT[row], cx - postInset, cx - buttonX, y);
            placePeg(RIGHT[row], cx + postInset, cx + buttonX, y);
        }
        // strings: post -> nut, then down the neck
        for (int s = 0; s < 6; s++) {
            float nx = cx + (s - 2.5f) * (neckW * 0.8f / 5f);
            boolean hot = s == selected;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth((hot ? 2.2f : 1.2f) * dp * (1.25f - s * 0.07f));
            p.setColor(hot ? stateColor() == MUTED ? TEXT : stateColor() : 0xFF8F959E);
            float postX = s < 3 ? cx - postInset : cx + postInset;
            cv.drawLine(postX, pegY[s], nx, nutY, p);
            cv.drawLine(nx, nutY, nx, top + h + 40 * dp, p);
        }
        for (int s = 0; s < 6; s++) drawPeg(cv, s, s < 3 ? cx - postInset : cx + postInset, s < 3);
    }

    private void placePeg(int s, float postX, float btnX, float y) { pegX[s] = btnX; pegY[s] = y; }

    private void drawPeg(Canvas cv, int s, float postX, boolean left) {
        float x = pegX[s], y = pegY[s];
        boolean hot = s == selected;
        int col = hot ? stateColor() : MUTED;
        if (hot && !active) col = TEXT;
        // shaft from post to button
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5 * dp);
        p.setColor(0xFF4A525E);
        cv.drawLine(postX, y, x, y, p);
        // post
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFB9BEC6);
        cv.drawCircle(postX, y, 4.5f * dp, p);
        p.setColor(0xFF59606B);
        cv.drawCircle(postX, y, 2 * dp, p);

        // glow + button
        if (hot) {
            p.setColor((col & 0x00FFFFFF) | 0x33000000);
            cv.drawCircle(x, y, pegR * 1.45f, p);
        }
        p.setColor(hot ? col : SURFACE2);
        cv.drawCircle(x, y, pegR, p);
        if (done[s] && !hot) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * dp);
            p.setColor(GREEN);
            cv.drawCircle(x, y, pegR, p);
            p.setStyle(Paint.Style.FILL);
        }
        tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tp.setTextSize(pegR * 0.85f);
        tp.setColor(hot ? BG : (done[s] ? GREEN : TEXT));
        cv.drawText(LETTER[s], x, y + pegR * 0.30f, tp);

        // string number beside button (outer side)
        tp.setTypeface(Typeface.DEFAULT);
        tp.setTextSize(11 * dp);
        tp.setColor(MUTED);
        float ox = left ? x - pegR - 14 * dp : x + pegR + 14 * dp;
        cv.drawText(done[s] ? "✓" : I18n.NUM[s], ox, y + 4 * dp, tp);

        // direction hint on the active peg: arrow ring + word
        if (hot && active && !inTune) {
            boolean tighten = cents < 0;
            float rr = pegR * 1.45f;
            r.set(x - rr, y - rr, x + rr, y + rr);
            float startA = -150, sweepA = 120;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * dp);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(col);
            cv.drawArc(r, startA, sweepA, false, p);
            // arrowhead at one end (direction is symbolic: tighten = ↑ pitch)
            double ea = Math.toRadians(tighten ? startA + sweepA : startA);
            float ex = x + (float) Math.cos(ea) * rr, ey = y + (float) Math.sin(ea) * rr;
            double tang = ea + (tighten ? Math.PI / 2 : -Math.PI / 2);
            float ah = 8 * dp;
            path.reset();
            path.moveTo(ex + (float) Math.cos(tang) * ah, ey + (float) Math.sin(tang) * ah);
            path.lineTo(ex + (float) Math.cos(tang + 2.5) * ah, ey + (float) Math.sin(tang + 2.5) * ah);
            path.lineTo(ex + (float) Math.cos(tang - 2.5) * ah, ey + (float) Math.sin(tang - 2.5) * ah);
            path.close();
            p.setStyle(Paint.Style.FILL);
            cv.drawPath(path, p);
            tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            tp.setTextSize(13 * dp);
            tp.setColor(col);
            cv.drawText(I18n.t(tighten ? I18n.TIGHTEN : I18n.LOOSEN), x, y + pegR + 22 * dp, tp);
        }
    }

    private void drawMessage(Canvas cv, float L, float T, float W, float H) {
        float cx = L + W / 2;
        float y = T + 64 * dp + Math.min(W * 0.40f, (H - 64 * dp) * 0.27f) * 0.9f;
        float w = W - 48 * dp, h = 132 * dp;
        r.set(cx - w / 2, y - h / 2, cx + w / 2, y + h / 2);
        p.setStyle(Paint.Style.FILL);
        p.setColor(SURFACE);
        cv.drawRoundRect(r, 20 * dp, 20 * dp, p);
        tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tp.setTextSize(16 * dp);
        tp.setColor(TEXT);
        String msg = I18n.t(message);
        float mw = tp.measureText(msg), maxMw = w - 32 * dp;
        if (mw > maxMw) tp.setTextSize(16 * dp * maxMw / mw);
        cv.drawText(msg, cx, y - 18 * dp, tp);
        if (messageAction >= 0) {
            String act = I18n.t(messageAction);
            tp.setTextSize(15 * dp);
            float bw = tp.measureText(act) + 40 * dp, bh = 40 * dp;
            msgHit.set(cx - bw / 2, y + 4 * dp, cx + bw / 2, y + 4 * dp + bh);
            p.setColor(GREEN);
            cv.drawRoundRect(msgHit, bh / 2, bh / 2, p);
            tp.setColor(BG);
            cv.drawText(act, cx, msgHit.centerY() + 5.5f * dp, tp);
        } else msgHit.setEmpty();
    }

    // ------------------------------------------------------------------ touch

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        float x = e.getX(), y = e.getY();
        float slop = 10 * dp;
        if (listener == null) return true;
        RectF lg0 = new RectF(langHit); lg0.inset(-slop / 2, -slop);
        if (lg0.contains(x, y)) { listener.onLanguageTapped(); performClick(); return true; }
        if (message >= 0) {
            RectF big = new RectF(msgHit); big.inset(-slop, -slop);
            if (!msgHit.isEmpty() && big.contains(x, y)) listener.onMessageTapped();
            return true;
        }
        RectF a = new RectF(autoHit); a.inset(-slop, -slop);
        if (a.contains(x, y)) { listener.onAutoToggled(); performClick(); return true; }
        RectF lg = new RectF(langHit); lg.inset(-slop / 2, -slop);
        if (lg.contains(x, y)) { listener.onLanguageTapped(); performClick(); return true; }
        for (int s = 0; s < 6; s++) {
            float dx = x - pegX[s], dy = y - pegY[s];
            float hr = pegR * 1.6f;
            if (pegR > 0 && dx * dx + dy * dy <= hr * hr) { listener.onPegTapped(s); performClick(); return true; }
        }
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }
}
