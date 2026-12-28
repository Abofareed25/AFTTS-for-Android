package com.aftts.tts;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.*;

/** Document-picker import of voice data only. Keep every staging directory outside engine search paths. */
final class VoiceImport {
    static final long ZIP_LIMIT=512L<<20, EXTRACT_LIMIT=768L<<20, FILE_LIMIT=384L<<20;
    private static final long UNITS_LIMIT=240L<<20;
    private static final int MAX_FILES=12000, MAX_VOICES=48;
    private static final String PREFIX="fasih-local-";
    static final class Problem extends IOException {
        final int resource;
        final String catalogId;
        Problem(int resource){this(resource,null);}
        Problem(int resource,String catalogId){this.resource=resource;this.catalogId=catalogId;}
    }
    private static final class Candidate {
        String name,engineLang;
        long bytes;
        final Map<String,ZipEntry> data=new TreeMap<>();
    }
    private VoiceImport(){}
    static boolean imported(String id){return id!=null&&id.matches("fasih-local-[0-9a-f]{24}-[0-9a-f]{16}");}
    static File root(Context c){return new File(Rhvoice.dataDir(c),"imported");}
    static void remove(Context c,String id){
        synchronized(ModelStore.class){
            File f=dir(c,id);
            if(f.exists()){
                File retired=new File(root(c),".deleted-"+UUID.randomUUID());
                if(!f.renameTo(retired))throw new IllegalStateException("Could not delete imported voice");
                Thread cleanup=new Thread(()->rm(retired),"delete-imported-voice");cleanup.setDaemon(true);cleanup.start();
            }
            f.getParentFile().delete();Catalog.Voice v=Catalog.find(id);if(v!=null)Catalog.ALL.remove(v);Rhvoice.invalidate();
        }
    }
    static File dir(Context c,String id){String batch=id.substring(PREFIX.length(),PREFIX.length()+24);return new File(new File(root(c),batch),id);}
    private static File[] children(File d){File[] rows=d.listFiles();return rows==null?new File[0]:rows;}
    static void forInstalled(Context c,java.util.function.Consumer<File> fn){
        for(File batch:children(root(c)))if(batch.getName().matches("[0-9a-f]{24}")&&batch.isDirectory())
            for(File f:children(batch))if(imported(f.getName())&&f.getName().startsWith(PREFIX+batch.getName()+"-")&&new File(f,".ok").isFile()&&new File(f,"voice.info").isFile())fn.accept(f);
    }
    static synchronized void load(Context c){forInstalled(c,f->{try{if(Catalog.find(f.getName())==null)Catalog.ALL.add(row(f));}catch(IOException ignored){}});}
    private static Catalog.Voice row(File f)throws IOException{
        Map<String,String> p; try(InputStream in=new FileInputStream(new File(f,"voice.info"))){p=info(in);}
        String language=p.get("language"),name=p.get("name");if(!allowedLanguage(language)||!goodName(name))throw new Problem(R.string.voice_import_format);
        Catalog.Voice v=new Catalog.Voice();v.id=f.getName();v.name=name;v.engineName=name;v.lang=language.startsWith("Arabic")?"ar":"en";
        v.type=Catalog.RHVOICE;v.engine="RHVoice (Fasih)";v.license="Local voice file. Use according to its publisher's terms.";v.note="";
        v.localeTag=language.equals("EnglishGB")?"en-GB":v.lang.equals("ar")?"ar":"en-US";
        v.bilingual=language.equals("ArabicEnglish");v.requiresLanguage=language;
        v.downloadBytes=length(f);v.mb=Math.max(1,(int)Math.round(v.downloadBytes/1_000_000d));return v;
    }
    private static long length(File f){if(f.isFile())return f.length();long n=0;for(File x:children(f))n+=length(x);return n;}
    private static void rm(File f){for(File x:children(f))rm(x);f.delete();}
    private static void check(AtomicBoolean cancel)throws IOException{if(cancel.get())throw new Problem(R.string.cancel);}
    private static MessageDigest digest(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}}
    private static String hash(byte[] b,int n){StringBuilder s=new StringBuilder(n);for(int i=0;i<n/2;i++)s.append(String.format(Locale.ROOT,"%02x",b[i]&255));return s.toString();}
    private static boolean allowedLanguage(String s){return "Arabic".equals(s)||"Arabic_fasih".equals(s)||"ArabicEnglish".equals(s)||"English".equals(s)||"EnglishGB".equals(s);}
    private static boolean goodName(String s){return s!=null&&s.length()>0&&s.length()<=96&&!s.matches("(?s).*[\\p{Cntrl}\\p{Cf}/\\\\,:].*")&&s.codePoints().anyMatch(Character::isLetterOrDigit);}
    private static String norm(String s){return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
    private static Map<String,String> info(InputStream in)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[1024];int n;
        while((n=in.read(buf))!=-1){if(b.size()+n>16*1024)throw new Problem(R.string.voice_import_unsafe);b.write(buf,0,n);}
        String t=new String(b.toByteArray(),StandardCharsets.UTF_8);if(t.startsWith("\uFEFF"))t=t.substring(1);
        if(t.indexOf('\ufffd')>=0||t.indexOf(0)>=0)throw new Problem(R.string.voice_import_format);
        Map<String,String> m=new HashMap<>();
        for(String line:t.split("\\r?\\n")){
            String s=line.trim();if(s.isEmpty()||s.startsWith("#")||s.startsWith(";"))continue;
            int eq=s.indexOf('=');if(eq<1)throw new Problem(R.string.voice_import_format);
            String k=s.substring(0,eq).trim().toLowerCase(Locale.ROOT),v=s.substring(eq+1).trim();
            if(!k.matches("[a-z0-9_-]{1,40}")||v.length()>200||m.put(k,v)!=null)throw new Problem(R.string.voice_import_format);
        }
        return m;
    }
    private static void writeInfo(File f,Map<String,String> meta,Candidate c)throws IOException{
        // Do not pass arbitrary config keys, path values or scripts from a ZIP into the native engine.
        StringBuilder b=new StringBuilder("name="+c.name+"\nlanguage="+c.engineLang+"\n");
        String g=meta.get("gender");if("male".equals(g)||"female".equals(g))b.append("gender=").append(g).append('\n');
        for(String k:new String[]{"format","revision","sample_rate"}){String v=meta.get(k);if(v!=null&&v.matches("[0-9]{1,9}"))b.append(k).append('=').append(v).append('\n');}
        try(FileOutputStream os=new FileOutputStream(f)){os.write(b.toString().getBytes(StandardCharsets.UTF_8));os.getFD().sync();}
    }
    private static boolean blocked(String name){return name.matches("(?i).*\\.(?:so(?:\\.[0-9.]+)?|dex|jar|apk|apks|xapk|class|exe|dll|dylib|sh|cmd|bat|ps1|js|py|pt|pth|pkl|pickle|msi|scr|wasm|ipa|rb|php|lua)$");}
    private static String safeEntry(ZipEntry e)throws IOException{
        String n=e.getName();if(e.isDirectory()&&n.endsWith("/"))n=n.substring(0,n.length()-1);
        if(n.isEmpty()||n.length()>380||n.indexOf('\\')>=0||n.indexOf(':')>=0||n.matches("(?s).*[\\p{Cc}\\p{Cf}].*"))throw new Problem(R.string.voice_import_unsafe);
        String[] parts=n.split("/",-1);if(parts.length>12)throw new Problem(R.string.voice_import_unsafe);
        for(String p:parts)if(p.isEmpty()||p.length()>120||p.equals(".")||p.equals("..")||p.endsWith(" ")||p.endsWith("."))throw new Problem(R.string.voice_import_unsafe);
        if(blocked(n))throw new Problem(R.string.voice_import_unsafe);
        return n;
    }
    private static Map<String,ZipEntry> inspect(ZipFile zip,AtomicBoolean stop)throws IOException{
        Map<String,ZipEntry> files=new TreeMap<>();Set<String> all=new HashSet<>(),dirs=new HashSet<>();long n=0;Enumeration<? extends ZipEntry> es=zip.entries();
        while(es.hasMoreElements()){
            check(stop);ZipEntry e=es.nextElement();String p=safeEntry(e);String k=Normalizer.normalize(p,Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
            if(!all.add(k)||all.size()>MAX_FILES)throw new Problem(R.string.voice_import_unsafe);
            if(e.isDirectory()){dirs.add(k);continue;}
            if(e.getSize()<0||e.getSize()>FILE_LIMIT||(n+=e.getSize())>EXTRACT_LIMIT||e.getCompressedSize()<0)throw new Problem(R.string.voice_import_unsafe);
            if(e.getSize()>32L*1024*1024&&e.getSize()/Math.max(e.getCompressedSize(),1)>500)throw new Problem(R.string.voice_import_unsafe);
            files.put(p,e);
        }
        for(String name:files.keySet()){
            String k=Normalizer.normalize(name,Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
            while(k.contains("/")){k=k.substring(0,k.lastIndexOf('/'));if(all.contains(k)&&!dirs.contains(k))throw new Problem(R.string.voice_import_unsafe);}
        }
        return files;
    }
    private static boolean infoPath(String s){return s.equals("voice.info")||s.endsWith("/voice.info");}
    private static String path(String p,String leaf){return p.isEmpty()?leaf:p+"/"+leaf;}
    private static boolean canCopy(String x){
        return x.matches("(?:voice\\.params|units\\.bin(?:\\.q)?|audio\\.opa|marks\\.bin|models\\.bin|(?:phonesim|layout|phones|context|weights|eq)\\.txt|(?:16000|22050|24000|32000|44100|48000)/(?:voice\\.data|(?:mgc|lf0|bap|dur)\\.pdf|(?:mgc|lf0|bap)\\.win[123]|tree-(?:mgc|lf0|bap|dur)\\.inf|bpf\\.txt|ms_gain\\.txt))");
    }
    private static boolean has(String f,Map<String,ZipEntry> m,long min){ZipEntry e=m.get(f);return e!=null&&e.getSize()>=min;}
    private static boolean modelData(Map<String,ZipEntry> data){
        for(String f:data.keySet())if(f.endsWith("/voice.data")&&has(f,data,1024))return true;
        for(String f:data.keySet())if(f.endsWith("/mgc.pdf")){
            String p=f.substring(0,f.lastIndexOf('/')+1);
            if(has(p+"mgc.pdf",data,32)&&has(p+"lf0.pdf",data,32)&&has(p+"dur.pdf",data,32))return true;
        }
        return has("audio.opa",data,1000)&&(has("units.bin",data,128)||has("units.bin.q",data,128))
            &&has("marks.bin",data,32)&&has("models.bin",data,32)&&has("layout.txt",data,16)&&has("phones.txt",data,16)
            &&has("context.txt",data,16)&&has("weights.txt",data,8);
    }
    private static void copy(ZipFile zip,ZipEntry e,File out,AtomicBoolean stop)throws IOException{
        if(!out.getParentFile().isDirectory()&&!out.getParentFile().mkdirs())throw new IOException("Cannot create voice-data folder");
        CRC32 crc=new CRC32();long num=0;byte[] b=new byte[65536];int n;
        try(InputStream in=zip.getInputStream(e);FileOutputStream os=new FileOutputStream(out)){
            while((n=in.read(b))!=-1){check(stop);num+=n;if(num>e.getSize())throw new Problem(R.string.voice_import_unsafe);crc.update(b,0,n);os.write(b,0,n);}
            if(num!=e.getSize()||crc.getValue()!=e.getCrc())throw new Problem(R.string.voice_import_unsafe);
            os.getFD().sync();
        }
    }
    static List<Catalog.Voice> install(Context c,Uri uri,AtomicBoolean stop)throws IOException{
        if(uri==null||!"content".equals(uri.getScheme()))throw new Problem(R.string.voice_import_format);
        File arch=File.createTempFile("aftts-import-",".zip",c.getCacheDir());MessageDigest d=digest();
        try{
            try(InputStream in=c.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(arch)){
                if(in==null)throw new Problem(R.string.voice_import_format);
                long n=0;byte[] b=new byte[65536];int k;
                while((k=in.read(b))!=-1){check(stop);n+=k;if(n>ZIP_LIMIT)throw new Problem(R.string.voice_import_unsafe);d.update(b,0,k);out.write(b,0,k);}
            }
            String sha=hash(d.digest(),64);
            List<Catalog.Voice> engine=detectEngine(c,arch,sha,stop);if(!engine.isEmpty())return engine;
            return installFile(c,arch,sha.substring(0,24),stop);
        }catch(ZipException e){throw new Problem(R.string.voice_import_unsafe);}finally{arch.delete();}
    }
    interface EngineImport {List<Catalog.Voice> accept(Context c,File f,String sha,AtomicBoolean stop)throws IOException;}
    private static final List<EngineImport> ENGINE_IMPORTS=Arrays.asList(TinyVoca::importOne,Phonon::importOne);
    private static List<Catalog.Voice> detectEngine(Context c,File archive,String sha,AtomicBoolean stop)throws IOException{
        check(stop);for(EngineImport adapter:ENGINE_IMPORTS){List<Catalog.Voice> rows=adapter.accept(c,archive,sha,stop);if(!rows.isEmpty())return rows;}
        return Collections.emptyList();
    }
    private static String digestFile(File f,AtomicBoolean stop)throws IOException{
        MessageDigest d=digest();try(InputStream in=new FileInputStream(f)){
            byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){check(stop);d.update(b,0,n);}
        }return hash(d.digest(),64);
    }
    static List<Catalog.Voice> installFile(Context c,File archive,String batchId,AtomicBoolean stop)throws IOException{
        if(!batchId.matches("[0-9a-f]{24}")||archive.length()>ZIP_LIMIT)throw new Problem(R.string.voice_import_unsafe);
        synchronized(ModelStore.class){
            Rhvoice.ensure(c);File root=root(c);if(!root.isDirectory()&&!root.mkdirs())throw new IOException("No import directory");
            File target=new File(root,batchId),stage=new File(root,".part-"+UUID.randomUUID());
            if(target.exists())throw new Problem(R.string.voice_import_duplicate);
            if(!stage.mkdir())throw new IOException("No staging directory");
            List<String> add=new ArrayList<>();Set<String> names=new HashSet<>();
            for(Catalog.Voice v:Catalog.ALL)if(v.type==Catalog.RHVOICE&&ModelStore.installed(c,v.id))names.add(norm(ModelStore.engineName(c,v)));
            try(ZipFile zip=new ZipFile(archive)){
                Map<String,ZipEntry> entries=inspect(zip,stop);
                for(String name:entries.keySet())if(infoPath(name)){
                    check(stop);if(add.size()>=MAX_VOICES)throw new Problem(R.string.voice_import_unsafe);
                    if(Arrays.asList(name.toLowerCase(Locale.ROOT).split("/")).contains("languages"))continue;
                    String prefix=name.substring(0,name.length()-"voice.info".length());Map<String,String> meta;
                    try(InputStream in=zip.getInputStream(entries.get(name))){meta=info(in);}
                    Candidate v=new Candidate();v.name=meta.get("name");v.engineLang=meta.get("language");
                    if(!allowedLanguage(v.engineLang))continue;
                    if(!goodName(v.name))throw new Problem(R.string.voice_import_format);
                    for(Map.Entry<String,ZipEntry> e:entries.entrySet())if(e.getKey().startsWith(prefix)){
                        String suffix=e.getKey().substring(prefix.length());if(canCopy(suffix))v.data.put(suffix,e.getValue());
                    }
                    String sibling=prefix.endsWith("data/")?prefix.substring(0,prefix.length()-"data/".length()):prefix;
                    ZipEntry base=entries.get(sibling+"variants/base.data");
                    if(base==null)base=entries.get(prefix+"variants/base.data");
                    if(base!=null&&!v.data.containsKey("24000/voice.data"))v.data.put("24000/voice.data",base);
                    ZipEntry gain=entries.get(sibling+"variants/ms_gain.txt");
                    if(gain==null)gain=entries.get(prefix+"variants/ms_gain.txt");
                    if(gain!=null)v.data.putIfAbsent("24000/ms_gain.txt",gain);
                    if(v.engineLang.equals("Arabic")&&(base!=null||v.data.containsKey("audio.opa")))v.engineLang="Arabic_fasih";
                    File languages=new File(Rhvoice.dataDir(c),"languages");
                    if(!new File(new File(languages,v.engineLang),"language.info").isFile())throw new Problem(R.string.voice_import_language);
                    if(!modelData(v.data))throw new Problem(R.string.voice_import_format);
                    if(!names.add(norm(v.name)))throw new Problem(R.string.voice_import_duplicate);
                    String id=PREFIX+batchId+"-"+ hash(digest().digest((v.engineLang+"\n"+v.name+"\n"+prefix).getBytes(StandardCharsets.UTF_8)),16);
                    File dir=new File(stage,id);if(!dir.mkdir())throw new IOException("No voice import directory");
                    for(Map.Entry<String,ZipEntry> e:v.data.entrySet()){
                        if((v.bytes+=e.getValue().getSize())>FILE_LIMIT)throw new Problem(R.string.voice_import_unsafe);
                        copy(zip,e.getValue(),new File(dir,e.getKey()),stop);
                    }
                    validateModels(dir);
                    File quantized=new File(dir,"units.bin.q");if(quantized.isFile()){
                        // Bounded validation precedes the bundled Fasih data decoder.
                        unpackUnits(quantized,new File(dir,"units.bin"),stop);quantized.delete();
                    }
                    writeInfo(new File(dir,"voice.info"),meta,v);
                    if(!new File(dir,".ok").createNewFile())throw new IOException("Unable to complete voice import");
                    row(dir);add.add(id);
                }
                if(add.isEmpty()){
                    List<ZipEntry> payload=new ArrayList<>();boolean multi=false;
                    for(String s:entries.keySet()){
                        String lower=s.toLowerCase(Locale.ROOT);if(lower.equals("config.yaml")||lower.endsWith("/config.yaml"))multi=true;
                        if((lower.endsWith(".onnx")||lower.endsWith(".zip"))&&entries.get(s).getSize()<=140_000_000)payload.add(entries.get(s));
                    }
                    if(payload.size()==1){
                        File local=new File(stage,"voice-data");copy(zip,payload.get(0),local,stop);
                        List<Catalog.Voice> engine=detectEngine(c,local,digestFile(local,stop),stop);if(!engine.isEmpty())return engine;
                    }
                    if(multi)throw new Problem(R.string.voice_import_multitts);
                    throw new Problem(R.string.voice_import_format);
                }
                check(stop);if(!stage.renameTo(target))throw new IOException("Could not add voices to library");
                List<Catalog.Voice> catalog=new ArrayList<>();for(String id:add)catalog.add(row(new File(target,id)));
                Catalog.ALL.addAll(catalog);Rhvoice.invalidate();return catalog;
            }finally{rm(stage);}
        }
    }
    private static void unpackUnits(File in,File out,AtomicBoolean stop)throws IOException{
        check(stop);
        long output;
        try(RandomAccessFile f=new RandomAccessFile(in,"r")){
            byte[] magic=new byte[8];f.readFully(magic);
            if(!Arrays.equals(magic,"FSUQ0003".getBytes(StandardCharsets.US_ASCII)))throw new Problem(R.string.voice_import_units);
            long units=readLE(f),utts=readLE(f),dim=readLE(f),nc=readLE(f);
            if(units<1||units>9_000_000||utts<1||utts>100_000||dim<1||dim>256||nc<0||nc>255)throw new Problem(R.string.voice_import_units);
            long head=28+4*dim+20*utts+(units+7)/8;
            if(head+8>f.length())throw new Problem(R.string.voice_import_units);
            f.seek(head);long groups=readLE(f),rest=readLE(f);
            if(groups<1||groups>257||rest<0||rest>9_000_000)throw new Problem(R.string.voice_import_units);
            boolean[] cover=new boolean[(int)dim+1];
            for(int i=0;i<groups;i++){
                if(f.getFilePointer()+8>f.length())throw new Problem(R.string.voice_import_units);
                int at=readLE(f),width=readLE(f);
                if(at<0||width<1||(long)at+width>cover.length||f.getFilePointer()+512L*width>f.length())throw new Problem(R.string.voice_import_units);
                for(int j=at;j<at+width;j++){if(cover[j])throw new Problem(R.string.voice_import_units);cover[j]=true;}
                f.seek(f.getFilePointer()+512L*width);
            }
            for(boolean marked:cover)if(!marked)throw new Problem(R.string.voice_import_units);
            long packed=f.getFilePointer()+(16+nc)*units+groups*(units+rest);
            output=head+(16+nc+2*(dim+1))*units+2*(dim+1)*rest;
            if(packed!=f.length()||output>UNITS_LIMIT||out.exists())throw new Problem(R.string.voice_import_units);
        }
        try{Class.forName("org.pbt.fasih.UnitsPackageHelper").getMethod("unpackVqUnits",File.class,File.class).invoke(null,in,out);}
        catch(ReflectiveOperationException|LinkageError e){throw new Problem(R.string.voice_import_units);}
        if(out.length()!=output)throw new Problem(R.string.voice_import_units);
        check(stop);
    }
    private static int readLE(RandomAccessFile f)throws IOException{return Integer.reverseBytes(f.readInt());}
    private static void validateModels(File dir)throws IOException{
        for(File sub:children(dir))if(sub.isDirectory()){
            File mdl=new File(sub,"voice.data");if(!mdl.isFile())continue;
            try(InputStream in=new FileInputStream(mdl)){
                byte[] head=new byte[512];int n=in.read(head);if(n<80)throw new Problem(R.string.voice_import_format);
                String h=new String(head,0,n,StandardCharsets.US_ASCII).replace("\r", "");
                if(!h.startsWith("[GLOBAL]\nHTS_VOICE_VERSION:")||!h.contains("\nSAMPLING_FREQUENCY:"+sub.getName()+"\n"))throw new Problem(R.string.voice_import_format);
            }
        }
        File units=new File(dir,"units.bin");if(units.isFile())try(DataInputStream in=new DataInputStream(new FileInputStream(units))){
            byte[] magic=new byte[8];in.readFully(magic);
            String m=new String(magic,StandardCharsets.US_ASCII);if(!m.matches("FSU[VT][0-9]{4}"))throw new Problem(R.string.voice_import_format);
        }
    }
}
