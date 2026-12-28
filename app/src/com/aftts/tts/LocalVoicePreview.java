package com.aftts.tts;

import android.app.Activity;
import android.content.Context;
import android.media.MediaPlayer;
import java.io.*;

/** A compact offline sample controlled by the voice row. One request token per tap. */
final class LocalVoicePreview {
    interface Update {void changed();void message(int r);}
    private final Activity activity;
    private final Update ui;
    private MediaPlayer player;
    private File sample;
    private volatile Object token;
    private String active;
    LocalVoicePreview(Activity activity,Update ui){this.activity=activity;this.ui=ui;}
    boolean active(String id){return id.equals(active);}
    void stop(){
        token=null;active=null;TinyVoca.cancelStopped();
        if(player!=null){player.release();player=null;}
        if(sample!=null){sample.delete();sample=null;}
        ui.changed();
    }
    void toggle(Catalog.Voice v){
        if(active(v.id)){stop();ui.message(R.string.sample_stopped);return;}
        stop();final Object next=new Object();token=next;active=v.id;ui.changed();ui.message(R.string.sample_loading);
        final Context c=activity.getApplicationContext();
        new Thread(()->{
            File temp=null;
            try{
                ByteArrayOutputStream pcm=new ByteArrayOutputStream();int[] rate={24000};
                String text=v.lang.equals("ar")?"السَّلَامُ عَلَيْكُمْ، هَذَا مِثَالٌ عَلَى صَوْتِي.":"Hello. This is a sample of my voice.";
                Offline.speak(c,v.id,0,1f,text,new Offline.Sink(){
                    public void start(int r){rate[0]=r;}
                    public void write(byte[] b,int o,int n){if(pcm.size()+n>4*1024*1024)throw new IllegalStateException("Preview too large");pcm.write(b,o,n);}
                    public boolean stopped(){return token!=next;}
                });
                if(token!=next)return;if(pcm.size()==0)throw new IOException("No preview audio");
                temp=File.createTempFile("voice-preview-",".wav",c.getCacheDir());SamplePlayer.writeWav(temp,pcm.toByteArray(),rate[0]);
                File result=temp;activity.runOnUiThread(()->play(next,result));
            }catch(Throwable e){if(temp!=null)temp.delete();activity.runOnUiThread(()->{if(token==next){stop();ui.message(R.string.voice_preview_failed);}});}
        },"voice-library-preview").start();
    }
    private void play(Object next,File f){
        if(token!=next||activity.isFinishing()||activity.isDestroyed()){f.delete();return;}
        try{
            sample=f;player=new MediaPlayer();player.setDataSource(f.getAbsolutePath());
            player.setOnCompletionListener(p->{if(token==next){stop();ui.message(R.string.sample_stopped);}});
            player.setOnErrorListener((p,w,e)->{if(token==next){stop();ui.message(R.string.voice_preview_failed);}return true;});
            player.setOnPreparedListener(p->{if(token==next){p.start();ui.message(R.string.playing);}});player.prepareAsync();
        }catch(Exception e){stop();ui.message(R.string.voice_preview_failed);}
    }
}
