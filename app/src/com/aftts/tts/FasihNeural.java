package com.aftts.tts;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.pbt.fasih.NeuralEngine;

/**
 * Fasih 1.2 neural voices (Khaled, and the four Mixer TTS voices) through Fasih's own neural engine.
 * Files come from the publisher's repository and are pinned by SHA-256; nothing is installed until asked for.
 */
final class FasihNeural {
    static final String ID="fneural-";
    static final int RATE=22050;
    private static final String RAW="https://raw.githubusercontent.com/PlanetBlindTech/Fasih-Android/main/";
    private static final String DIR="fasih-neural";
    private static final Object LOCK=new Object();
    private static final int MAX_TEXT=4000;
    private static NeuralEngine engine;
    private static String loaded;

    /** One installable file: where it comes from, how big, and the digest it must have. */
    private static final class Asset {
        final String name,url,sha;
        final long bytes;
        Asset(String name,String url,long bytes,String sha){this.name=name;this.url=url;this.bytes=bytes;this.sha=sha;}
    }

    /** A voice package: one file, its speakers, and whether it may be used commercially. */
    private static final class Pack {
        final String id,title,ar,language;
        final Asset file;
        final String[] speakers;
        final boolean nonCommercial;
        Pack(String id,String title,String ar,String language,Asset file,String[] speakers,boolean nonCommercial){
            this.id=id;this.title=title;this.ar=ar;this.language=language;this.file=file;
            this.speakers=speakers;this.nonCommercial=nonCommercial;
        }
    }

    private static final Asset VOCODER=new Asset("Vocos22.fnv",
            RAW+"voices/Neural/Vocos22/Vocos22.fnv",20773636,"ee68f00d5caee03a5d90a4be913aa68a461f6985e990cc1fb54ab3770216adf9");

    private static final Pack[] PACKS={
        new Pack("khaled","Khaled","خالد","ar",
            new Asset("Khaled.fnv",RAW+"voices/Arabic/Neural/Khaled/Khaled.fnv",6019392,
                "6ebd47116d02f0156e09359a7580d1d528de7f9e532820db912806c8834ca587"),
            new String[]{"Khaled"},false),
        new Pack("mixer","Mixer TTS","أصوات Mixer","ar",
            new Asset("Mixer-TTS.fnv",RAW+"voices/Arabic/Neural/Mixer-TTS/Mixer-TTS.fnv",5443712,
                "73f2ef5e85e14ae2ff167866de133f9a06046deec504e10fcf6136ba6c02d13c"),
            new String[]{"Nawwar","Qais","Ruqayya","Zaynab"},true)
    };

    private FasihNeural(){}

    static boolean id(String voiceId){return voiceId!=null&&voiceId.startsWith(ID);}
    static String voiceId(String packId,int speaker){return ID+packId+"-"+speaker;}
    static Pack pack(String packId){for(Pack p:PACKS)if(p.id.equals(packId))return p;return null;}
    static Pack[] packs(){return PACKS.clone();}
    static String packOf(String voiceId){
        if(!id(voiceId))return null;
        String rest=voiceId.substring(ID.length());
        int dash=rest.lastIndexOf('-');
        return dash<=0?null:rest.substring(0,dash);
    }
    static int speakerOf(String voiceId){
        if(!id(voiceId))return -1;
        String rest=voiceId.substring(ID.length());
        int dash=rest.lastIndexOf('-');
        try{return dash<=0?-1:Integer.parseInt(rest.substring(dash+1));}catch(NumberFormatException e){return -1;}
    }
    static String name(Context c,String voiceId){
        Pack p=pack(packOf(voiceId));int s=speakerOf(voiceId);
        if(p==null||s<0||s>=p.speakers.length)return "Fasih";
        boolean ar=Locale.getDefault().getLanguage().equals("ar");
        return ar?p.ar+" · "+p.speakers[s]:p.title+" · "+p.speakers[s];
    }
    static boolean nonCommercial(String voiceId){
        Pack p=pack(packOf(voiceId));return p!=null&&p.nonCommercial;
    }

    /** Both files are needed: the voice and the shared vocoder. */
    private static File dir(Context c,String packId){return new File(new File(c.getFilesDir(),DIR),packId);}
    private static File file(Context c,String packId,Asset a){return new File(dir(c,packId),a.name);}

    static boolean installed(Context c,String packId){
        Pack p=pack(packId);
        return p!=null&&file(c,packId,p.file).isFile()&&file(c,packId,VOCODER).isFile();
    }

