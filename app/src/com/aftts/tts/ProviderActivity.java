package com.aftts.tts;

import android.content.Context;
import android.content.Intent;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;

public class ProviderActivity extends Base {
    private static final Map<String, boolean[]> CANCEL = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String, String> PROG = new java.util.concurrent.ConcurrentHashMap<>();
    private static ProviderActivity cur;
    private static String focusVoice;
    private static final Map<String, Integer> LAST_PCT = new java.util.concurrent.ConcurrentHashMap<>();

    private String prov;
    private LinearLayout root;
    private TextView status;
    private EditText keyField, modelField, searchField;
    private String launchSearchVoice;
    private Spinner voiceSpinner;
    private final Map<String, EditText> spk = new HashMap<>();
    private final Map<String, TextView> rowName = new HashMap<>();
    private final Map<String, Button> rowBtn = new HashMap<>();
    private final Map<String, Button> rowListen = new HashMap<>();
    // Per-voice install state, worked out off the UI thread so a long section (Fasih, Phonon) stays quick.
    private final Map<String, Catalog.Voice> byId = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, String> rowGroup = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, RowState> state = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile boolean statePassRunning;

    private static final class RowState {
        boolean installed, update, removable, removed, shared;
        String version = "";
    }

    // Sample playback lives in SamplePlayer so this list and the single-voice page behave the same.
    private final SamplePlayer.Host sampleHost = new SamplePlayer.Host() {
        public void onSampleState(String voiceId) { updateAllListen(); }
        public void onSampleMessage(String text) { postMsg(text); }
        public void onSampleBroken(String voiceId) {
            // The voice keeps its Listen button: the message says what went wrong, and the next try
            // may well work. Hiding it for good is what made buttons disappear before.
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prov = getIntent().getStringExtra("provider");
        if (prov == null) prov = "Piper";
        setTitle(prov);
        launchSearchVoice=getIntent().getStringExtra(VoiceSearch.EXTRA_VOICE);
        if(launchSearchVoice==null)launchSearchVoice=getIntent().getStringExtra("voice");
        cur = this;
        showProviderForSearch();
        final boolean family = prov.equals("Fasih") || prov.equals("RH Voice") || prov.equals("Fasih Neural") || prov.equals("Tiny Voca")
                || prov.equals("Phonon") || prov.equals("Cadence");
        if (family || prov.equals("Piper") || prov.equals("Kitten")) {
            final android.app.Activity self = this;
            new Thread(() -> {
                final boolean fresh = family ? Catalog.refreshFasih(getApplicationContext()) : Catalog.refreshAuto(getApplicationContext());
                runOnUiThread(() -> { if (cur == self && fresh && !isFinishing()) showProviderForSearch(); });
            }).start();
        }
    }

    @Override
    protected void onDestroy() {
        if (cur == this) cur = null;
        super.onDestroy();
    }

    /** The catalog arrived after this page was drawn: the provider's voice list may be incomplete. */
    @Override
    protected void onCatalogReady() {
        if (cur != this || isFinishing() || builtWithCatalog) return;
        showProviderForSearch();
    }

    private void showProviderForSearch() {
        String keep=searchField==null?"":searchField.getText().toString();
        setContentView(build());
        if(!keep.isEmpty())searchField.setText(keep);
        if(launchSearchVoice!=null)VoiceSearch.jumpToMatch(root,launchSearchVoice);
    }

    private boolean builtWithCatalog;

    private android.view.View build() {
        builtWithCatalog = Catalog.warmed();
        rowBtn.clear(); rowListen.clear(); rowName.clear(); rowGroup.clear(); byId.clear(); state.clear(); spk.clear();
        statePassRunning = false;
        keyField = modelField = null;
        ScrollView[] sv = new ScrollView[1];
        root = page(sv);
        LinearLayout ll = root;
        addBack(ll);
        ll.addView(heading(prov));
        searchField=VoiceSearch.add(this,ll,prov);
        status = text("", 16, 8);
        status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_NONE);
        if (prov.equals("Gemini")) buildGemini(ll);
        else buildOffline(ll);
        ll.addView(status);
        return sv[0];
    }

