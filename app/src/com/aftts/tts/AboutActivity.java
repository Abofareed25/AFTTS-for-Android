package com.aftts.tts;

import android.os.Bundle;
import android.widget.*;
import java.io.InputStream;

/** Fasih credits and licences, opened from the AF TTS settings screen. */
public class AboutActivity extends Base {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView[] sv = new ScrollView[1];
        final LinearLayout ll = page(sv);
 addBack(ll);
        ll.addView(heading(getString(R.string.about_title)));
        ll.addView(section(getString(R.string.about_heading)));
        ll.addView(text(getString(R.string.about_body), 16, 4));
        ll.addView(text(getString(R.string.fasih_components), 15, 6));
        ll.addView(section(getString(R.string.about_voices_heading)));
        ll.addView(text(getString(R.string.about_cs), 14, 8));
        java.util.TreeMap<String, StringBuilder> by = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        java.util.List<Catalog.Voice> srt = new java.util.ArrayList<>(Catalog.ALL);
        java.util.Collections.sort(srt, (a, b) -> a.name.compareToIgnoreCase(b.name));
        for (Catalog.Voice cv : srt) {
            String pr = Catalog.providerOf(cv);
            StringBuilder sb = by.get(pr); if (sb == null) { sb = new StringBuilder(); by.put(pr, sb); }
            sb.append(cv.name).append(": ").append(cv.license == null || cv.license.isEmpty() ? "?" : cv.license).append("\n");
        }
        for (java.util.Map.Entry<String, StringBuilder> en : by.entrySet()) {
            ll.addView(text(en.getKey() + "\n" + en.getValue().toString().trim(), 14, 8));
        }
        final Button gpl = button(getString(R.string.about_gpl));
        gpl.setOnClickListener(v -> {
            gpl.setEnabled(false);
            String t;
            try (InputStream in = getAssets().open("licenses/GPL-3.0.txt")) {
                java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] b = new byte[8192]; int n;
                while ((n = in.read(b)) > 0) o.write(b, 0, n);
                t = new String(o.toByteArray(), "UTF-8");
            } catch (Exception e) { t = "https://www.gnu.org/licenses/gpl-3.0.txt"; }
            ll.addView(text(t, 14, 4));
        });
        ll.addView(gpl);
        final Button cad = button(getString(R.string.about_cadence));
        cad.setOnClickListener(v -> {
            cad.setEnabled(false);
            String t;
            try (InputStream in = getAssets().open("licenses/Cadence-Pulse-LICENSE.txt")) {
                java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] b = new byte[8192]; int n;
                while ((n = in.read(b)) > 0) o.write(b, 0, n);
                t = new String(o.toByteArray(), "UTF-8");
            } catch (Exception e) { t = "https://github.com/notex29/cadence-pulse-android-sdk"; }
            ll.addView(text(t, 14, 4));
        });
        ll.addView(cad);
        setContentView(sv[0]);
        setTitle(getString(R.string.about_title));
    }
}
