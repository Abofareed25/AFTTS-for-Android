package com.aftts.tts;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.ByteArrayOutputStream;
import java.util.*;

public class MainActivity extends Base {
    public static final String[] VOICES = {"Zephyr", "Puck", "Charon", "Kore", "Fenrir", "Leda",
            "Orus", "Aoede", "Callirrhoe", "Autonoe", "Enceladus", "Iapetus", "Umbriel", "Algieba",
            "Despina", "Erinome", "Algenib", "Rasalgethi", "Laomedeia", "Achernar", "Alnilam",
            "Schedar", "Gacrux", "Pulcherrima", "Achird", "Zubenelgenubi", "Vindemiatrix",
            "Sadachbia", "Sadaltager", "Sulafat"};

    private EditText testField;
    private TextView status;
    private Button speakBtn;
    private volatile boolean testStop;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView[] sv = new ScrollView[1];
        LinearLayout ll = page(sv);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView title = heading(getString(R.string.app_name));
        head.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        int sz = dp(48);
        ImageButton set = new ImageButton(this);
        set.setImageResource(android.R.drawable.ic_menu_preferences);
        set.setColorFilter(isDark() ? 0xFFFFFFFF : 0xFF222222);
        set.setBackground(null);
        set.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        set.setContentDescription(getString(R.string.settings_button_desc));
        set.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        head.addView(set, new LinearLayout.LayoutParams(sz, sz));
        ll.addView(head);

        addChooser(ll, "ar");
        addChooser(ll, "en");

        ll.addView(section(getString(R.string.sec_test)));
        testField = new EditText(this);
        testField.setMinLines(2);
        testField.setText(R.string.sample_text);
        testField.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18);
        target48(testField);
        ll.addView(label(getString(R.string.label_test), testField));
        ll.addView(testField);
        speakBtn = button(getString(R.string.speak));
        speakBtn.setOnClickListener(v -> doSpeak());
        ll.addView(speakBtn);
        Button stop = button(getString(R.string.stop));
        stop.setOnClickListener(v -> { testStop = true; TinyVoca.cancelStopped(); status.setText(R.string.stopped); });
        ll.addView(stop);
        status = text(getString(R.string.status_idle), 16, 12);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);
        ll.addView(status);

        ll.addView(section(getString(R.string.sec_sliders)));
        addSlider(ll, R.string.label_rate, "rate", 50, 500);
        addSlider(ll, R.string.label_pitch, "pitch", 50, 200);
        addSlider(ll, R.string.label_volume, "vol", 0, 200);
        android.widget.LinearLayout outer = new android.widget.LinearLayout(this);
        outer.setOrientation(android.widget.LinearLayout.VERTICAL);
        outer.addView(sv[0], new android.widget.LinearLayout.LayoutParams(-1, 0, 1f));
        TextView footer = text("Made by ABO FAREED", 12, 0);
        footer.setGravity(android.view.Gravity.CENTER);
        footer.setAlpha(0.6f);
        footer.setPadding(0, dp(12), 0, dp(4));
        footer.setFocusable(true);
        footer.setContentDescription(getString(R.string.made_by_cd));
        outer.addView(footer);
        setContentView(outer);
    }

    private void addSlider(LinearLayout ll, int labelRes, final String key, final int min, int max) {
        final String name = getString(labelRes);
        final TextView lab = label(name, null);
        int cur = Math.round(p.getFloat(key, 1f) * 100);
        final SeekBar sb = accessibleSlider(name, min, max, cur, lab,
                val -> p.edit().putFloat(key, val / 100f).apply());
        ll.addView(lab);
        ll.addView(sb);
    }

    private void addChooser(LinearLayout ll, final String lang) {
        final List<String> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        final String saved = Prefs.src(p, lang);
        if (RemovedVoice.source(saved)) {
            String fallback = Synth.recoverRemoved(this, p, lang);
            Catalog.Voice voice = fallback.startsWith("off:") ? Catalog.find(fallback.substring(4)) : null;
            ids.add(saved);
            names.add(voice == null ? getString(R.string.removed_voice_no_offline)
                    : getString(R.string.removed_voice_using, Prefs.displayName(p, voice)));
        }
        if (!p.getString(Prefs.K_KEY, "").trim().isEmpty()) {
            ids.add("gemini"); names.add(getString(R.string.src_gemini) + " - " + p.getString(Prefs.K_VOICE, "Leda"));
        }
        for (Catalog.Voice v : Catalog.ALL)
            if (v.lang.equals(lang) && ModelStore.installed(this, v.id)) {
                ids.add("off:" + v.id);
                names.add(Prefs.displayName(p, v) + " (" + Catalog.providerOf(v) + ")");
            }
        for (SysEngine.Info e : SysEngine.list(this)) {
            ids.add(SysEngine.PREFIX + e.pkg);
            names.add(SysEngine.pickerName(this, e));
        }
        Spinner s = new Spinner(this);
        String title = getString(lang.equals("ar") ? R.string.choose_ar : R.string.choose_en);
        if (ids.isEmpty()) {
            ids.add(""); names.add(getString(R.string.no_voices));
        }
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setSelection(Math.max(0, ids.indexOf(Prefs.src(p, lang))));
        s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (pos >= 0 && pos < ids.size() && !ids.get(pos).isEmpty())
                    p.edit().putString("src_" + lang, ids.get(pos)).apply();
            }
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        ll.addView(label(title, s));
        ll.addView(s);
    }

    private void doSpeak() {
        final String text = testField.getText().toString();
        if (text.trim().isEmpty()) { status.setText(R.string.err_empty); return; }
        speakBtn.setEnabled(false);
        testStop = false;
        status.setText(R.string.working);
        final String lang = Synth.langOfText(text);
        final Context app = getApplicationContext();
        new Thread(() -> {
            try {
                final ByteArrayOutputStream buf = new ByteArrayOutputStream();
                final int[] rate = {24000};
                Synth.speak(app, text, lang, 1f, 1f, new Offline.Sink() {
                    public void start(int r) { rate[0] = r; }
                    public void write(byte[] pcm, int off, int len) { buf.write(pcm, off, len); }
                    public boolean stopped() { return testStop; }
                });
                runOnUiThread(() -> status.setText(testStop ? getString(R.string.stopped) : getString(R.string.playing)));
                if (!testStop) Player.play(buf.toByteArray(), rate[0]);
                runOnUiThread(() -> { status.setText(testStop ? R.string.stopped : R.string.done_ok); speakBtn.setEnabled(true); });
            } catch (final TtsException e) {
                runOnUiThread(() -> { status.setText(errorText(e)); speakBtn.setEnabled(true); });
            } catch (final Throwable t) {
                runOnUiThread(() -> { status.setText(getString(R.string.err_server) + ": " + t); speakBtn.setEnabled(true); });
            }
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // voices may have been downloaded or keys added in Settings
        if (!isFinishing()) recreateIfVoicesChanged();
    }

    private String sig;
    private void recreateIfVoicesChanged() {
        StringBuilder b = new StringBuilder();
        b.append(p.getString(Prefs.K_KEY, "").isEmpty());
        for (Catalog.Voice v : Catalog.ALL) if (ModelStore.installed(this, v.id)) b.append(v.id);
        b.append(SysEngine.signature(this));
        String s = b.toString();
        if (sig != null && !sig.equals(s)) { sig = s; recreate(); return; }
        sig = s;
    }
}