    static long installedBytes(Context c,String packId){
        Pack p=pack(packId);
        return p==null?0:(file(c,packId,p.file).length()+file(c,packId,VOCODER).length());
    }

    /** Downloads what is missing, verifies the digest, and only then moves it into place. */
    static void install(Context c,String packId)throws IOException{
        Pack p=pack(packId);
        if(p==null)throw new IOException("Unknown Fasih neural package");
        File d=dir(c,packId);
        if(!d.isDirectory()&&!d.mkdirs())throw new IOException("Could not create the voice folder");
        for(Asset a:new Asset[]{p.file,VOCODER}){
            File target=file(c,packId,a);
            if(target.isFile()&&target.length()==a.bytes&&a.sha.equalsIgnoreCase(sha256(target)))continue;
            download(a,new File(d,a.name+".part"),target);
        }
    }

    private static void download(Asset a,File part,File target)throws IOException{
        if(part.isFile()&&!part.delete())throw new IOException("Could not clear an earlier download");
        HttpURLConnection http=null;
        try{
            URL url=new URL(a.url);
            if(!"https".equals(url.getProtocol()))throw new IOException("Fasih files must come over HTTPS");
            http=(HttpURLConnection)url.openConnection();
            http.setConnectTimeout(15000);http.setReadTimeout(30000);http.setInstanceFollowRedirects(true);
            http.setRequestProperty("User-Agent","AFTTS");
            if(http.getResponseCode()!=200)throw new IOException("Download failed: "+http.getResponseCode());
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            long total=0;
            try(InputStream in=http.getInputStream();FileOutputStream out=new FileOutputStream(part)){
                byte[] b=new byte[64*1024];int n;
                while((n=in.read(b))!=-1){
                    total+=n;
                    if(total>a.bytes+1024)throw new IOException("Downloaded file is larger than published");
                    digest.update(b,0,n);out.write(b,0,n);
                }
                out.getFD().sync();
            }
            if(total!=a.bytes||!hex(digest.digest()).equalsIgnoreCase(a.sha))throw new IOException("Downloaded file does not match the published digest");
            if(!part.renameTo(target))throw new IOException("Could not save the voice file");
        }catch(IOException e){
            if(part.isFile())part.delete();
            throw e;
        }catch(Exception e){
            if(part.isFile())part.delete();
            throw new IOException("Could not download the voice: "+e.getMessage());
        }finally{
            if(http!=null)http.disconnect();
        }
    }

    static void remove(Context c,String packId){
        Pack p=pack(packId);
        if(p==null)return;
        synchronized(LOCK){
            if(packId.equals(loaded))close();
            File d=dir(c,packId);
            File[] files=d.listFiles();
            if(files!=null)for(File f:files)if(!f.delete())f.deleteOnExit();
            d.delete();
        }
    }

    private static void open(Context c,String packId)throws IOException{
        if(packId.equals(loaded)&&engine!=null)return;
        close();
        Pack p=pack(packId);
        if(p==null)throw new IOException("Unknown Fasih neural package");
        NeuralEngine e;
        try{
            e=new NeuralEngine(file(c,packId,p.file).getAbsolutePath(),file(c,packId,VOCODER).getAbsolutePath());
        }catch(LinkageError x){
            throw new IOException("This phone cannot run the Fasih neural engine");
        }
        engine=e;loaded=packId;
    }

    private static void close(){
        if(engine!=null){try{engine.close();}catch(LinkageError ignored){}}
        engine=null;loaded=null;
    }

    static void stop(){
        NeuralEngine e=engine;
        if(e!=null){try{e.cancel();}catch(LinkageError ignored){}}
    }

    /** A sink the native side can push 16-bit PCM into. */
    private static final class Out implements NeuralEngine.Sink {
        final Offline.Sink sink;
        Out(Offline.Sink sink){this.sink=sink;}
        @SuppressWarnings("unused")
        public boolean sound(short[] pcm){
            if(pcm==null||pcm.length==0)return !sink.stopped();
            byte[] bytes=new byte[pcm.length*2];
            for(int i=0;i<pcm.length;i++){
                bytes[i*2]=(byte)(pcm[i]&0xff);
                bytes[i*2+1]=(byte)((pcm[i]>>8)&0xff);
            }
            sink.write(bytes,0,bytes.length);
            return !sink.stopped();
        }
    }

