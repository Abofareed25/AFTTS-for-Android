package com.aftts.tts;

import android.content.Intent;
import android.os.Bundle;
import android.widget.*;

/** Holds every offline voice provider; each provider screen has its own downloads. */
public class DownloadVoicesActivity extends Base {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView[] sv = new ScrollView[1];
        LinearLayout ll = page(sv);
        addBack(ll);
        ll.addView(heading(getString(R.string.download_voices)));
        VoiceSearch.add(this,ll,null);
        ll.addView(text(getString(R.string.download_voices_note), 14, 4));
        // Each engine is its own section, in alphabetical order.
        java.util.List<String> provs = new java.util.ArrayList<>(java.util.Arrays.asList(SettingsActivity.PROVIDERS));
        java.util.Collections.sort(provs, (a, b) -> a.compareToIgnoreCase(b));
        java.util.List<Catalog.Voice> snapshot = Catalog.stableSnapshot();
        for (final String name : provs) {
            if(VoiceSearch.GEMINI.equals(name))continue; // online setup already has its own Settings entry
            int n = 0;
            for (Catalog.Voice v : snapshot) if (Catalog.providerOf(v).equals(name)) n++;
            Button b = button(name + " (" + getString(R.string.offline_count, n) + ")");
            b.setOnClickListener(v -> startActivity(new Intent(this, ProviderActivity.class).putExtra("provider", name)));
            ll.addView(b);
        }
        Button about = button(getString(R.string.about_btn));
        about.setContentDescription(getString(R.string.about_btn));
        about.setFocusable(true);
        about.setClickable(true);
        about.setOnClickListener(v -> startActivity(new Intent(this, AboutActivity.class)));
        ll.addView(about);
        setContentView(sv[0]);
        // keep the Fasih voice list fresh: new voices on the GitHub release show up here
        final android.app.Activity self = this;
        new Thread(() -> {
            final boolean fresh = Catalog.refreshFasih(getApplicationContext()) | Catalog.refreshAuto(getApplicationContext());
            runOnUiThread(() -> { if (!isFinishing() && fresh) recreate(); });
        }).start();
    }
}
