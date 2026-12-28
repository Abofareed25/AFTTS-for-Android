package com.aftts.tts;

import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

public class SettingsActivity extends Base {
    static final String[] PROVIDERS = {"Gemini", "Fasih", "RH Voice", "Fasih Neural", "Tiny Voca", "Phonon", "Cadence", "eSpeak", "Piper", "Kokoro", "Kitten", "Matcha", "MMS", "Nabra", "Clarity Synth", "VITS", "Melo TTS", "Coqui", "Supertonic", "PocketTTS"};

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView[] sv = new ScrollView[1];
        LinearLayout ll = page(sv);
        addBack(ll);
        ll.addView(heading(getString(R.string.settings_section)));

        // app language and theme
        ll.addView(section(getString(R.string.app_section)));
        RadioGroup langG = new RadioGroup(this);
        final RadioButton lAr = radio(getString(R.string.ui_lang_ar)), lEn = radio(getString(R.string.ui_lang_en)), lSys = radio(getString(R.string.system_default));
        langG.addView(lAr); langG.addView(lEn); langG.addView(lSys);
        String curLang = p.getString(Prefs.K_UI_LANG, "system");
        (curLang.equals("ar") ? lAr : curLang.equals("en") ? lEn : lSys).setChecked(true);
        langG.setOnCheckedChangeListener((g, id) -> {
            p.edit().putString(Prefs.K_UI_LANG, id == lAr.getId() ? "ar" : id == lEn.getId() ? "en" : "system").apply();
            recreate();
        });
        ll.addView(label(getString(R.string.language), null));
        ll.addView(langG);
        RadioGroup thG = new RadioGroup(this);
        final RadioButton tLight = radio(getString(R.string.ui_theme_light)), tDark = radio(getString(R.string.ui_theme_dark)),
                tAmoled = radio(getString(R.string.ui_theme_amoled)), tSys = radio(getString(R.string.system_default));
        thG.addView(tLight); thG.addView(tDark); thG.addView(tAmoled); thG.addView(tSys);
        String curTheme = Prefs.theme(p);
        (curTheme.equals("light") ? tLight : curTheme.equals("dark") ? tDark : curTheme.equals("amoled") ? tAmoled : tSys).setChecked(true);
        thG.setOnCheckedChangeListener((g, id) -> {
            p.edit().putString(Prefs.K_THEME, id == tLight.getId() ? "light" : id == tDark.getId() ? "dark" : id == tAmoled.getId() ? "amoled" : "system").apply();
            recreate();
        });
        ll.addView(label(getString(R.string.ui_theme), null));
        ll.addView(thG);

        // 3. online voice (Gemini)
        ll.addView(section(getString(R.string.online_voice)));
        Button gem = button("Gemini (" + getString(R.string.online) + ")");
        gem.setOnClickListener(v -> startActivity(new Intent(this, ProviderActivity.class).putExtra("provider", "Gemini")));
        ll.addView(gem);

        // 3b. download voices (all offline providers live inside)
        Button dv = button(getString(R.string.download_voices));
        dv.setOnClickListener(v -> startActivity(new Intent(this, DownloadVoicesActivity.class)));
        ll.addView(dv);

        // 3c. manage downloaded voices
        Button mv = button(getString(R.string.manage_voices));
        mv.setOnClickListener(v -> startActivity(new Intent(this, ManageVoicesActivity.class)));
        ll.addView(mv);

        // 3d. reading preferences
        ll.addView(section(getString(R.string.reading_prefs)));
        ll.addView(text(getString(R.string.rp_note), 16, 4));
        addVoicePicker(ll, Prefs.K_RP_EMOJI, R.string.rp_emoji_voice);
        addVoicePicker(ll, Prefs.K_RP_NUMBER, R.string.rp_number_voice);
        addVoicePicker(ll, Prefs.K_RP_PUNCT, R.string.rp_punct_voice);
        final String levelTitle = getString(R.string.rp_level);
        RadioGroup pg = new RadioGroup(this);
        final RadioButton la = radio(getString(R.string.rp_level_all)), ls = radio(getString(R.string.rp_level_some)),
                ln = radio(getString(R.string.rp_level_none));
        pg.addView(la); pg.addView(ls); pg.addView(ln);
        String lv = Prefs.punctLevel(p);
        (lv.equals("all") ? la : lv.equals("some") ? ls : ln).setChecked(true);
        pg.setOnCheckedChangeListener((g, id) ->
                p.edit().putString(Prefs.K_RP_LEVEL, id == la.getId() ? "all" : id == ls.getId() ? "some" : "none").apply());
        ll.addView(label(levelTitle, null));
        ll.addView(pg);
        ll.addView(text(getString(R.string.rp_level_note), 15, 4));