    static void speak(Context c,String voiceId,float speed,String text,Offline.Sink sink)throws TtsException{
        Pack p=pack(packOf(voiceId));
        int speaker=speakerOf(voiceId);
        if(p==null||speaker<0||speaker>=p.speakers.length||!installed(c,p.id))throw new TtsException(TtsException.NO_VOICE,"Fasih neural voice is not installed");
        synchronized(LOCK){
            if(sink.stopped())return;
            try{
                open(c,p.id);
                float rate=Float.isFinite(speed)?Math.min(3f,Math.max(.5f,speed)):1f;
                boolean started=false;
                for(String part:chunks(text)){
                    if(sink.stopped())return;
                    if(!started){sink.start(RATE);started=true;}
                    int status=engine.speak(part,speaker,rate,1f,0f,0f,RATE,0,new Out(sink));
                    if(sink.stopped())return;
                    if(status==-10)throw new IOException("Playback stopped unexpectedly");
                    if(status!=0)throw new IOException("The engine returned status "+status);
                }
            }catch(IOException e){
                throw new TtsException(TtsException.SERVER,"Fasih neural: "+e.getMessage());
            }catch(LinkageError e){
                throw new TtsException(TtsException.SERVER,"Fasih neural engine is unavailable");
            }
        }
    }

    static String group(String voiceId){return ID+packOf(voiceId);}

    static String packName(Context c,String voiceId){
        Pack p=pack(packOf(voiceId));
        return p==null?"Fasih neural":p.title;
    }

    static void delete(Context c,String packId){remove(c,packId);}

    private static volatile boolean rows;

    /** Adds the five Arabic voices to the catalog once. Nothing is downloaded until the listener asks. */
    static synchronized void catalog(Context c){
        if(rows)return;
        rows=true;
        List<Catalog.Voice> out=new ArrayList<>();
        for(Pack p:PACKS){
            long total=p.file.bytes+VOCODER.bytes;
            for(int i=0;i<p.speakers.length;i++){
                Catalog.Voice v=new Catalog.Voice();
                v.id=voiceId(p.id,i);v.type=Catalog.FNEURAL;v.lang=p.language;
                v.engine="Fasih neural (MixerTTS + Vocos)";
                v.engineName=p.speakers[i];
                v.speakers=p.speakers.length;
                v.mb=(int)Math.round(total/1_000_000d);
                v.downloadBytes=total;
                v.version="1.2";
                v.name=p.title+" · "+p.speakers[i]+" (Fasih neural)";
                v.license=p.nonCommercial
                    ? "Non-commercial use only: the Mixer TTS model is CC BY-NC 4.0 and the synthetic training voices are under CPML; the engine is GPL-3.0."
                    : "Voice by Riad Assoum (Fasih). Engine GPL-3.0-or-later; Vocos vocoder Apache-2.0.";
                v.note=(p.nonCommercial?"Non-commercial only. ":"")+
                    "Neural voice from Fasih 1.2, downloaded from the publisher on request and shared with the Vocos vocoder. Works offline once downloaded.";
                out.add(v);
            }
        }
        Catalog.ALL.addAll(out);
    }

    private static List<String> chunks(String text){
        List<String> parts=new ArrayList<>();
        String t=text==null?"":text;
        int from=0;
        while(from<t.length()){
            int end=Math.min(t.length(),from+MAX_TEXT);
            if(end<t.length()){
                int best=end;
                for(int i=end-1;i>from+MAX_TEXT/2;i--){
                    char ch=t.charAt(i);
                    if(".?!؟؛،\n".indexOf(ch)>=0){best=i+1;break;}
                }
                if(best==end)for(int i=end-1;i>from+MAX_TEXT/2;i--)if(Character.isWhitespace(t.charAt(i))){best=i+1;break;}
                end=best;
                if(Character.isHighSurrogate(t.charAt(end-1)))end--;
            }
            String part=t.substring(from,end).trim();
            if(!part.isEmpty())parts.add(part);
            from=end;
        }
        return parts;
    }

    private static String sha256(File f)throws IOException{
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            try(InputStream in=new FileInputStream(f)){
                byte[] b=new byte[64*1024];int n;
                while((n=in.read(b))!=-1)digest.update(b,0,n);
            }
            return hex(digest.digest());
        }catch(IOException e){throw e;}
        catch(Exception e){throw new IOException("Could not read the voice file");}
    }

    private static String hex(byte[] bytes){
        StringBuilder s=new StringBuilder(bytes.length*2);
        for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&0xff));
        return s.toString();
    }
}