    private void buildGemini(LinearLayout ll) {
        ll.addView(text(getString(R.string.gemini_note), 14, 4));
        keyField = field(p.getString(Prefs.K_KEY, ""), true);
        keyField.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyField.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
        if (android.os.Build.VERSION.SDK_INT >= 26) keyField.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
        ll.addView(label(getString(R.string.label_key), keyField));
        ll.addView(keyField);
        Button getKey = button(getString(R.string.get_key));
        getKey.setOnClickListener(v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))); } catch (Exception e) {}
        });
        ll.addView(getKey);
        voiceSpinner = spinner(MainActivity.VOICES, p.getString(Prefs.K_VOICE, "Leda"));
        voiceSpinner.setTag(VoiceSearch.GEMINI_PICKER_TAG);
        ll.addView(label(getString(R.string.label_voice), voiceSpinner));
        ll.addView(voiceSpinner);
        modelField = field(p.getString(Prefs.K_MODEL, Prefs.DEFAULT_MODEL), false);
        ll.addView(label(getString(R.string.label_model), modelField));
        ll.addView(modelField);
        addSave(ll);

    }

    private void addSave(LinearLayout ll) {
        Button save = button(getString(R.string.save));
        save.setOnClickListener(v -> { saveFields(); flashSay(status, getString(R.string.key_saved)); });
        ll.addView(save);
    }

    private Spinner spinner(String[] names, String sel) {
        Spinner s = new Spinner(this, Spinner.MODE_DROPDOWN);
        s.setMinimumHeight(dp(48));
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        for (int i = 0; i < names.length; i++) if (names[i].equals(sel)) s.setSelection(i);
        return s;
    }

    private void saveFields() {
        android.content.SharedPreferences.Editor e = p.edit();
        if (keyField != null) {
            e.putString(Prefs.K_KEY, keyField.getText().toString().trim())
                    .putString(Prefs.K_MODEL, modelField.getText().toString().trim())
                    .putString(Prefs.K_VOICE, MainActivity.VOICES[Math.max(0, voiceSpinner.getSelectedItemPosition())]);
        }
        for (Map.Entry<String, EditText> en : spk.entrySet()) {
            int n = 0;
            try { n = Integer.parseInt(en.getValue().getText().toString().trim()); } catch (Exception ignore) {}
            e.putInt("spkv_" + en.getKey(), Math.max(0, n));
        }
        e.apply();
    }

    private void buildOffline(LinearLayout ll) {
        ll.addView(text(getString(R.string.offline_note), 14, 4));
        if (prov.equals("eSpeak")) {
            // self-check, so an engine that fails to start on this device says why right on this screen
            final TextView chk = text("eSpeak engine: checking...", 14, 4);
            ll.addView(chk);
            final Context app = getApplicationContext();
            new Thread(() -> {
                final String r = Espeak.selfCheck(app);
                runOnUiThread(() -> { if (!isFinishing()) chk.setText(r); });
            }).start();
        }
        java.util.List<Catalog.Voice> mine = new ArrayList<>();
        for (Catalog.Voice v : Catalog.stableSnapshot()) if (Catalog.providerOf(v).equals(prov)) mine.add(v);
        java.util.Collections.sort(mine, (x, y) -> x.name.compareToIgnoreCase(y.name));
        for (String lang : Catalog.langOrder(this, mine)) {
            boolean header = false;
            for (Catalog.Voice v : mine) {
                if (!v.lang.equals(lang)) continue;
                if (!header) { ll.addView(section(Catalog.langName(this, lang))); header = true; }
                addRow(ll, v);
            }
        }
        // The rows are already on screen; their install state fills in from one background pass.
        refreshStatesAsync(null);
    }

    private Button small(String s) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(s);
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        target48(b);
        b.setMinimumWidth(dp(48));
        b.setMaxWidth(dp(104));
        b.setPadding(dp(2), 0, dp(2), 0);
        b.setAllCaps(false);
        return b;
    }

    /** The row shows only the voice name and its size; speaker details live on the voice page. */
    private static String rowLabel(Catalog.Voice v) {
        String n = v.name == null ? "" : v.name.replaceAll("(?i)\\s*\\([^)]*speaker[^)]*\\)\\s*$", "").trim();
        if (n.isEmpty()) n = v.name;
        return n + " - ~" + v.mb + " MB";
    }

    private void addRow(LinearLayout ll, Catalog.Voice v) {
        byId.put(v.id, v);
        rowGroup.put(v.id, ModelStore.groupKey(v.id));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(0, 6, 0, 6);

        Button nameBtn = new Button(this, null, android.R.attr.borderlessButtonStyle);
        nameBtn.setText(rowLabel(v));
        nameBtn.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16);
        nameBtn.setAllCaps(false);
        nameBtn.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
        target48(nameBtn);
        nameBtn.setTag(v.id);
        LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        wide.setMarginEnd(dp(4));
        nameBtn.setOnClickListener(x -> openVoice(v));
        row.addView(nameBtn, wide);
        rowName.put(v.id, nameBtn);

        Button b = small(getString(R.string.download));
        b.setOnClickListener(x -> rowClick(v));
        row.addView(b);
        rowBtn.put(v.id, b);

        if (SamplePlayer.canPlay(this, v)) {
            // a published sample, or an installed voice that can say a greeting of its own
            Button lb = small(getString(R.string.listen));
            lb.setContentDescription(getString(R.string.listen) + ", " + v.name);
            lb.setOnClickListener(x -> listenClick(v));
            row.addView(lb);
            rowListen.put(v.id, lb);
        }

        ll.addView(row);
        updateRow(v.id);
        if (v.id.equals(focusVoice)) { focusVoice = null; focusA11y(b); }
    }

    private RowState computeState(Catalog.Voice v) {
        RowState s = new RowState();
        try {
            s.installed = ModelStore.installed(this, v.id);
            s.version = ModelStore.version(this, v.id);
            s.update = ModelStore.updateAvailable(this, v);
            s.removable = ModelStore.removablePack(this, v.id);
            s.removed = ModelStore.removedSharedVoice(this, v.id);
            s.shared = ModelStore.sharedPack(v.id);
        } catch (Throwable t) {
            s.installed = false;
        }
        return s;
    }

    /** Work out the install state of every row off the UI thread, then fill the rows in one pass. */
    private void refreshStatesAsync(final String onlyGroup) {
        if (statePassRunning) return;
        final java.util.List<Catalog.Voice> todo = new ArrayList<>();
        for (Catalog.Voice v : byId.values()) {
            if (onlyGroup != null && !onlyGroup.equals(rowGroup.get(v.id))) continue;
            if (!state.containsKey(v.id)) todo.add(v);
        }
        if (todo.isEmpty()) return;
        statePassRunning = true;
        final ProviderActivity self = this;
        new Thread(() -> {
            for (Catalog.Voice v : todo) if (!state.containsKey(v.id)) state.put(v.id, computeState(v));
            runOnUiThread(() -> {
                statePassRunning = false;
                if (cur != self || isFinishing()) return;
                for (Catalog.Voice v : todo) updateRow(v.id);
            });
        }).start();
    }

    /** Recompute one group's states on the calling (background) thread, e.g. right after a download. */
    private void refreshStatesNow(String group) {
        for (Catalog.Voice v : new ArrayList<>(byId.values())) {
            if (!group.equals(rowGroup.get(v.id))) continue;
            state.remove(v.id);
            state.put(v.id, computeState(v));
        }
    }

    private void updateRow(String id) {
        TextView name = rowName.get(id);
        Button b = rowBtn.get(id);
        if (name == null || b == null) return;
        Catalog.Voice v = byId.get(id);
        if (v == null) return;
        String group = rowGroup.containsKey(id) ? rowGroup.get(id) : ModelStore.groupKey(id);
        RowState s = state.get(id);
        String action;
        String status;
        boolean actionOn = true;
        if (CANCEL.containsKey(group)) {
            action = getString(R.string.cancel);
            String progress = PROG.get(group);
            status = progress == null ? "" : progress;
        } else if (s == null) {
            action = getString(ModelStore.sharedPack(id) ? R.string.tiny_download : R.string.download);
            status = "";
            actionOn = false;
        } else if (s.installed) {
            if (s.update) {
                action = getString(R.string.update);
                status = getString(R.string.installed) + " (" + (s.version.isEmpty() ? getString(R.string.pack_not_verified) : s.version) + ")";
            } else {
                action = getString(s.removable ? R.string.tiny_remove : R.string.delete);
                status = getString(R.string.installed);
            }
        } else {
            action = getString(s.removed ? R.string.restore_voice : (s.shared ? R.string.tiny_download : R.string.download));
            status = getString(R.string.not_installed);
        }
        b.setText(action);
        b.setEnabled(actionOn);
        b.setContentDescription(action + ", " + v.name + ", " + v.mb + " MB");
        String said = v.name + ", ~" + v.mb + " MB" + (status.isEmpty() ? "" : ", " + status)
                + ". " + getString(R.string.license) + ": " + v.license
                + (v.note == null || v.note.isEmpty() ? "" : ". " + v.note);
        name.setContentDescription(said);
        updateRowListen(id);
    }

    private void updateAllListen() {
        for (String id : rowListen.keySet()) updateRowListen(id);
    }

    private void updateRowListen(String id) {
        Button lb = rowListen.get(id);
        Catalog.Voice v = byId.get(id);
        RowState s = state.get(id);
        if (lb == null) {
            // A voice that has no published sample gets its Listen button the moment it is installed,
            // in the same place as the others, without leaving the screen.
            if (v == null || !SamplePlayer.canPlay(this, v)) return;
            TextView name = rowName.get(id);
            if (name == null || !(name.getParent() instanceof android.view.ViewGroup)) return;
            lb = small(getString(R.string.listen));
            lb.setOnClickListener(x -> listenClick(v));
            ((android.view.ViewGroup) name.getParent()).addView(lb);
            rowListen.put(id, lb);
        }
        lb.setText(SamplePlayer.isBusy(id) ? R.string.stop : R.string.listen);
        lb.setEnabled(v != null && (v.sample != null || (s != null && s.installed)));
        lb.setContentDescription(lb.getText() + ", " + (v == null ? "" : v.name));
    }

    private void listenClick(final Catalog.Voice v) {
        SamplePlayer.toggle(getApplicationContext(), v, sampleHost);
    }

    private void openVoice(final Catalog.Voice v) {
        startActivity(new android.content.Intent(this, VoiceActivity.class).putExtra(VoiceActivity.EXTRA_ID, v.id));
    }

    private void rowClick(final Catalog.Voice v) {
        boolean[] c = CANCEL.get(ModelStore.groupKey(v.id));
        if (c != null) { synchronized(c) { c[0] = true; } return; }
        if (ModelStore.sharedPack(v.id)) {
            String lang=ModelStore.packName(this,v.id),engine=ModelStore.engineName(v.id);
            if(ModelStore.removedSharedVoice(this,v.id)){
                try{ModelStore.restoreSharedVoice(this,v.id);focusVoice=v.id;setContentView(build());say(getString(R.string.restored_voice,v.name));}
                catch(java.io.IOException e){say(getString(R.string.restore_voice_failed));}
                return;
            }
            if (ModelStore.installed(this,v.id)) {
                if(ModelStore.individualSharedVoice(this,v.id)){
                    String name=Prefs.displayName(p,v);
                    new android.app.AlertDialog.Builder(this).setTitle(getString(R.string.delete)+": "+name)
                        .setMessage(getString(R.string.delete_shared_voice_confirm,name)).setNegativeButton(R.string.cancel,null)
                        .setPositiveButton(R.string.delete,(d,w)->{
                            try{
                                if(SamplePlayer.isBusy(v.id))SamplePlayer.stop();
                                ModelStore.delete(this,v.id);saveFields();
                                android.content.SharedPreferences.Editor e=p.edit();Prefs.clearVoiceChoice(p,e,v.id);e.apply();
                                focusVoice=v.id;setContentView(build());say(getString(R.string.deleted_named,name));
                            }catch(IllegalStateException e){say(getString(R.string.delete_voice_failed));}
                        }).show();return;
                }
                new android.app.AlertDialog.Builder(this).setTitle(R.string.tiny_remove)
                    .setMessage(getString(R.string.tiny_remove_msg,engine,lang))
                    .setNegativeButton(R.string.cancel,null)
                    .setPositiveButton(R.string.delete,(d,w)->{
                        try{ModelStore.delete(this,v.id);saveFields();focusVoice=v.id;setContentView(build());say(getString(R.string.tiny_removed,engine,lang));}
                        catch(IllegalStateException e){say(getString(R.string.tiny_remove_failed));}
                    }).show();
            } else {
                new android.app.AlertDialog.Builder(this).setTitle(R.string.tiny_download)
                    .setMessage(getString(Phonon.nonCommercial(v.id)?R.string.pack_download_nc:R.string.tiny_download_msg,engine,lang,v.mb))
                    .setNegativeButton(R.string.cancel,null)
                    .setPositiveButton(R.string.download,(d,w)->download(v)).show();
            }
            return;
        }
        if (ModelStore.installed(this, v.id)) {
            if (ModelStore.updateAvailable(this,v)) {
                download(v); // user-requested publisher update or verification of an older install
                return;
            }
        }
        if (ModelStore.installed(this, v.id)) {
            ModelStore.delete(this, v.id);
            saveFields();
            focusVoice = v.id;
            setContentView(build());
            say(getString(R.string.deleted_named, v.name));
            return;
        }
        download(v);
    }

    private void download(final Catalog.Voice v) {
        final boolean[] cancel = {false};
        final String group=ModelStore.groupKey(v.id);
        if (CANCEL.putIfAbsent(group,cancel)!=null)return;
        PROG.put(group, getString(R.string.starting));
        LAST_PCT.put(group, -1);
        updateGroup(v.id);
        postMsg(getString(R.string.dl_started, v.name));
        final Context app = getApplicationContext();
        new Thread(() -> {
            String result = null;
            try {
                ModelStore.install(app, v, (phase, done, total) -> {
                    String s;
                    if (phase.equals("download")) {
                        s = app.getString(R.string.downloading) + " " + (done / 1048576) + (total > 0 ? "/" + (total / 1048576) : "") + " MB";
                        if (total > 0) s += " (" + (done * 100 / total) + "%)";
                    } else s = app.getString(R.string.unpacking);
                    PROG.put(group, s);
                    post(v.id, false);
                    if (phase.equals("download") && total > 0) {
                        int bucket = (int) (done * 100 / total) / 25;
                        Integer last = LAST_PCT.get(group);
                        if (last == null || bucket > last) {
                            LAST_PCT.put(group, bucket);
                            if (bucket > 0 && bucket < 4) postMsg(v.name + ": " + (bucket * 25) + "%");
                        }
                    } else if (!phase.equals("download")) {
                        Integer last = LAST_PCT.get(group);
                        if (last == null || last != 99) { LAST_PCT.put(group, 99); postMsg(app.getString(R.string.unpacking) + " " + v.name); }
                    }
                }, cancel);
            } catch (Throwable t) {
                result = cancel[0] ? app.getString(R.string.cancelled) : (app.getString(R.string.dl_failed) + ": " + t.getMessage());
            }
            CANCEL.remove(group);
            PROG.remove(group);
            LAST_PCT.remove(group);
            final String res = result;
            focusVoice = v.id;
            // Recompute just this group's state on this thread, then update those rows in place instead of
            // rebuilding the whole section (a rebuild of Fasih or Phonon was what made the screen crawl).
            final ProviderActivity a = cur;
            if (a != null) a.refreshStatesNow(group);
            post(v.id, false);
            postMsg(res != null ? res : app.getString(R.string.dl_done, v.name));
        }).start();
    }

    private void updateGroup(String id) {
        String group = rowGroup.containsKey(id) ? rowGroup.get(id) : ModelStore.groupKey(id);
        boolean phonon = Phonon.id(id);
        for (String row : rowBtn.keySet())
            if (group.equals(rowGroup.get(row)) || (phonon && Phonon.id(row))) updateRow(row);
    }

    private static void post(final String id, final boolean rebuild) {
        final ProviderActivity a = cur;
        if (a == null) return;
        a.runOnUiThread(() -> {
            if (cur != a) return;
            if (rebuild) { a.saveFields(); a.setContentView(a.build()); return; }
            a.updateGroup(id);
            if (id != null && id.equals(focusVoice)) {
                focusVoice = null;
                Button b = a.rowBtn.get(id);
                if (b != null) focusA11yOn(a, b);
            }
        });
    }

    private static void focusA11yOn(final Base page, final android.view.View v) {
        if (v == null) return;
        v.post(() -> {
            v.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED);
            v.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
        });
    }

    private static void postMsg(final String s) {
        final ProviderActivity a = cur;
        if (a == null) return;
        a.runOnUiThread(() -> { if (a.status != null) a.flashSay(a.status, s); });
    }

    @Override
    protected void onPause() { super.onPause(); saveFields(); SamplePlayer.stop(); }
}
