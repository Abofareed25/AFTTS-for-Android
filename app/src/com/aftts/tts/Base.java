package com.aftts.tts;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.*;
import java.util.Locale;

/** Shared language/theme handling and small view helpers. */
public abstract class Base extends Activity {
    protected SharedPreferences p;
    private String madeLang, madeTheme;

    static String resolveLang(Context c) {
        // the app's own language setting: ar, en, or system (follow the device language)
        String l = Prefs.get(c).getString(Prefs.K_UI_LANG, "system");
        if (l.equals("ar") || l.equals("en")) return l;
        return Locale.getDefault().getLanguage().startsWith("ar") ? "ar" : "en";
    }

    /** light, dark, or amoled. "system" follows the device: a dark device gets the Black AMOLED theme. */
    static String resolveTheme(Context c) {
        String t = Prefs.theme(Prefs.get(c));
        if (t.equals("light") || t.equals("dark") || t.equals("amoled")) return t;
        int m = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return m == Configuration.UI_MODE_NIGHT_YES ? "amoled" : "light";
    }

    @Override
    protected void attachBaseContext(Context base) {
        madeLang = resolveLang(base);
        Locale loc = new Locale(madeLang);
        Locale.setDefault(loc);
        Configuration c = new Configuration(base.getResources().getConfiguration());
        c.setLocale(loc);
        c.setLayoutDirection(loc);
        super.attachBaseContext(base.createConfigurationContext(c));
    }

    protected String uiLang() { return madeLang; }

    protected boolean isDark() { return !resolveTheme(this).equals("light"); }
    protected boolean isAmoled() { return resolveTheme(this).equals("amoled"); }

    private boolean catalogAtCreate, catalogHandled;

    private final Runnable catalogReady = new Runnable() {
        public void run() { if (!isFinishing()) catalogArrived(); }
    };

    /** One refill per page, whether the catalog report arrives as a callback or is noticed in onResume. */
    private void catalogArrived() {
        if (catalogHandled) return;
        catalogHandled = true;
        onCatalogReady();
    }

    @Override
    protected void onCreate(Bundle saved) {
        p = Prefs.get(this);
        catalogAtCreate = Catalog.warmed();
        // Both of these read the disk and the package manager; they run in the background so the page
        // appears at once, and onCatalogReady() fills in what they add.
        Catalog.warmAsync(this);
        SysEngine.warmAsync(this);
        madeTheme = resolveTheme(this);
        setTheme(madeTheme.equals("light") ? android.R.style.Theme_Material_Light_NoActionBar : madeTheme.equals("amoled") ? R.style.AmoledTheme : android.R.style.Theme_Material_NoActionBar);
        super.onCreate(saved);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Catalog.addReadyListener(catalogReady);
        // the catalog can finish between onCreate and here, which would miss the callback
        if (Catalog.warmed() && !catalogAtCreate) catalogArrived();
        if (!resolveLang(this).equals(madeLang) || !resolveTheme(this).equals(madeTheme)) recreate();
    }

    @Override
    protected void onPause() {
        Catalog.removeReadyListener(catalogReady);
        super.onPause();
    }

    /** Called on the UI thread when the voice catalog finished loading after this page was drawn. */
    protected void onCatalogReady() {}

