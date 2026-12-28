package com.aftts.tts;

import android.content.Context;
import android.os.Build;
import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** Phonon models and catalogue voices, installed only on request from Gradium and the Arabic pack publisher. */
final class Phonon {
    private static final String PREFIX="phonon-";
    private static final int RATE=24000, MAX_CHARS=500;
    private static final Object SYNTH=new Object();
    private static final Map<String,Pack> BASES=new java.util.concurrent.ConcurrentHashMap<>();
    private static String lastRemote;
    private static final Map<String,Row> VOICES=new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile boolean known, LIB;
    private static long handle;
    private static Pack current;
    private static long stamp;
    private static final class Asset {
        String name,url;
        long bytes;
        byte[] sha;
    }
    private static final class Pack {
        String lang;
        final List<Asset> assets=new ArrayList<>();
        Asset archive;
        long networkBytes;
    }
    private static final class Row {
        Catalog.Voice voice;
        Pack pack;
        String lang;
        Asset addition;
    }
    interface Frame { boolean accept(byte[] pcm,int count); }
    private static native long openNative(byte[] path,byte[] language);
    private static native boolean renderNative(long handle,byte[] text,byte[] voice,byte[] language,Frame sink);
    private static native void closeNative(long handle);
    static boolean id(String id){return id!=null&&id.startsWith(PREFIX);}
    static boolean available(){return Build.VERSION.SDK_INT>=31 && TinyVoca.available();}
    static String group(String id){Row r=VOICES.get(id);return r==null||r.addition!=null?id:PREFIX+r.pack.lang;}
    static String packName(Context c,String id){Row r=VOICES.get(id);return r==null?"Phonon":r.addition==null?Catalog.langName(c,r.pack.lang):r.voice.name;}
    static boolean nonCommercial(String id){Row r=VOICES.get(id);return r!=null&&r.pack.lang.equals("ar");}
    private static int count(Pack p){return p.lang.equals("ar")?6:42;}
    private static String text(Context c,String key)throws IOException {
        try(InputStream in=c.getAssets().open("fasih/phonon/"+key);ByteArrayOutputStream buf=new ByteArrayOutputStream()){
            byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(buf.size()+n>96*1024)throw new IOException("Invalid Phonon catalog size");buf.write(b,0,n);}
            return new String(buf.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    private static Asset read(JSONObject j,String local)throws Exception{
        Asset f=new Asset();f.name=local;f.url=j.optString("url");f.bytes=j.getLong("size");String sha=j.getString("sha");
        if(!local.matches("(?:voices/)?[A-Za-z0-9][A-Za-z0-9 ._-]{0,110}")||local.contains("..")||f.bytes<1||f.bytes>140_000_000||!sha.matches("[a-f0-9]{64}"))throw new IOException("Invalid Phonon file manifest");
        if(!f.url.isEmpty()&&!origin(new URL(f.url)))throw new IOException("Unexpected Phonon source");
        f.sha=new byte[32];for(int i=0;i<32;i++)f.sha[i]=(byte)Integer.parseInt(sha.substring(i*2,i*2+2),16);return f;
    }
    static synchronized void catalog(Context c){
        if(known||!available())return;
        try{
            JSONObject j=new JSONObject(text(c,"packs.json"));Map<String,Pack> states=new HashMap<>();
            List<Catalog.Voice> visible=new ArrayList<>();Map<String,Row> all=new HashMap<>();
            for(String l:new String[]{"ar","en"}){
                Pack p=new Pack();p.lang=l;states.put(l,p);
                if(l.equals("ar"))p.archive=read(j.getJSONObject("arZip"),"phonon-ar.zip");
                JSONArray files=j.getJSONArray(l+"Files");Set<String> names=new HashSet<>();
                for(int i=0;i<files.length();i++){
                    JSONObject f=files.getJSONObject(i);Asset a=read(f,f.getString("name"));
                    if(!names.add(a.name))throw new IOException("Duplicate Phonon file");p.assets.add(a);
                }
                if(!names.containsAll(Arrays.asList("config.json","model.safetensors","tokenizer.json","default-voice.safetensors")))throw new IOException("Phonon model catalog incomplete");
            }
            // The publisher may add voices at any time: accept any sane number and check each voice below,
            // so one new voice adds a row instead of making the whole section disappear.
            JSONArray voices=j.getJSONArray("voices");if(voices.length()<1||voices.length()>512)throw new IOException("Invalid Phonon voice catalog");
            for(int i=0;i<voices.length();i++){
                JSONObject v=voices.getJSONObject(i);Pack p=states.get(v.getString("lang"));if(p==null)throw new IOException("Unknown Phonon language");
                String code=v.getString("id"),name=v.getString("name"),locale=v.getString("locale");
                if(!code.matches("[a-z0-9]{1,40}")||!name.matches("[A-Za-z][A-Za-z -]{0,50}")||!locale.matches("(?:en-(?:us|gb)|ar(?:-[a-z]{2})?|characters)"))throw new IOException("Invalid Phonon voice ID");
                if(locale.equals("characters"))locale="en-us";
                String file=v.getString("file");if(!file.equals("voices/"+name+".safetensors"))throw new IOException("Invalid Phonon voice file name");
                if(p.archive==null)p.assets.add(read(v,file));
                else if(p.assets.stream().noneMatch(a->a.name.equals(file)))throw new IOException("Phonon voice file missing");
                Catalog.Voice cv=new Catalog.Voice();cv.id=PREFIX+p.lang+"-"+code;cv.name="Phonon "+name;cv.lang=p.lang;cv.engineName=name;cv.engine="Gradium Phonon";
                cv.localeTag=locale;cv.type=Catalog.PHONON;cv.sample=FasihFeed.approved(v.getString("sample"));
                cv.license=p.archive==null?"Apache-2.0 (model and voice)":"Model: CC BY-NC 4.0. Voice: Apache-2.0. Non-commercial use only.";
                cv.note=p.archive==null?"One English pack, shared by 42 voices. Offline after installation.":"One Arabic pack, shared by six voices. Offline after installation. Non-commercial use only.";
                Row row=new Row();row.voice=cv;row.pack=p;row.lang=locale.equals("en-gb")?"en-gb":p.lang;
                if(all.put(cv.id,row)!=null)throw new IOException("Duplicate Phonon voice ID");visible.add(cv);
            }
            for(Pack p:states.values()){
                if(all.values().stream().filter(v->v.pack==p).count()<1)throw new IOException("Phonon voice count mismatch");
                p.networkBytes=p.archive==null?p.assets.stream().mapToLong(a->a.bytes).sum():p.archive.bytes;
                for(Row r:all.values())if(r.pack==p){r.voice.downloadBytes=p.networkBytes;r.voice.mb=(int)Math.round(p.networkBytes/1_000_000d);}
            }
            BASES.putAll(states);VOICES.putAll(all);Catalog.ALL.addAll(visible);known=true;
            File cache=new File(c.getFilesDir(),"phonon-catalog.json");
            if(cache.isFile())try(InputStream in=new android.util.AtomicFile(cache).openRead()){
                addDiscovered(new JSONArray(Catalog.readExternalMetadata(in,256*1024)));
            }
        }catch(Exception e){android.util.Log.w("AFTTS","Phonon catalog is unavailable",e);}
    }
    private static synchronized boolean addDiscovered(JSONArray rows)throws Exception{
        if(rows.length()>210)throw new IOException("Too many Phonon records");boolean changed=false;
        for(int i=0;i<rows.length();i++){
            JSONObject j=rows.getJSONObject(i);String language=j.optString("lang"),name=j.optString("name"),voiceId=j.optString("id"),tag=j.optString("locale");
            Pack p=BASES.get(language);if(p==null||!name.matches("[A-Za-z][A-Za-z -]{0,50}")||!voiceId.matches("[A-Za-z0-9_-]{12,32}")||!(tag.matches("en-(?:us|gb)|characters")&&language.equals("en")||tag.matches("ar(?:-[a-z]{2})?")&&language.equals("ar")))continue;
            String simple=name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
            if(VOICES.containsKey(PREFIX+language+"-"+simple))continue;
            String id=PREFIX+language+"-pub-"+voiceId;
            if(VOICES.containsKey(id))continue;
            String nativeName="AFD-"+voiceId;
            Asset a;try{a=read(j,"voices/"+nativeName+".safetensors");}catch(Exception e){continue;}
            if(a.bytes!=256136||!a.url.matches("https://huggingface\\.co/gradium/phonon-voices/resolve/[a-f0-9]{40}/voices/"+java.util.regex.Pattern.quote(voiceId)+"\\.safetensors"))continue;
            Row row=new Row();Catalog.Voice v=new Catalog.Voice();row.voice=v;row.pack=p;row.addition=a;
            row.lang=tag.equals("en-gb")?tag:language;
            v.id=id;v.name="Phonon "+name;v.lang=language;v.engineName=nativeName;v.engine="Gradium Phonon";v.type=Catalog.PHONON;
            v.localeTag=language.equals("ar")?tag:tag.equals("characters")?"en-US":tag;
            v.downloadBytes=p.networkBytes+a.bytes;v.mb=(int)Math.round(v.downloadBytes/1_000_000d);
            v.license=language.equals("ar")?"Model: CC BY-NC 4.0. Voice: Apache-2.0. Non-commercial use only.":"Apache-2.0 (model and voice)";
            v.note="Official publisher voice. The matching shared model is installed only when needed.";
            VOICES.put(v.id,row);Catalog.ALL.add(v);changed=true;
        }
        return changed;
    }
    static boolean refresh(Context c){
        if(!available())return false;catalog(c);
        try{
            String base="https://huggingface.co/";String repo="gradium/phonon-voices";
            JSONObject meta=new JSONObject(Catalog.externalMetadata(base+"api/models/"+repo+"?expand%5B%5D=sha&expand%5B%5D=cardData",32768));
            JSONObject card=meta.optJSONObject("cardData");String revision=meta.optString("sha");
            if(!repo.equals(meta.optString("id"))||card==null||!"apache-2.0".equals(card.optString("license"))||!revision.matches("[a-f0-9]{40}")||revision.equals(lastRemote))return false;
            JSONArray tree=new JSONArray(Catalog.externalMetadata(base+"api/models/"+repo+"/tree/"+revision+"/voices?limit=1000",384*1024));
            Map<String,JSONObject> weights=new HashMap<>();
            for(int i=0;i<tree.length();i++){
                JSONObject f=tree.getJSONObject(i),lfs=f.optJSONObject("lfs");String path=f.optString("path");
                if(f.optString("type").equals("file")&&path.matches("voices/[A-Za-z0-9_-]{12,32}\\.safetensors")&&lfs!=null&&lfs.optString("oid").matches("[a-f0-9]{64}")&&f.optLong("size")==256136L&&f.optLong("size")==lfs.optLong("size"))weights.put(path,lfs);
            }
            if(weights.isEmpty())return false;
            String listing=Catalog.externalMetadata(base+repo+"/raw/"+revision+"/voices.jsonl",384*1024);
            File file=new File(c.getFilesDir(),"phonon-catalog.json");LinkedHashMap<String,JSONObject> rows=new LinkedHashMap<>();
            if(file.isFile())try(InputStream in=new android.util.AtomicFile(file).openRead()){
                JSONArray prior=new JSONArray(Catalog.readExternalMetadata(in,256*1024));for(int i=0;i<prior.length();i++){JSONObject r=prior.getJSONObject(i);rows.put(r.getString("lang")+":"+r.getString("id"),r);}
            }catch(Exception ignored){}
            for(String line:listing.split("\\R"))if(!line.trim().isEmpty()){
                JSONObject j=new JSONObject(line);String lang=j.optString("language"),fileName=j.optString("filename"),id=j.optString("voice_id");
                JSONObject w=weights.get(fileName);
                if(w==null||!(lang.equals("en")||lang.equals("ar"))||!fileName.equals("voices/"+id+".safetensors"))continue;
                String name=j.optString("name");if(VOICES.containsKey(PREFIX+lang+"-"+name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","")))continue;
                JSONObject r=new JSONObject().put("id",id).put("name",name).put("lang",lang).put("locale",j.optString("locale"))
                    .put("url",base+repo+"/resolve/"+revision+"/"+fileName).put("sha",w.getString("oid")).put("size",w.getLong("size"));
                rows.putIfAbsent(lang+":"+id,r);
            }
            JSONArray keep=new JSONArray();for(JSONObject r:rows.values())keep.put(r);
            boolean changed=addDiscovered(keep);lastRemote=revision;
            if(changed)Catalog.writeExternalMetadata(file,keep.toString(),256*1024);
            return changed;
        }catch(Exception e){android.util.Log.w("AFTTS","Phonon publisher catalogue unavailable",e);return false;}
    }
    private static boolean https(URL u){return u.getProtocol().equals("https")&&u.getUserInfo()==null&&u.getRef()==null&&(u.getPort()==-1||u.getPort()==443);}
    private static boolean origin(URL u){
        if(!https(u))return false;
        String h=u.getHost(),p=u.getPath();
        return h.equals("huggingface.co")&&(p.startsWith("/gradium/phonon-31m-en/resolve/")||p.startsWith("/gradium/phonon-voices/resolve/"))
            ||h.equals("github.com")&&p.equals("/OnjLouis/phononNVDA/releases/download/language-packs-v1/phonon-ar.zip");
    }
    private static boolean redirect(URL u){
        if(!https(u))return false;String h=u.getHost();
        return origin(u)||TinyVoca.trustedModelHost(u)||h.equals("release-assets.githubusercontent.com")||h.equals("objects.githubusercontent.com");
    }
    private static File root(Context c){return new File(c.getFilesDir(),"phonon");}
    private static File model(Context c,Pack p){return new File(root(c),p.lang+"-v1");}
    private static File marker(Context c,Pack p){return new File(model(c,p),".ready");}
    private static String memberKey(Pack p){return "phonon-"+p.lang+"-v1";}
    static boolean importedPack(Context c,String id){Row r=VOICES.get(id);return r!=null&&r.addition==null&&ImportedPack.present(c,memberKey(r.pack));}
    static boolean removed(Context c,String id){Row r=VOICES.get(id);return r!=null&&r.addition==null&&marker(c,r.pack).isFile()&&ImportedPack.removed(c,memberKey(r.pack),id);}
    static void restore(Context c,String id)throws IOException{Row r=VOICES.get(id);if(r==null)throw new IOException("Voice not found");synchronized(r.pack){if(!removed(c,id))throw new IOException("Saved model unavailable");ImportedPack.restore(c,memberKey(r.pack),id);}}
    private static List<Catalog.Voice> members(Pack p){List<Catalog.Voice> out=new ArrayList<>();for(Row q:VOICES.values())if(q.pack==p&&q.addition==null)out.add(q.voice);return out;}
    static boolean installed(Context c,String id){Row r=VOICES.get(id);return r!=null&&marker(c,r.pack).isFile()&&(r.addition==null?!ImportedPack.removed(c,memberKey(r.pack),id):new File(model(c,r.pack),r.addition.name).length()==r.addition.bytes);}
    private static MessageDigest sha(){try{return MessageDigest.getInstance("SHA-256");}catch(Exception e){throw new AssertionError(e);}}
    private static boolean stopped(boolean[] c){synchronized(c){return c[0];}}
    private static void canceled(boolean[] c)throws IOException{if(stopped(c))throw new IOException("cancelled");}
    private static void files(File d)throws IOException{if(!d.isDirectory()&&!d.mkdirs())throw new IOException("Could not create Phonon model folder");}
    private static void remove(File me){File[] kids=me.listFiles();if(kids!=null)for(File k:kids)remove(k);me.delete();}
    private static void transfer(InputStream in,File f,Asset a,boolean[] c,ModelStore.Progress pr,long previous,long total)throws IOException{
        files(f.getParentFile());
        MessageDigest dig=sha();long done=0,last=0;byte[] b=new byte[65536];int n;
        try(FileOutputStream out=new FileOutputStream(f)){
            while((n=in.read(b))!=-1){canceled(c);done+=n;if(done>a.bytes)throw new IOException("Phonon file exceeded its published size");
                out.write(b,0,n);dig.update(b,0,n);long now=SystemClock.elapsedRealtime();
                if(pr!=null&&now-last>250){last=now;pr.on("download",previous+done,total);}
            }
            if(done!=a.bytes||!MessageDigest.isEqual(dig.digest(),a.sha))throw new IOException("Phonon integrity check failed: "+a.name);
            out.getFD().sync();
        }
        if(pr!=null)pr.on("download",previous+done,total);
    }
    private static void fetch(File dest,Asset a,boolean[] c,ModelStore.Progress pr,long previous,long total)throws IOException{
        URL url=new URL(a.url);if(!origin(url))throw new IOException("Invalid Phonon origin");
        for(int hop=0;hop<=6;hop++){
            canceled(c);if(!redirect(url))throw new IOException("Unexpected Phonon download host");
            HttpURLConnection http=(HttpURLConnection)url.openConnection();http.setInstanceFollowRedirects(false);
            http.setRequestProperty("Accept-Encoding","identity");http.setConnectTimeout(12000);http.setReadTimeout(12000);
            try{
                int code=http.getResponseCode();
                if(code==301||code==302||code==303||code==307||code==308){String location=http.getHeaderField("Location");if(location==null)throw new IOException("Empty Phonon redirect");url=new URL(url,location);continue;}
                if(code!=200)throw new IOException("Phonon download HTTP "+code);
                long size=http.getContentLengthLong();if(size>=0&&size!=a.bytes)throw new IOException("Phonon download length mismatch");
                try(InputStream in=http.getInputStream()){transfer(in,dest,a,c,pr,previous,total);}return;
            }finally{http.disconnect();}
        }
        throw new IOException("Too many Phonon redirects");
    }
    static void install(Context c,String id,ModelStore.Progress pr,boolean[] cancel)throws IOException{
        Row r=VOICES.get(id);if(r==null||!available())throw new IOException("Phonon needs ARM64 Android 12 or newer");
        if(r.addition==null)synchronized(r.pack){installPack(c,r.pack,id,pr,cancel,null,()->false);ImportedPack.restore(c,memberKey(r.pack),id);}
        else synchronized(r.pack){
            if(installed(c,id))return;
            long base=marker(c,r.pack).isFile()?0:r.pack.networkBytes;
            if(base>0)installPack(c,r.pack,id,(x,y,z)->pr.on(x,y,z>0?base+r.addition.bytes:z),cancel,null,()->false);
            File folder=new File(model(c,r.pack),"voices");files(folder);
            File target=new File(model(c,r.pack),r.addition.name),part=File.createTempFile("new-voice-", ".part",folder);
            try{fetch(part,r.addition,cancel,pr,base,base+r.addition.bytes);canceled(cancel);
                if(!part.renameTo(target))throw new IOException("Could not save Phonon speaker");
            }finally{part.delete();}
        }
    }
    static List<Catalog.Voice> importOne(Context c,File supplied,String hash,java.util.concurrent.atomic.AtomicBoolean stop)throws IOException{
        catalog(c);Row r=null;
        for(Row q:VOICES.values())if(q.pack.archive!=null&&q.pack.archive.bytes==supplied.length()&&stdHex(q.pack.archive.sha).equals(hash)){r=q;break;}
        if(r==null)return Collections.emptyList();
        synchronized(r.pack){
            if(stop.get())throw new VoiceImport.Problem(R.string.cancel);
            List<Catalog.Voice> out=members(r.pack);
            if(marker(c,r.pack).isFile()){
                List<Catalog.Voice> restored=ImportedPack.restoreAll(c,memberKey(r.pack),out);
                if(!restored.isEmpty())return restored;
                throw new VoiceImport.Problem(R.string.voice_import_duplicate);
            }
            ImportedPack.mark(c,memberKey(r.pack));
            installPack(c,r.pack,r.voice.id,(x,y,z)->{},new boolean[1],supplied, stop::get);
            ImportedPack.restoreAll(c,memberKey(r.pack),out);return out;
        }
    }
    private static String stdHex(byte[] bytes){StringBuilder s=new StringBuilder(bytes.length*2);for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
    private static void installPack(Context c,Pack p,String id,ModelStore.Progress pr,boolean[] cancel,File supplied,java.util.function.BooleanSupplier localStop)throws IOException{
        synchronized(p){
            canceled(cancel);if(marker(c,p).isFile())return;
            File parent=root(c);files(parent);File dst=model(c,p);File zip=null;
            File build=File.createTempFile(p.lang+"-", ".part",parent);
            if(!build.delete()||!build.mkdir())throw new IOException("Cannot stage the Phonon pack");
            try{
                if(p.archive==null){long done=0;for(Asset a:p.assets){fetch(new File(build,a.name),a,cancel,pr,done,p.networkBytes);done+=a.bytes;}}
                else{
                    if(supplied==null){zip=File.createTempFile("phonon-", ".zip.part",parent);fetch(zip,p.archive,cancel,pr,0,p.networkBytes);}
                    else zip=supplied;pr.on("unpack",0,-1);
                    Map<String,Asset> allowed=new HashMap<>();for(Asset a:p.assets)allowed.put(a.name,a);
                    try(ZipInputStream in=new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))){
                        ZipEntry e;while((e=in.getNextEntry())!=null){if(localStop.getAsBoolean())throw new VoiceImport.Problem(R.string.cancel);Asset a=allowed.remove(e.getName());if(a==null||e.isDirectory())throw new IOException("Unexpected Phonon archive member");
                            transfer(in,new File(build,a.name),a,cancel,null,0,0);in.closeEntry();}
                    }
                    if(!allowed.isEmpty())throw new IOException("Incomplete Phonon archive");
                }
                canceled(cancel);if(localStop.getAsBoolean())throw new VoiceImport.Problem(R.string.cancel);if(!new File(build,".ready").createNewFile())throw new IOException("Could not record Phonon model state");
                if(dst.exists())remove(dst);if(!build.renameTo(dst))throw new IOException("Could not save Phonon model");
            }finally{if(zip!=null&&supplied==null)zip.delete();remove(build);}
        }
    }
    static void delete(Context c,String id){
        Row r=VOICES.get(id);if(r==null)return;
        synchronized(r.pack){
        if(r.addition!=null){File f=new File(model(c,r.pack),r.addition.name);if(f.exists()&&!f.delete())throw new IllegalStateException("Could not remove Phonon voice");return;}
        if(importedPack(c,id)){ImportedPack.hide(c,memberKey(r.pack),id);return;}
        File dst=model(c,r.pack);if(!dst.exists())return;
        File retired=new File(root(c),r.pack.lang+"-removed-"+SystemClock.elapsedRealtime());
        if(!dst.renameTo(retired))throw new IllegalStateException("Could not remove Phonon voice pack");
        Thread t=new Thread(()->remove(retired),"remove-phonon-pack");t.setDaemon(true);t.start();
        }
    }
    private static byte[] z(String s){return (s.replace('\0',' ')+'\0').getBytes(StandardCharsets.UTF_8);}
    private static void open(Context c,Pack p)throws IOException{
        if(!LIB){
            try { android.system.Os.setenv("RAYON_NUM_THREADS","2",false); }catch(Exception ignored){}
            System.loadLibrary("afphonon_jni");LIB=true;
        }
        long now=marker(c,p).lastModified();if(now==0)throw new IOException("Phonon pack is not installed");
        if(handle!=0&&current==p&&stamp==now)return;
        if(handle!=0){closeNative(handle);handle=0;}
        current=null;
        File dir=model(c,p);
        for(Asset a:p.assets){File f=new File(dir,a.name);if(!f.isFile()||f.length()!=a.bytes)throw new IOException("Phonon pack is incomplete");}
        handle=openNative(z(dir.getAbsolutePath()),z(p.lang));
        if(handle==0)throw new IOException("Phonon could not load the verified model");
        current=p;stamp=now;
    }
    private static List<String> chunks(String text){
        List<String> parts=new ArrayList<>();for(int from=0;from<text.length();){
            int end=Math.min(text.length(),from+MAX_CHARS);
            if(end<text.length()){
                int best=end;for(int i=end-1;i>from+MAX_CHARS/2;i--)if(".?!؟؛،\n".indexOf(text.charAt(i))>=0){best=i+1;break;}
                if(best==end)for(int i=end-1;i>from+MAX_CHARS/2;i--)if(Character.isWhitespace(text.charAt(i))){best=i+1;break;}
                end=best;if(Character.isHighSurrogate(text.charAt(end-1)))end--;
            }
            String a=text.substring(from,end).trim();if(!a.isEmpty())parts.add(a);from=end;
        }
        return parts;
    }
    static void speak(Context c,Catalog.Voice v,float speed,String text,Offline.Sink sink)throws TtsException{
        Row r=VOICES.get(v.id);
        if(r==null||!installed(c,v.id))throw new TtsException(TtsException.NO_VOICE,"Phonon pack is not installed");
        synchronized(SYNTH){
            if(sink.stopped())return;
            try{
                open(c,r.pack);
                final float rate=Float.isFinite(speed)?Math.min(3f,Math.max(.5f,speed)):1f;
                final boolean scaled=Math.abs(rate-1f)>.03f;
                boolean started=false;
                for(String phrase:chunks(text)){
                    if(sink.stopped())return;
                    if(!started){sink.start(RATE);started=true;}
                    ByteArrayOutputStream buffered=scaled?new ByteArrayOutputStream():null;
                    boolean ok=renderNative(handle,z(phrase),z(v.engineName),z(r.lang),(pcm,n)->{
                        if(sink.stopped())return false;
                        if(buffered!=null)buffered.write(pcm,0,n);else sink.write(pcm,0,n);
                        return !sink.stopped();
                    });
                    if(sink.stopped())return;
                    if(!ok)throw new IOException("Phonon could not synthesize the selected voice");
                    if(buffered!=null){byte[] pcm=buffered.toByteArray();byte[] styled=Dsp.toBytes(Dsp.stretch(Dsp.toShorts(pcm,0,pcm.length),rate),1f);
                        for(int at=0;at<styled.length&&!sink.stopped();at+=4096)sink.write(styled,at,Math.min(4096,styled.length-at));}
                }
            }catch(Exception|LinkageError e){if(!sink.stopped())throw new TtsException(TtsException.SERVER,"Phonon: "+e.getMessage());}
        }
    }
}
