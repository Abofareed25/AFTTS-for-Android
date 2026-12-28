package com.aftts.tts;

import android.content.Context;
import android.os.Build;
import com.aftts.tts.tinyvoca.TinyVocaPhones;
import com.aftts.tts.tinyvoca.TinyVocaSession;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.json.*;

/** Offline Tiny-voca 2.1 (MSA) / Tiny-voca (US English). Packs are pinned and installed only on request. */
final class TinyVoca {
    private static final String ASSET="fasih/tinyvoca/";
    private static final String ID="tinyvoca-";
    private static final int MAX_TEXT=8000;
    private static final Object SPEECH=new Object();
    private static final Map<String,Variant> variants=new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String,Pack> packs=new java.util.concurrent.ConcurrentHashMap<>();
    private static TinyVocaPhones phones;
    private static com.aftts.tts.tinyvoca.TinyVocaDialects dialects;
    private static boolean loaded;
    private static volatile Active active;
    private static final class Active {
        final TinyVocaSession engine; final Offline.Sink out;
        Active(TinyVocaSession engine,Offline.Sink out){this.engine=engine;this.out=out;}
    }
    private static TinyVocaSession cached;
    private static Pack cachedPack;
    private static long cachedStamp;
    private static final class Pack {
        String key,lang,url,sha,dialect,title;
        boolean bilingual, dynamic;
        byte[] digest, localDigest;
        int[][] transform;
        long bytes;
        int speakers;
        final List<String> vocab=new ArrayList<>();
    }
    private static final class Variant {Pack pack;int speaker;String code,name;}
    static boolean id(String id){return id!=null&&id.startsWith(ID);}
    static String group(String id){Variant v=variants.get(id);return v==null?id:ID+v.pack.key;}
    static boolean available(){
        // Existing AF TTS ONNX JNI and eSpeak binaries are ARM64 only. On a 32-bit process,
        // do not offer either pack, even if the hardware supports a 64-bit OS.
        return android.os.Process.is64Bit()&&Arrays.asList(Build.SUPPORTED_64_BIT_ABIS).contains("arm64-v8a")&&
            !Arrays.asList(Build.SUPPORTED_64_BIT_ABIS).contains("x86_64");
    }
    private static String asset(Context c,String name) throws IOException {
        try (InputStream in=c.getAssets().open(ASSET+name); ByteArrayOutputStream bytes=new ByteArrayOutputStream()) {
            byte[] b=new byte[4096];int n;
            while((n=in.read(b))!=-1){if(bytes.size()+n>64*1024)throw new IOException("Tiny-voca metadata too large");bytes.write(b,0,n);}
            return new String(bytes.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    static synchronized void catalog(Context c){
        if(loaded||!available())return;
        try{
            TinyVocaPhones frontend=new TinyVocaPhones(new JSONObject(asset(c,"msarules.json")));
            phones=frontend;
            append(c,new JSONArray(asset(c,"packs.json")),false);loaded=true;
            File cache=new File(c.getFilesDir(),"tinyvoca-catalog.json");
            if(cache.isFile())try(InputStream in=new android.util.AtomicFile(cache).openRead()){
                append(c,new JSONObject(Catalog.readExternalMetadata(in,256*1024)).getJSONArray("models"),true);
            }
        }catch(Exception e){android.util.Log.w("AFTTS","Tiny-voca catalog unavailable",e);}
    }
    private static synchronized boolean append(Context c,JSONArray a,boolean dynamic)throws Exception{
            if(a.length()<1||a.length()>128)throw new IOException("Invalid Tiny-voca catalog");
            List<Catalog.Voice> rows=new ArrayList<>();Map<String,Variant> vs=new HashMap<>();Map<String,Pack> ps=new HashMap<>();
            for(int i=0;i<a.length();i++){
              try {
                JSONObject r=a.getJSONObject(i);Pack p=new Pack();p.key=r.getString("key");p.lang=r.getString("language");p.dynamic=dynamic;
                if(packs.containsKey(p.key)||!(p.lang.equals("ar")||p.lang.equals("en")))continue;
                if(!p.key.matches("[a-z][a-z0-9]{0,19}")||!(p.lang.equals("ar")||p.lang.equals("en")))throw new IOException("Invalid Tiny-voca language");
                p.dialect=r.optString("dialect");p.title=r.getString("title");
                if(!p.dialect.isEmpty()&&(!p.lang.equals("ar")||!Arrays.asList("apc","ars","arz").contains(p.dialect)))throw new IOException("Unknown Arabic dialect");
                String repo=r.getString("repo"),rev=r.getString("revision");
                String modelFile=r.getString("file");
                if(dynamic&&!repo.matches("(?i)(?:oddadmix|n4ze3m|abdullah|kadzaki|Messam174|mlntcandy|CoreEpoch|batteryphil)/tiny[-_]?voca[A-Za-z0-9_.-]*"))continue;
                if(p.title.length()>120||p.title.matches("(?s).*[\\p{Cc}\\p{Cf}].*"))throw new IOException("Invalid pack title");
                if(!repo.matches("[A-Za-z0-9_-]{1,64}/[A-Za-z0-9_.-]{1,96}")||!rev.matches("[a-f0-9]{40}")||!r.getString("license").equals("apache-2.0")||!modelFile.matches("(?:onnx/)?[A-Za-z0-9_-]{1,100}\\.onnx"))throw new IOException("Invalid Tiny-voca publisher");
                p.url="https://huggingface.co/"+repo+"/resolve/"+rev+"/"+modelFile;
                p.bytes=r.getLong("size");p.sha=r.getString("sha256");
                if(p.bytes<1_000_000||p.bytes>36_000_000||!p.sha.matches("[a-f0-9]{64}"))throw new IOException("Invalid Tiny-voca model metadata");
                p.digest=new byte[32];for(int j=0;j<32;j++)p.digest[j]=(byte)Integer.parseInt(p.sha.substring(j*2,j*2+2),16);
                p.localDigest=p.digest;
                if(p.key.equals("ar21prime")){
                    JSONObject patch=new JSONObject(asset(c,"ar21prime-adapter.json"));
                    if(!patch.getString("input").equals(p.sha)||patch.getLong("length")!=p.bytes)throw new IOException("Mismatched Prime adapter");
                    String output=patch.getString("output");if(!output.matches("[a-f0-9]{64}"))throw new IOException("Invalid Prime adapter digest");
                    p.localDigest=new byte[32];for(int j=0;j<32;j++)p.localDigest[j]=(byte)Integer.parseInt(output.substring(j*2,j*2+2),16);
                    JSONArray ranges=patch.getJSONArray("ranges");if(ranges.length()<1||ranges.length()>1200)throw new IOException("Invalid Prime adapter range count");
                    p.transform=new int[ranges.length()][3];int prior=0;
                    for(int j=0;j<ranges.length();j++){
                        JSONArray q=ranges.getJSONArray(j);int start=q.getInt(0),n=q.getInt(1),xor=q.getInt(2);
                        if(start<prior||n<1||n>100_000||(long)start+n>p.bytes||xor<1||xor>255||(n>1&&xor!=128))throw new IOException("Invalid Prime adapter range");
                        p.transform[j]=new int[]{start,n,xor};prior=start+n;
                    }
                }
                JSONArray sy=r.getJSONArray("symbols");if(sy.length()<8||sy.length()>1024)throw new IOException("Invalid Tiny-voca vocabulary size");
                for(int j=0;j<sy.length();j++){String sym=sy.getString(j);if(sym.isEmpty()||sym.length()>48)throw new IOException("Invalid symbol");p.vocab.add(sym);}
                if(!p.vocab.containsAll(Arrays.asList("<bos>","<eos>","<sp>")))throw new IOException("Incomplete vocabulary");
                p.bilingual=p.lang.equals("ar")&&p.vocab.containsAll(Arrays.asList("ɹ","æ","ɪ","p"));
                List<Catalog.Voice> packRows=new ArrayList<>();Map<String,Variant> packVariants=new HashMap<>();
                JSONArray vv=r.getJSONArray("voices");p.speakers=vv.length();Set<Integer> speakers=new HashSet<>();
                if(p.speakers<1||p.speakers>32)throw new IOException("Invalid Tiny-voca speaker count");
                for(int j=0;j<vv.length();j++){
                    JSONObject s=vv.getJSONObject(j);Variant v=new Variant();v.pack=p;v.speaker=s.getInt("n");v.code=s.getString("id");
                    if(v.speaker<0||v.speaker>=p.speakers||!speakers.add(v.speaker)||!v.code.matches("[A-Za-z0-9_]{1,24}"))throw new IOException("Invalid Tiny-voca voice");
                    Catalog.Voice row=new Catalog.Voice();row.id=ID+p.key+"-"+v.code.toLowerCase(Locale.ROOT);row.type=Catalog.TINYVOCA;
                    row.lang=p.lang;row.engine="Tiny-voca";row.engineName=v.code;row.downloadBytes=p.bytes;row.mb=(int)Math.round(p.bytes/1_000_000d);
                    row.name="Tiny-voca "+p.title+" "+v.code+" ("+s.optString("style", "voice")+", "+(s.optString("gender").equals("F")?"female":"male")+")";
                    row.bilingual=p.bilingual;
                    row.license="Apache-2.0 ("+repo+")";
                    row.note=p.transform==null?"Shared model pack for this voice set. Works offline after download.":"Publisher INT8 model, adapted on-device without changing its numerical weights. Works offline after download.";
                    v.name=row.name;if(packVariants.put(row.id,v)!=null)throw new IOException("Duplicate Tiny-voca voice");packRows.add(row);
                }
                if(ps.containsKey(p.key))throw new IOException("Duplicate Tiny-voca pack");
                ps.put(p.key,p);vs.putAll(packVariants);rows.addAll(packRows);
              }catch(Exception e){if(!dynamic)throw e;android.util.Log.w("AFTTS","Skipping unsupported Tiny-voca metadata",e);}
            }
            variants.putAll(vs);packs.putAll(ps);Catalog.ALL.addAll(rows);return !rows.isEmpty();
    }
    static boolean refresh(Context c){
        if(!available())return false;
        catalog(c);
        try{
            String raw=Catalog.externalMetadata("https://raw.githubusercontent.com/riadassoum/Fasih/main/addon_src/synthDrivers/fasih/tinyvoca_catalog.json",256*1024);
            File cache=new File(c.getFilesDir(),"tinyvoca-catalog.json");
            boolean changed=append(c,new JSONObject(raw).getJSONArray("models"),true);
            if(changed){
                // Keep previously discovered rows available offline when the publisher later removes a model.
                JSONArray keep=new JSONArray();LinkedHashMap<String,JSONObject> byKey=new LinkedHashMap<>();
                if(cache.isFile())try(InputStream in=new android.util.AtomicFile(cache).openRead()){
                    JSONArray prior=new JSONObject(Catalog.readExternalMetadata(in,256*1024)).getJSONArray("models");
                    for(int i=0;i<prior.length();i++){JSONObject r=prior.getJSONObject(i);byKey.put(r.getString("key"),r);}
                }catch(Exception ignored){}
                JSONArray fresh=new JSONObject(raw).getJSONArray("models");
                for(int i=0;i<fresh.length();i++){JSONObject r=fresh.getJSONObject(i);Pack p=packs.get(r.optString("key"));if(p!=null&&p.dynamic&&p.sha.equals(r.optString("sha256")))byKey.putIfAbsent(p.key,r);}
                for(JSONObject r:byKey.values())keep.put(r);
                Catalog.writeExternalMetadata(cache,new JSONObject().put("models",keep).toString(),256*1024);
            }
            return changed;
        }catch(Exception e){return false;}
    }
    private static File dir(Context c){return new File(c.getFilesDir(),"tinyvoca");}
    private static File file(Context c,Pack p){return new File(dir(c),p.key+"-"+p.sha.substring(0,16)+(p.transform!=null?"-u8":"")+".onnx");}
    private static String memberKey(Pack p){return "tiny-"+p.key+"-"+p.sha.substring(0,16);}
    static boolean importedPack(Context c,String id){Variant v=variants.get(id);return v!=null&&ImportedPack.present(c,memberKey(v.pack));}
    static boolean removed(Context c,String id){Variant v=variants.get(id);return v!=null&&ImportedPack.removed(c,memberKey(v.pack),id)&&file(c,v.pack).isFile()&&file(c,v.pack).length()==v.pack.bytes;}
    static void restore(Context c,String id)throws IOException{Variant v=variants.get(id);if(v==null)throw new IOException("Voice not found");synchronized(v.pack){if(!removed(c,id))throw new IOException("Saved model unavailable");ImportedPack.restore(c,memberKey(v.pack),id);}}
    private static List<Catalog.Voice> members(Pack p){List<Catalog.Voice> out=new ArrayList<>();for(Catalog.Voice v:Catalog.ALL)if(group(v.id).equals(ID+p.key))out.add(v);return out;}
    static boolean installed(Context c,String id){Variant v=variants.get(id);if(v==null)return false;File f=file(c,v.pack);return f.isFile()&&f.length()==v.pack.bytes&&!ImportedPack.removed(c,memberKey(v.pack),id);}
    static boolean englishInstalled(Context c){for(Pack p:packs.values())if(p.lang.equals("en")||p.bilingual){File f=file(c,p);if(f.isFile()&&f.length()==p.bytes)for(Map.Entry<String,Variant> e:variants.entrySet())if(e.getValue().pack==p&&installed(c,e.getKey()))return true;}return false;}
    static String langName(Context c,String id){Variant v=variants.get(id);return v==null?"Tiny-voca":v.pack.title;}
    private static MessageDigest sha(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}}
    private static boolean canceled(boolean[] cancel){synchronized(cancel){return cancel[0];}}
    private static void checkCancel(boolean[] cancel)throws IOException{if(canceled(cancel))throw new IOException("cancelled");}
    private static void verify(File f,Pack p)throws IOException {
        if(f.length()!=p.bytes)throw new IOException("Tiny-voca model has the wrong size");
        MessageDigest dig=sha();try(InputStream in=new FileInputStream(f)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)dig.update(b,0,n);}
        if(!MessageDigest.isEqual(dig.digest(),p.localDigest))throw new IOException("Tiny-voca model checksum mismatch");
    }
    static boolean trustedModelHost(URL url){
        String h=url.getHost().toLowerCase(Locale.ROOT);
        if(!url.getProtocol().equals("https")||url.getUserInfo()!=null||url.getRef()!=null||(url.getPort()!=-1&&url.getPort()!=443))return false;
        return h.equals("huggingface.co")||h.equals("us.aws.cdn.hf.co")||h.equals("cas-bridge.xethub.hf.co")||h.equals("cdn-lfs.huggingface.co")||h.equals("cdn-lfs-us-1.huggingface.co");
    }
    private static void fetch(Pack p,File tmp,ModelStore.Progress prog,boolean[] cancel)throws IOException {
        URL url=new URL(p.url);
        for(int hop=0;hop<=6;hop++){
            checkCancel(cancel);
            if(!trustedModelHost(url))throw new IOException("Unexpected Tiny-voca download host");
            HttpURLConnection conn=(HttpURLConnection)url.openConnection();
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(10000);conn.setReadTimeout(12000);conn.setRequestProperty("Accept-Encoding","identity");
            try {
                int status=conn.getResponseCode();
                if(status==301||status==302||status==303||status==307||status==308){String dest=conn.getHeaderField("Location");if(dest==null)throw new IOException("Tiny-voca download redirect missing destination"); url=new URL(url,dest);continue;}
                if(status!=200)throw new IOException("Tiny-voca download HTTP "+status);
                long size=conn.getContentLengthLong();if(size>=0&&size!=p.bytes)throw new IOException("Tiny-voca model has the wrong size");
                MessageDigest digest=sha();long done=0,last=0;
                try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
                    byte[] b=new byte[65536];int n;
                    while((n=in.read(b))!=-1){checkCancel(cancel);done+=n;if(done>p.bytes)throw new IOException("Tiny-voca response exceeded its published size");
                        out.write(b,0,n);digest.update(b,0,n);long now=android.os.SystemClock.elapsedRealtime();if(now-last>250){last=now;prog.on("download",done,p.bytes);}}
                    if(done!=p.bytes||!MessageDigest.isEqual(digest.digest(),p.digest))throw new IOException("Tiny-voca download failed its integrity check");
                    out.getFD().sync();
                }
                prog.on("download",p.bytes,p.bytes);return;
            }finally{conn.disconnect();}
        }
        throw new IOException("Too many Tiny-voca download redirects");
    }
    static void install(Context c,String id,ModelStore.Progress prog,boolean[] cancel)throws IOException {
        Variant v=variants.get(id);if(v==null||!available())throw new IOException("Tiny-voca needs an ARM64 Android process");
        Pack p=v.pack;
        synchronized(p){
            checkCancel(cancel);File target=file(c,p);
            if(target.isFile()){boolean valid=false;try{verify(target,p);valid=true;}catch(IOException e){/* keep it until a verified replacement arrives */}if(valid){checkCancel(cancel);ImportedPack.restore(c,memberKey(p),id);return;}}
            File root=dir(c);if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Cannot create Tiny-voca storage");
            File tmp=File.createTempFile(p.key+"-", ".part",root);
            try{
                fetch(p,tmp,prog,cancel);checkCancel(cancel);
                adapt(tmp,p,cancel,prog);
                if(p.dynamic)try(TinyVocaSession ok=new TinyVocaSession(tmp,p.vocab.size(),p.speakers)){}catch(Exception e){throw new IOException("This model needs a different runtime",e);}
                if(p.lang.equals("en")||p.bilingual){prog.on("unpack",0,-1);Espeak.prepareTinyVoca(c);}
                checkCancel(cancel);
                if(!tmp.renameTo(target))throw new IOException("Could not save Tiny-voca model");
                ImportedPack.restore(c,memberKey(p),id);
            }finally{tmp.delete();}
        }
    }
    private static void adapt(File tmp,Pack p,boolean[] cancel,ModelStore.Progress prog)throws IOException{
                if(p.transform!=null){
                    prog.on("unpack",0,-1);
                    try(RandomAccessFile raf=new RandomAccessFile(tmp,"rw")){
                        for(int[] r:p.transform){
                            checkCancel(cancel);byte[] bytes=new byte[r[1]];raf.seek(r[0]);raf.readFully(bytes);
                            for(int q=0;q<bytes.length;q++)bytes[q]^=(byte)r[2];
                            raf.seek(r[0]);raf.write(bytes);
                        }
                        raf.getFD().sync();
                    }
                    verify(tmp,p);
                }
    }
    static List<Catalog.Voice> importOne(Context c,File supplied,String sourceSha,java.util.concurrent.atomic.AtomicBoolean stop)throws IOException{
        catalog(c);Pack p=null;
        for(Pack q:packs.values())if(q.bytes==supplied.length()&&q.sha.equals(sourceSha)){p=q;break;}
        if(p==null)return Collections.emptyList();
        synchronized(p){
            if(stop.get())throw new VoiceImport.Problem(R.string.cancel);
            File home=dir(c),target=file(c,p);
            if(target.isFile()){
                verify(target,p);if(stop.get())throw new VoiceImport.Problem(R.string.cancel);
                List<Catalog.Voice> restored=ImportedPack.restoreAll(c,memberKey(p),members(p));
                if(!restored.isEmpty())return restored;
                throw new VoiceImport.Problem(R.string.voice_import_duplicate);
            }
            if(!home.isDirectory()&&!home.mkdirs())throw new IOException("Cannot create Tiny-voca storage");
            File temp=File.createTempFile(p.key+"-", ".part",home);
            try{
                try(InputStream in=new FileInputStream(supplied);FileOutputStream out=new FileOutputStream(temp)){
                    int n;long done=0;byte[] buf=new byte[65536];MessageDigest sha=sha();
                    while((n=in.read(buf))!=-1){if(stop.get())throw new VoiceImport.Problem(R.string.cancel);
                        done+=n;if(done>p.bytes)throw new IOException("Model too large");sha.update(buf,0,n);out.write(buf,0,n);}
                    if(done!=p.bytes||!MessageDigest.isEqual(p.digest,sha.digest()))throw new IOException("Model changed during import");
                    out.getFD().sync();
                }
                adapt(temp,p,new boolean[1],(a,b,d)->{});
                if(p.dynamic)try(TinyVocaSession ok=new TinyVocaSession(temp,p.vocab.size(),p.speakers)){}catch(Exception e){throw new IOException("This model needs a different runtime",e);}
                if(p.lang.equals("en")||p.bilingual)Espeak.prepareTinyVoca(c);
                if(stop.get())throw new VoiceImport.Problem(R.string.cancel);
                ImportedPack.mark(c,memberKey(p));
                if(!temp.renameTo(target))throw new IOException("Could not install Tiny-voca pack");
                List<Catalog.Voice> out=members(p);ImportedPack.restoreAll(c,memberKey(p),out);return out;
            }finally{temp.delete();}
        }
    }
    static void delete(Context c,String id){
        Variant v=variants.get(id);if(v==null)return;
        synchronized(v.pack){
            if(importedPack(c,id)){ImportedPack.hide(c,memberKey(v.pack),id);return;}
            File f=file(c,v.pack);
            if(f.exists()&&!f.delete())throw new IllegalStateException("Could not remove Tiny-voca pack");
        }
        // The runtime closes this session on the next synthesis, without blocking the UI on inference.
    }
    private static TinyVocaSession session(Context c,Pack p)throws Exception{
        File f=file(c,p);long stamp=f.lastModified();
        if(stamp==0||f.length()!=p.bytes)throw new IOException("Tiny-voca pack is not installed");
        if(cached!=null&&cachedPack==p&&cachedStamp==stamp)return cached;
        if(cached!=null){TinyVocaSession old=cached;cached=null;cachedPack=null;old.close();}
        verify(f,p);
        cached=new TinyVocaSession(f,p.vocab.size(),p.speakers);cachedPack=p;cachedStamp=stamp;return cached;
    }
    static void cancelStopped(){Active a=active;if(a!=null&&a.out.stopped())a.engine.stop();}
    static void speak(Context c,Catalog.Voice voice,float speed,String text,Offline.Sink out)throws TtsException {
        Variant v=variants.get(voice.id);
        if(v==null||!installed(c,voice.id))throw new TtsException(TtsException.NO_VOICE,"Tiny-voca pack is not installed");
        if(text.length()>MAX_TEXT)throw new TtsException(TtsException.SERVER,"Tiny-voca text exceeds the input limit");
        synchronized(SPEECH){
            try{
                if(out.stopped())return;
                java.util.function.Function<String,String> espeak=s->{
                    if(out.stopped())return "";
                    try{return Espeak.tinyVocaIpa(c,s);}catch(IOException e){throw new IllegalStateException(e.getMessage(),e);}
                };
                List<TinyVocaPhones.Segment> chunks;
                if(v.pack.lang.equals("en"))chunks=phones.english(text,v.pack.vocab,espeak);
                else if(v.pack.dialect.isEmpty())chunks=phones.arabic(Diacritizer.prepareArabic(c,text),v.pack.vocab,v.pack.bilingual?espeak:null,null,null);
                else {
                    if(dialects==null)dialects=new com.aftts.tts.tinyvoca.TinyVocaDialects(phones,n->c.getAssets().open(ASSET+n));
                    chunks=phones.arabic(text,v.pack.vocab,v.pack.bilingual?espeak:null,dialects,v.pack.dialect);
                }
                if(chunks.isEmpty()||out.stopped())return;
                TinyVocaSession engine=session(c,v.pack);active=new Active(engine,out);
                try{
                    final boolean[] started={false};
                    TinyVocaSession.Sink sink=new TinyVocaSession.Sink(){
                        public boolean stopped(){return out.stopped();}
                        public void start(int r){if(!started[0]){started[0]=true;out.start(r);}}
                        public boolean write(byte[] b,int n){if(out.stopped())return false;out.write(b,0,n);return !out.stopped();}
                    };
                    for(TinyVocaPhones.Segment segment:chunks){if(out.stopped())break;engine.synthesize(segment.ids,segment.stress,v.speaker,speed,sink);}
                }finally{active=null;}
            }catch(Exception|LinkageError e){
                if(!out.stopped())throw new TtsException(TtsException.SERVER,"Tiny-voca: "+e.getMessage());
            }
        }
    }
}