    protected TextView text(String s, int sp, int top) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setPadding(0, top, 0, 4);
        return t;
    }

    protected TextView heading(String s) {
        TextView t = text(s, 26, 0);
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        return t;
    }

    protected TextView section(String s) {
        TextView t = text(s, 20, 28);
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        return t;
    }

    protected int dp(int v) { return (int) Math.ceil(v * getResources().getDisplayMetrics().density); }

    /** Make sure a control is at least 48dp tall (and wide) so it is a valid touch target. */
    protected <V extends View> V target48(V v) {
        v.setMinimumHeight(dp(48));
        v.setMinimumWidth(dp(48));
        return v;
    }

    protected TextView label(String s, View target) {
        TextView t = text(s, 17, 24);
        if (target != null) {
            target.setId(View.generateViewId());
            t.setLabelFor(target.getId());
            if (target instanceof EditText && ((EditText) target).getHint() == null) ((EditText) target).setHint(s);
            if (target instanceof Spinner) target.setMinimumHeight(dp(48));
        }
        return t;
    }

    protected Button button(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        target48(b);
        return b;
    }

    /** Move TalkBack focus to this view once it is laid out. */
    protected void focusA11y(final View v) {
        if (v == null) return;
        v.post(() -> {
            v.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED);
            v.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
        });
    }

    /** Spoken announcement through TalkBack (also fine when TalkBack is off). */
    protected void say(String s) {
        if (s == null || s.isEmpty()) return;
        getWindow().getDecorView().announceForAccessibility(s);
    }

    /**
     * Shows a message and takes it away again after a few seconds, so no status line stays on the screen.
     * flash() leaves the announcement to the view itself (live regions announce their own changes);
     * flashSay() also speaks the message through TalkBack.
     */
    private final java.util.WeakHashMap<TextView, Integer> flashGen = new java.util.WeakHashMap<>();

    protected void flash(TextView tv, CharSequence s) { flash(tv, s, 4000, false); }

    protected void flashSay(TextView tv, CharSequence s) { flash(tv, s, 4000, true); }

    protected void flash(final TextView tv, final CharSequence s, long ms, boolean announce) {
        if (tv == null || s == null) return;
        tv.setText(s);
        if (announce) say(s.toString());
        Integer old = flashGen.get(tv);
        int gen = (old == null ? 0 : old.intValue()) + 1;
        flashGen.put(tv, Integer.valueOf(gen));
        final int mine = gen;
        tv.postDelayed(new Runnable() {
            public void run() {
                Integer now = flashGen.get(tv);
                if (now != null && now.intValue() == mine && tv.getText().length() > 0) tv.setText("");
            }
        }, ms);
    }

    /**
     * A slider that TalkBack reads as "name, value %", with real value (not the 0-based progress),
     * plus explicit actions: one step up, one step down, and reset to the normal value. The step is
     * the unit TalkBack moves by, so every swipe changes the value by exactly that much.
     */
    protected SeekBar accessibleSlider(final String name, final int min, final int max, int current,
                                       final TextView visibleLabel, final java.util.function.IntConsumer onChange) {
        return accessibleSlider(name, min, max, current, visibleLabel, 1, 100, onChange);
    }

    protected SeekBar accessibleSlider(final String name, final int min, final int max, int current,
                                       final TextView visibleLabel, final int step, final int reset,
                                       final java.util.function.IntConsumer onChange) {
        final int swipe = Math.max(1, step); // one TalkBack swipe moves this many points
        final SeekBar sb = new SeekBar(this);
        target48(sb);
        sb.setMax(Math.max(1, max - min)); // one position is one point, so the +/- buttons can move by 1
        sb.setProgress(Math.max(0, Math.min(sb.getMax(), Math.max(min, Math.min(max, current)) - min)));
        final String pct = getString(R.string.percent_fmt);
        final Runnable refresh = () -> {
            int val = min + sb.getProgress();
            String v = String.format(Locale.getDefault(), pct, val);
            visibleLabel.setText(name + ": " + v);
            if (Build.VERSION.SDK_INT >= 30) {
                sb.setContentDescription(name);
                sb.setStateDescription(v);
            } else {
                sb.setContentDescription(name + ", " + v);
            }
        };
        refresh.run();
        final int A_UP = 0x7f0f0001, A_DOWN = 0x7f0f0002, A_RESET = 0x7f0f0003;
        sb.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                if (Build.VERSION.SDK_INT < 30) info.setRangeInfo(null);
                info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(A_UP, getString(R.string.act_increase)));
                info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(A_DOWN, getString(R.string.act_decrease)));
                info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(A_RESET, getString(R.string.act_reset)));
            }
            @Override
            public boolean performAccessibilityAction(View host, int action, Bundle args) {
                int pos = sb.getProgress();
                // TalkBack's own swipe up/down on a slider arrives as a scroll action: move one step
                if (action == A_UP || action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) pos = Math.min(sb.getMax(), pos + swipe);
                else if (action == A_DOWN || action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) pos = Math.max(0, pos - swipe);
                else if (action == A_RESET) pos = Math.max(min, Math.min(max, reset)) - min;
                else return super.performAccessibilityAction(host, action, args);
                sb.setProgress(pos);
                return true;
            }
        });
        final int[] lastPos = {sb.getProgress()};
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                refresh.run();
                onChange.accept(min + v);
                // the same tick the buttons give, so a drag, a TalkBack swipe and a button press all
                // feel the same: one tick per step of the value
                if (v != lastPos[0]) {
                    lastPos[0] = v;
                    s.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                }
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        // the slider announces its own name and value; the text above it is only the visual caption
        visibleLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return sb;
    }

    protected EditText field(String value, boolean secret) {
        EditText e = new EditText(this);
        e.setInputType(secret ? (android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                : android.text.InputType.TYPE_CLASS_TEXT);
        e.setSingleLine(true);
        e.setText(value);
        target48(e);
        return e;
    }

    /** Back at the top-left corner of a page the user entered; it disappears with the page. */
    protected void addBack(LinearLayout ll) {
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(android.view.Gravity.START);
        if (Build.VERSION.SDK_INT >= 17) top.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_LTR);
        Button back = button(getString(R.string.back));
        back.setContentDescription(getString(R.string.back));
        back.setOnClickListener(x -> finish());
        top.addView(back);
        ll.addView(top);
    }

    protected LinearLayout page(ScrollView[] out) {
        ScrollView sv = new ScrollView(this);
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        ll.setPadding(pad, pad, pad, pad);
        sv.addView(ll);
        out[0] = sv;
        return ll;
    }

    protected String errorText(TtsException e) {
        String base;
        switch (e.code) {
            case TtsException.NO_KEY: base = getString(R.string.err_no_key); break;
            case TtsException.NETWORK: base = getString(R.string.err_network); break;
            case TtsException.BAD_KEY: base = getString(R.string.err_bad_key); break;
            case TtsException.QUOTA: base = getString(R.string.err_quota); break;
            case TtsException.NO_VOICE: base = getString(R.string.err_no_voice); break;
            case TtsException.TRANSCRIPT: base = getString(R.string.err_tts_transcript); break;
            case TtsException.ACCESS: base = getString(R.string.err_tts_access); break;
            case TtsException.MODEL: base = getString(R.string.err_tts_model); break;
            case TtsException.REQUEST: base = getString(R.string.err_tts_request); break;
            default: base = getString(R.string.err_server);
        }
        if (e.getMessage() != null && !e.getMessage().isEmpty()) base = base + "\n" + e.getMessage();
        return base;
    }
}
