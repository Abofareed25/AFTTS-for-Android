package com.aftts.tts;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import java.util.concurrent.atomic.AtomicBoolean;
import android.os.Build;
import android.os.Bundle;
import android.widget.*;

/** Lists downloaded voices grouped by language (Arabic, English). Rename, set speaker number, delete. */
public class ManageVoicesActivity extends Base {
    private static final int PICK_VOICE_ZIP=4321;
    private AtomicBoolean importCancel;
    private Button importButton;
    private LocalVoicePreview preview;
    private final java.util.Map<String,Button> listens=new java.util.HashMap<>();
    private final java.util.Map<String,String> listenNames=new java.util.HashMap<>();
    private void updatePreview(){
        for(java.util.Map.Entry<String,Button> e:listens.entrySet()){
            Button b=e.getValue();b.setText(preview.active(e.getKey())?R.string.stop:R.string.listen);
            b.setContentDescription(b.getText()+", "+listenNames.get(e.getKey()));
        }
    }
    @Override protected void onPause(){super.onPause();if(preview!=null)preview.stop();}
    @Override protected void onDestroy(){if(importCancel!=null)importCancel.set(true);super.onDestroy();}
    private void pick(){
        try{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
            // Some providers label valid ZIPs as octet-stream; the selected file is verified before importing.
            startActivityForResult(i,PICK_VOICE_ZIP);
        }catch(android.content.ActivityNotFoundException e){say(getString(R.string.voice_import_failed));}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request!=PICK_VOICE_ZIP||result!=RESULT_OK||data==null||data.getData()==null||importCancel!=null)return;
        Uri uri=data.getData();AtomicBoolean stop=new AtomicBoolean();importCancel=stop;importButton.setEnabled(false);
        AlertDialog busy=new AlertDialog.Builder(this).setTitle(R.string.voice_import).setMessage(R.string.voice_import_busy)
            .setNegativeButton(R.string.cancel,(d,w)->stop.set(true)).setOnCancelListener(d->stop.set(true)).show();
        android.content.Context c=getApplicationContext();
        new Thread(()->{
            java.util.List<Catalog.Voice> voices=null;int error=0;String fallback=null;
            try{voices=VoiceImport.install(c,uri,stop);}catch(VoiceImport.Problem x){error=x.resource;fallback=x.catalogId;}catch(Exception x){error=R.string.voice_import_failed;}
            java.util.List<Catalog.Voice> out=voices;int why=error;String alternate=fallback;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                busy.dismiss();importCancel=null;importButton.setEnabled(true);
                if(out!=null){lastQuery="";focusId=out.get(0).id;setContentView(build());say(getString(R.string.voice_import_done,out.size()));}
                else if(!stop.get()){
                    AlertDialog.Builder notice=new AlertDialog.Builder(this).setTitle(R.string.voice_import).setMessage(why).setPositiveButton(android.R.string.ok,null);
                    if(alternate!=null){Catalog.Voice v=Catalog.find(alternate);if(v!=null)notice.setNeutralButton(R.string.voice_import_view_official,(d,w)->{
                        Intent i=new Intent(this,ProviderActivity.class);i.putExtra("provider",Catalog.providerOf(v));i.putExtra("voice",v.id);startActivity(i);
                    });}
                    notice.show();
                }
            });
        },"voice-zip-import").start();
    }
    @Override
    protected void onCatalogReady() {
        if (!builtWithCatalog && !isFinishing()) setContentView(build());
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        preview=new LocalVoicePreview(this,new LocalVoicePreview.Update(){public void changed(){updatePreview();}public void message(int r){say(getString(r));}});
        setContentView(build());
    }

    private android.view.View focusTarget;
    private String focusId;

    private String lastQuery = "";

    private volatile int fillGen;

    /** The installed-voice scan reads the disk for every voice, so it runs off the UI thread. */
    private void fill(final LinearLayout ll, final String query) {
        final int gen = ++fillGen;
        final String t = query.trim().toLowerCase(java.util.Locale.ROOT);
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            java.util.List<Catalog.Voice> found = new java.util.ArrayList<>();
            for (Catalog.Voice v : Catalog.stableSnapshot()) {
                if (!ModelStore.installed(app, v.id)) continue;
                if (!t.isEmpty() && !(Prefs.displayName(p, v).toLowerCase(java.util.Locale.ROOT).contains(t)
                        || (v.name != null && v.name.toLowerCase(java.util.Locale.ROOT).contains(t))
                        || Catalog.providerOf(v).toLowerCase(java.util.Locale.ROOT).contains(t))) continue;
                found.add(v);
            }
            final java.util.List<Catalog.Voice> inst = found;
            runOnUiThread(() -> { if (gen == fillGen && !isFinishing()) render(ll, inst); });
        }, "installed-voices").start();
    }

    private void render(LinearLayout ll, java.util.List<Catalog.Voice> inst) {
        ll.removeAllViews();listens.clear();listenNames.clear();
        boolean any = false;
        for (String lang : Catalog.langOrder(this, inst)) {
            boolean header = false;
            for (Catalog.Voice v : inst) {
                if (!v.lang.equals(lang)) continue;
                if (!header) { ll.addView(section(Catalog.langName(this, lang))); header = true; }
                any = true;
                addRow(ll, v);
            }
        }
        if (!any) ll.addView(text(getString(R.string.manage_none), 16, 16));
    }

    private boolean builtWithCatalog;

    private android.view.View build() {
        builtWithCatalog = Catalog.warmed();
        focusTarget = null;
        ScrollView[] sv = new ScrollView[1];
        LinearLayout ll = page(sv);
        addBack(ll);
        TextView head = heading(getString(R.string.manage_voices));
        ll.addView(head);
        importButton=button(getString(R.string.voice_import));target48(importButton);importButton.setEnabled(importCancel==null);importButton.setOnClickListener(x->pick());ll.addView(importButton);
        focusTarget = head;
        final boolean ar = java.util.Locale.getDefault().getLanguage().equals("ar");
        final String lbl = ar ? "بحث في الأصوات المثبتة" : "Search installed voices";
        final EditText q = field(lastQuery, false);
        q.setHint(lbl);
        q.setContentDescription(lbl);
        ll.addView(q);
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        ll.addView(box);
        fill(box, lastQuery);
        q.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) { }
            public void onTextChanged(CharSequence a, int b, int c, int d) { }
            public void afterTextChanged(android.text.Editable e) { lastQuery = e.toString(); fill(box, lastQuery); }
        });
        focusA11y(focusTarget);
        return sv[0];
    }

    private void addRow(LinearLayout ll, final Catalog.Voice v) {
        final String shown = Prefs.displayName(p, v);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(0, 4, 0, 4);

        Button nameBtn = new Button(this, null, android.R.attr.borderlessButtonStyle);
        nameBtn.setText(shown + " - ~" + v.mb + " MB");
        nameBtn.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16);
        nameBtn.setAllCaps(false);
        nameBtn.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
        target48(nameBtn);
        nameBtn.setTag(v.id);
        nameBtn.setContentDescription(shown + ", ~" + v.mb + " MB, " + Catalog.providerOf(v) + ", " + v.engine);
        if (v.id.equals(focusId)) focusTarget = nameBtn;
        nameBtn.setOnClickListener(x -> openVoice(v));

        Button listen = null;
        if (v.sample != null && !Prefs.sampleBroken(p, v.id)) {
            // Listen only where the voice publishes a sample that plays; nothing else gets the button
            listen = smallButton(getString(R.string.listen));
            listen.setOnClickListener(x -> preview.toggle(v));
            listens.put(v.id, listen);
            listenNames.put(v.id, shown);
        }

        boolean whole = ModelStore.removablePack(this, v.id);
        String remove = getString(whole ? R.string.tiny_remove : R.string.delete);
        Button del = smallButton(remove);
        del.setOnClickListener(x -> confirmDelete(v, whole, shown));

        LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        wide.setMarginEnd(dp(4));
        row.addView(nameBtn, wide);
        if (listen != null) row.addView(listen);
        row.addView(del);
        ll.addView(row);
        updatePreview();
    }

    private Button smallButton(String s) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(s);
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        b.setAllCaps(false);
        target48(b);
        b.setMinimumWidth(dp(48));
        b.setMaxWidth(dp(104));
        b.setPadding(dp(2), 0, dp(2), 0);
        return b;
    }

    private void openVoice(Catalog.Voice v) {
        startActivity(new Intent(this, VoiceActivity.class).putExtra(VoiceActivity.EXTRA_ID, v.id));
    }

    private void confirmDelete(final Catalog.Voice v, final boolean whole, final String shown) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.delete) + ": " + shown)
                .setMessage(whole ? getString(R.string.tiny_remove_msg, ModelStore.engineName(v.id), ModelStore.packName(this, v.id))
                        : getString(ModelStore.individualSharedVoice(this, v.id) ? R.string.delete_shared_voice_confirm : R.string.delete_confirm, shown))
                .setPositiveButton(R.string.delete, (d, w) -> {
                    if (preview.active(v.id)) preview.stop();
                    try { ModelStore.delete(this, v.id); } catch (IllegalStateException e) { say(getString(whole ? R.string.tiny_remove_failed : R.string.delete_voice_failed)); return; }
                    android.content.SharedPreferences.Editor e = p.edit();
                    Prefs.clearVoiceChoice(p, e, v.id);
                    e.apply();
                    focusId = null;
                    setContentView(build());
                    say(whole ? getString(R.string.tiny_removed, ModelStore.engineName(v.id), ModelStore.packName(this, v.id)) : getString(R.string.deleted_named, shown));
                })
                .setNegativeButton(R.string.cancel, null).show();
    }
}