        // 3e. Arabic vowel marks (tashkeel) for the Arabic Fasih voices
        ll.addView(section(getString(R.string.diac_section)));
        ll.addView(text(getString(R.string.diac_note), 16, 4));
        RadioGroup dg = new RadioGroup(this);
        final RadioButton dbq = radio(getString(R.string.diac_barq)), drw = radio(getString(R.string.diac_rawi)),
                dbs = radio(getString(R.string.diac_basic)), dcb = radio(getString(R.string.diac_combined));
        dg.addView(dcb); dg.addView(dbq); dg.addView(drw); dg.addView(dbs);
        String dm = Diacritizer.mode(this);
        (dm.equals(Diacritizer.RAWI) ? drw : dm.equals(Diacritizer.BASIC) ? dbs : dm.equals(Diacritizer.COMBINED) ? dcb : dbq).setChecked(true);
        dg.setOnCheckedChangeListener((g, id) -> {
            String m = id == drw.getId() ? Diacritizer.RAWI : id == dbs.getId() ? Diacritizer.BASIC : id == dcb.getId() ? Diacritizer.COMBINED : Diacritizer.BARQ;
            p.edit().putString(Diacritizer.K_DIAC, m).putBoolean(Diacritizer.K_DIAC_USER, true).apply();
            if (!m.equals(Diacritizer.BASIC)) Diacritizer.warm(this);
        });
        ll.addView(label(getString(R.string.diac_label), null));
        ll.addView(dg);
        ll.addView(text(getString(R.string.diac_license), 15, 4));

        // 3e2. consonant repair (Fasih), Arabic world voices
        ll.addView(section(getString(R.string.repair_title)));
        ll.addView(text(getString(R.string.repair_note), 16, 4));
        final CheckBox rep = new CheckBox(this);
        rep.setText(getString(R.string.repair_title)); rep.setTextSize(18); rep.setChecked(Repair.on(this)); target48(rep);
        rep.setOnCheckedChangeListener((b, on) -> {
            p.edit().putBoolean(Repair.KEY, on).apply();
            final android.content.Context cx = getApplicationContext();
            new Thread(() -> Repair.apply(cx, on)).start();
        });
        ll.addView(rep);

        // 4. shortcuts
        ll.addView(section(getString(R.string.shortcuts)));
        Button tts = button(getString(R.string.open_tts_settings));
        tts.setOnClickListener(v -> {
            try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); }
            catch (Exception e) { try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Exception e2) {} }
        });
        ll.addView(tts);
        Button acc = button(getString(R.string.open_accessibility));
        acc.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); } catch (Exception e) {}
        });
        ll.addView(acc);
        setContentView(sv[0]);
    }

    private String voiceSig() {
        StringBuilder b = new StringBuilder();
        b.append(p.getString(Prefs.K_KEY, "").trim().isEmpty());
        for (Catalog.Voice v : Catalog.ALL) if (ModelStore.installed(this, v.id)) b.append(v.id);
        b.append(SysEngine.signature(this));
        return b.toString();
    }

    private String sig;

    @Override
    protected void onResume() {
        super.onResume();
        // voices may have been downloaded or deleted since this page was built
        String now = voiceSig();
        if (sig != null && !sig.equals(now) && !isFinishing()) { sig = now; recreate(); return; }
        sig = now;
    }

    /** A spinner with "automatic" (same voice as the surrounding text language), Gemini if a key exists, and every downloaded voice. */
    private void addVoicePicker(LinearLayout ll, final String key, int titleRes) {
        final java.util.List<String> ids = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        String saved = Prefs.rpVoice(p, key);
        if (RemovedVoice.source(saved)) {
            ids.add(saved); names.add(getString(R.string.removed_reading_voice));
        }
        ids.add("auto"); names.add(getString(R.string.rp_auto));
        if (!p.getString(Prefs.K_KEY, "").trim().isEmpty()) {
            ids.add("gemini"); names.add(getString(R.string.src_gemini) + " - " + p.getString(Prefs.K_VOICE, "Leda"));
        }
        for (Catalog.Voice v : Catalog.ALL) if (ModelStore.installed(this, v.id)) {
            ids.add("off:" + v.id);
            names.add(Prefs.displayName(p, v) + " (" + Catalog.langName(this, v.lang)
                    + ", " + Catalog.providerOf(v) + ")");
        }
        for (SysEngine.Info e : SysEngine.list(this)) {
            ids.add(SysEngine.PREFIX + e.pkg);
            names.add(SysEngine.pickerName(this, e));
        }
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(a);
        sp.setSelection(Math.max(0, ids.indexOf(Prefs.rpVoice(p, key))));
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, android.view.View view, int pos, long id) {
                if (pos >= 0 && pos < ids.size()) p.edit().putString(key, ids.get(pos)).apply();
            }
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        String title = getString(titleRes);
        ll.addView(label(title, sp));
        ll.addView(sp);
    }

    private RadioButton radio(String s) {
        RadioButton r = new RadioButton(this);
        r.setId(android.view.View.generateViewId());
        r.setText(s);
        r.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18);
        target48(r);
        return r;
    }
}
