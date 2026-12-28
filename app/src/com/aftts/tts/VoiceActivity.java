package com.aftts.tts;

import android.content.Context;
import android.os.Bundle;
import android.widget.*;

/** One voice on its own page: everything known about it, then the download and sample buttons. */
public class VoiceActivity extends Base {
    static final String EXTRA_ID = "voice";

    private Catalog.Voice v;
    private TextView statusLine;
    private Button action, play;
    private EditText speaker, alias;
    private volatile boolean running;
    private String pendingId;
    private final boolean[] cancel = {false};

    private final SamplePlayer.Host sampleHost = new SamplePlayer.Host() {
        public void onSampleState(String voiceId) {
            if (play == null) return;
            play.setText(SamplePlayer.isBusy(v.id) ? R.string.stop : R.string.play_sample);
        }
        public void onSampleBroken(String voiceId) {
            // keep the button: the status line already says why it failed
        }
        public void onSampleMessage(String text) {
            if (statusLine != null && !running) flashSay(statusLine, text); else say(text);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        String id = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_ID);
        v = id == null ? null : Catalog.find(id);
        if (v == null && id != null && !Catalog.warmed()) {
            // The catalog is still loading in the background: show this voice as soon as it is known
            // instead of closing the page.
            pendingId = id;
            setTitle(getString(R.string.app_name));
            setContentView(text(getString(R.string.working), 16, 24));
            return;
        }
        if (v == null) { finish(); return; }
        setTitle(v.name);
        setContentView(build());
        refreshStateAsync();
    }

    @Override
    protected void onCatalogReady() {
        if (pendingId == null) { refreshStateAsync(); return; }
        Catalog.Voice found = Catalog.find(pendingId);
        if (found == null) { finish(); return; }
        pendingId = null;
        v = found;
        setTitle(v.name);
        setContentView(build());
        refreshStateAsync();
    }

    private android.view.View build() {
        ScrollView[] sv = new ScrollView[1];
        LinearLayout ll = page(sv);
        addBack(ll);
        ll.addView(heading(v.name));

        StringBuilder info = new StringBuilder();
        info.append(getString(R.string.size)).append(": ~").append(v.mb).append(" MB\n");
        info.append(getString(R.string.language)).append(": ").append(Catalog.langName(this, v.lang));
        if (v.engine != null && !v.engine.isEmpty()) info.append('\n').append(getString(R.string.engine)).append(": ").append(v.engine);
        if (v.license != null && !v.license.isEmpty()) info.append('\n').append(getString(R.string.license)).append(": ").append(v.license);
        if (v.note != null && !v.note.isEmpty()) info.append('\n').append(v.note);
        TextView infoView = text(info.toString(), 15, 6);
        ll.addView(infoView);

        statusLine = text("", 16, 10);
        statusLine.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ll.addView(statusLine);

        if (Catalog.multiSpeaker(v)) {
            speaker = field(String.valueOf(Prefs.spkFor(p, v.id)), false);
            speaker.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            ll.addView(label(getString(R.string.label_speaker), speaker));
            ll.addView(speaker);
        }

        alias = field(p.getString("alias_" + v.id, ""), false);
        alias.setHint(v.name);
        ll.addView(label(getString(R.string.voice_name) + " (" + v.name + ")", alias));
        ll.addView(alias);
        Button save = button(getString(R.string.save));
        save.setContentDescription(getString(R.string.save) + ", " + v.name);
        save.setOnClickListener(x -> saveAll());
        ll.addView(save);

        action = button(getString(R.string.download));
        action.setOnClickListener(x -> onAction());
        ll.addView(action);

        play = button(getString(R.string.play_sample));
        play.setContentDescription(getString(R.string.play_sample) + ", " + v.name);
        play.setVisibility(SamplePlayer.canPlay(this, v) ? android.view.View.VISIBLE : android.view.View.GONE);
        play.setOnClickListener(x -> SamplePlayer.toggle(getApplicationContext(), v, sampleHost));
        ll.addView(play);

        return sv[0];
    }

