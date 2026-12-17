package com.meda.tuner;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.TextView;


public class MainActivity extends Activity implements TunerView.Listener {
    private static final String TAG = "GuitarTuner";
    private static final int REQ_MIC = 7;
    private static final String PREF_LANG = "lang";
    private static final int SR = 44100;
    private static final int WIN = 4096;
    private static final int HOP = 2048;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TunerView view;
    private boolean askedThisSession;

    // audio
    private volatile boolean running;
    private Thread audioThread;
    private AudioRecord rec;

    // tuning state (UI thread only)
    private final NoteTracker tracker = new NoteTracker();

    // ------------------------------------------------------------------ lifecycle (all guarded)

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            I18n.setLang(I18n.indexOf(prefs().getString(PREF_LANG, "en")));
        } catch (Throwable t) {
            Log.w(TAG, "prefs", t);
        }
        try {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            view = new TunerView(this);
            view.setListener(this);
            view.setOnApplyWindowInsetsListener((v, ins) -> {
                // Edge-to-edge (forced on Android 15+): keep content off the system bars.
                v.setPadding(ins.getSystemWindowInsetLeft(), ins.getSystemWindowInsetTop(),
                        ins.getSystemWindowInsetRight(), ins.getSystemWindowInsetBottom());
                return ins;
            });
            setContentView(view);
        } catch (Throwable t) {
            showFallback(t);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (view == null) return;
        try {
            if (hasMic()) {
                view.clearMessage();
                startAudio();
            } else if (!askedThisSession) {
                askedThisSession = true;
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            } else {
                showPermissionMessage();
            }
        } catch (Throwable t) {
            Log.e(TAG, "onResume", t);
            view.setMessage(I18n.MIC_FAIL, I18n.RETRY);
        }
    }

    @Override protected void onPause() {
        stopAudio();
        super.onPause();
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != REQ_MIC || view == null) return;
        try {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) {
                view.clearMessage();
                startAudio();
            } else showPermissionMessage();
        } catch (Throwable t) {
            Log.e(TAG, "perm result", t);
        }
    }

    private boolean hasMic() {
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private void showPermissionMessage() {
        boolean canAsk = shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO);
        view.setMessage(I18n.NEED_MIC, canAsk ? I18n.ALLOW_MIC : I18n.OPEN_SETTINGS);
    }

    private void showFallback(Throwable t) {
        Log.e(TAG, "startup failed", t);
        try {
            TextView tv = new TextView(this);
            tv.setText(I18n.t(I18n.STARTUP_FAIL) + "\n" + t);
            tv.setTextColor(0xFFE8EAED);
            tv.setBackgroundColor(0xFF0E1116);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(48, 48, 48, 48);
            setContentView(tv);
        } catch (Throwable ignored) { }
        view = null;
    }

    // ------------------------------------------------------------------ TunerView.Listener

    @Override public void onPegTapped(int s) {
        tracker.select(s);
        view.setAuto(false);
        view.setSelected(s);
        view.setIdle();
    }

    @Override public void onAutoToggled() {
        tracker.setAuto(!tracker.auto);
        view.setAuto(tracker.auto);
        view.setIdle();
        if (!tracker.auto) view.setSelected(tracker.current);
    }

    @Override public void onMessageTapped() {
        try {
            if (hasMic()) { view.clearMessage(); startAudio(); return; }
            if (shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            } else {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null));
                startActivity(i);
            }
        } catch (Throwable t) {
            Log.e(TAG, "message tap", t);
        }
    }

    private SharedPreferences prefs() { return getSharedPreferences("tuner", MODE_PRIVATE); }

    @Override public void onLanguageTapped() {
        try {
            new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle(I18n.t(I18n.LANGUAGE))
                    .setSingleChoiceItems(I18n.NATIVE, I18n.lang(), (d, which) -> {
                        I18n.setLang(which);
                        try { prefs().edit().putString(PREF_LANG, I18n.CODES[which]).apply(); }
                        catch (Throwable t) { Log.w(TAG, "save lang", t); }
                        if (view != null) view.invalidate();
                        d.dismiss();
                    })
                    .show();
        } catch (Throwable t) {
            // Dialog unavailable for some reason: just cycle to the next language.
            Log.w(TAG, "language dialog", t);
            I18n.setLang((I18n.lang() + 1) % I18n.CODES.length);
            try { prefs().edit().putString(PREF_LANG, I18n.CODES[I18n.lang()]).apply(); } catch (Throwable ignored) { }
            if (view != null) view.invalidate();
        }
    }

    // ------------------------------------------------------------------ audio

    private synchronized void startAudio() {
        if (running) return;
        AudioRecord r = openRecorder(MediaRecorder.AudioSource.VOICE_RECOGNITION);
        if (r == null) r = openRecorder(MediaRecorder.AudioSource.MIC);
        if (r == null) { view.setMessage(I18n.MIC_BUSY, I18n.RETRY); return; }
        try {
            r.startRecording();
        } catch (Throwable t) {
            Log.e(TAG, "startRecording", t);
            r.release();
            view.setMessage(I18n.MIC_BUSY, I18n.RETRY);
            return;
        }
        rec = r;
        running = true;
        final AudioRecord fr = r;
        audioThread = new Thread(() -> audioLoop(fr), "tuner-audio");
        audioThread.setPriority(Thread.MAX_PRIORITY);
        audioThread.start();
    }

    private AudioRecord openRecorder(int source) {
        try {
            int min = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (min <= 0) return null;
            AudioRecord r = new AudioRecord(source, SR, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, WIN * 4));
            if (r.getState() != AudioRecord.STATE_INITIALIZED) { r.release(); return null; }
            return r;
        } catch (Throwable t) {
            Log.w(TAG, "openRecorder " + source, t);
            return null;
        }
    }

    private synchronized void stopAudio() {
        running = false;
        Thread t = audioThread;
        audioThread = null;
        if (t != null) {
            try { t.join(500); } catch (InterruptedException ignored) { }
        }
        AudioRecord r = rec;
        rec = null;
        if (r != null) {
            try { r.stop(); } catch (Throwable ignored) { }
            try { r.release(); } catch (Throwable ignored) { }
        }
    }

    private void audioLoop(AudioRecord r) {
        PitchDetector pd = new PitchDetector(SR, WIN, 60, 1000);
        short[] hop = new short[HOP];
        float[] win = new float[WIN];
        int filled = 0;
        try {
            while (running) {
                int n = r.read(hop, 0, HOP);
                if (n <= 0) {
                    if (n < 0) throw new IllegalStateException("AudioRecord.read=" + n);
                    continue;
                }
                // slide window
                if (filled + n > WIN) {
                    int drop = filled + n - WIN;
                    System.arraycopy(win, drop, win, 0, filled - drop);
                    filled -= drop;
                }
                for (int i = 0; i < n; i++) win[filled + i] = hop[i] / 32768f;
                filled += n;
                if (filled < WIN) continue;
                final double hz = pd.detect(win);
                final float rms = pd.lastRms();
                ui.post(() -> onPitch(hz, rms));
            }
        } catch (Throwable t) {
            Log.e(TAG, "audio loop", t);
            ui.post(() -> {
                if (view != null && running) {
                    stopAudio();
                    view.setMessage(I18n.REC_STOPPED, I18n.RETRY);
                }
            });
        }
    }

    // ------------------------------------------------------------------ pitch -> UI (UI thread)

    private void onPitch(double hz, float rms) {
        if (view == null) return;
        tracker.process(hz, rms, SystemClock.uptimeMillis());
        if (tracker.active) view.setReading(tracker.current, (float) tracker.cents, (float) tracker.hz, tracker.inTune);
        else view.setIdle();
        for (int s = 0; s < 6; s++) view.setDone(s, tracker.done[s]);
    }
}