    private void refreshStateAsync() {
        final Context app = getApplicationContext();
        new Thread(() -> {
            final boolean installed = ModelStore.installed(app, v.id);
            final String version = ModelStore.version(app, v.id);
            final boolean update = ModelStore.updateAvailable(app, v);
            final boolean removed = ModelStore.removedSharedVoice(app, v.id);
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (running) return;
                String state = installed
                        ? getString(R.string.installed) + (version.isEmpty() ? "" : " (" + version + ")")
                        : getString(R.string.not_installed);
                statusLine.setText(state);
                if (action != null) {
                    String label;
                    if (installed) label = getString(update ? R.string.update : R.string.delete);
                    else label = getString(removed ? R.string.restore_voice : R.string.download);
                    action.setText(label);
                    action.setContentDescription(label + ", " + v.name);
                }
                if (play != null) {
                    // Play sample only where the publisher has a sample; nothing else here plays
                    boolean canPlay = SamplePlayer.canPlay(VoiceActivity.this, v);
                    play.setVisibility(canPlay ? android.view.View.VISIBLE : android.view.View.GONE);
                    play.setEnabled(canPlay);
                }
            });
        }).start();
    }

    private void onAction() {
        if (running) { synchronized (cancel) { cancel[0] = true; } return; }
        final Context app = getApplicationContext();
        new Thread(() -> {
            try {
                boolean installed = ModelStore.installed(app, v.id);
                boolean update = installed && ModelStore.updateAvailable(app, v);
                if (installed && !update) {
                    runOnUiThread(this::confirmDelete);
                    return;
                }
                start(app);
            } catch (Throwable t) {
                show(app.getString(R.string.dl_failed) + ": " + t.getMessage());
            }
        }).start();
    }

    private void confirmDelete() {
        if (isFinishing()) return;
        boolean removable = ModelStore.removablePack(this, v.id);
        String title = getString(removable ? R.string.tiny_remove : R.string.delete);
        String msg = removable
                ? getString(R.string.tiny_remove_msg, ModelStore.engineName(v.id), ModelStore.packName(this, v.id))
                : getString(R.string.deleted_named, Prefs.displayName(p, v));
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> deleteNow())
                .show();
    }

    private void deleteNow() {
        final Context app = getApplicationContext();
        new Thread(() -> {
            try {
                if (SamplePlayer.isBusy(v.id)) SamplePlayer.stop();
                ModelStore.delete(app, v.id);
                android.content.SharedPreferences.Editor e = p.edit();
                Prefs.clearVoiceChoice(p, e, v.id);
                e.apply();
                show(app.getString(R.string.deleted_named, v.name));
                refreshStateAsync();
            } catch (Throwable t) {
                show(app.getString(R.string.delete_voice_failed));
            }
        }).start();
    }

    private void start(final Context app) {
        running = true;
        synchronized (cancel) { cancel[0] = false; }
        runOnUiThread(() -> {
            if (action != null) { action.setText(R.string.cancel); action.setContentDescription(getString(R.string.cancel)); }
            if (statusLine != null) flashSay(statusLine, getString(R.string.starting));
        });
        say(getString(R.string.dl_started, v.name));
        new Thread(() -> {
            String result = null;
            try {
                ModelStore.install(app, v, (phase, done, total) -> {
                    String s;
                    if (phase.equals("download")) {
                        s = app.getString(R.string.downloading) + " " + (done / 1048576) + (total > 0 ? "/" + (total / 1048576) : "") + " MB";
                        if (total > 0) s += " (" + (done * 100 / total) + "%)";
                    } else s = app.getString(R.string.unpacking);
                    final String line = s;
                    runOnUiThread(() -> { if (statusLine != null && running) statusLine.setText(line); });
                }, cancel);
            } catch (Throwable t) {
                result = cancel[0] ? app.getString(R.string.cancelled) : (app.getString(R.string.dl_failed) + ": " + t.getMessage());
            }
            running = false;
            final String res = result;
            show(res != null ? res : app.getString(R.string.dl_done, v.name));
            refreshStateAsync();
        }).start();
    }

    private void show(final String s) {
        runOnUiThread(() -> {
            if (isFinishing()) return;
            if (statusLine != null) statusLine.setText(s);
            say(s);
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveSpeaker();
        SamplePlayer.stop();
    }

    private void saveAll() {
        android.content.SharedPreferences.Editor e = p.edit();
        String n = alias == null ? "" : alias.getText().toString().trim();
        if (n.isEmpty()) e.remove("alias_" + v.id); else e.putString("alias_" + v.id, n);
        if (speaker != null) {
            int k = 0;
            try { k = Integer.parseInt(speaker.getText().toString().trim()); } catch (Exception ignore) {}
            e.putInt("spkv_" + v.id, Math.max(0, k));
        }
        e.apply();
        say(getString(R.string.saved_named, Prefs.displayName(p, v)));
    }

    private void saveSpeaker() {
        if (speaker == null) return;
        int n = 0;
        try { n = Integer.parseInt(speaker.getText().toString().trim()); } catch (Exception ignore) {}
        p.edit().putInt("spkv_" + v.id, Math.max(0, n)).apply();
    }
}
