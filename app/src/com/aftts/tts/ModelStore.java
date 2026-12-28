package com.aftts.tts;

import android.content.Context;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;

/** Downloads and unpacks offline voices inside the app (no browser, no external pages). */
public class ModelStore {
    public interface Progress { void on(String phase, long done, long total); }

    /** Older builds kept one model per language; give that install to the first voice that used it. */
    private static void migrateLegacy(Context c, String id) {
        try {
            if (id.startsWith("cadence-")) {
                String lang = Cadence.langOf(id);
                File legacy = Cadence.dir(c, lang);
                if (!legacy.isDirectory()) return;
                for (String voice : new String[]{"cadence-ar-tariq", "cadence-ar-layla", "cadence-en-daniel", "cadence-en-claire", "cadence-en-daniel-legacy", "cadence-en-claire-legacy"}) {
                    if (!lang.equals(Cadence.langOf(voice))) continue;
                    File target = Cadence.voiceDir(c, voice);
                    if (!target.exists()) { legacy.renameTo(target); return; }
                }
            } else if (id.startsWith("supertonic-")) {
                File models = new File(c.getFilesDir(), "models");
                File legacy = new File(models, "supertonic");
                if (!legacy.isDirectory()) return;
                File target = new File(models, "supertonic-ar");
                if (!target.exists()) legacy.renameTo(target);
            }
        } catch (Throwable ignore) {}
    }

    public static File dir(Context c, String id) {
        if (VoiceImport.imported(id)) return VoiceImport.dir(c,id);
        if (id.startsWith("cadence-")) return Cadence.voiceDir(c,id);
        if ("mms-ar".equals(id)) return MmsTts.dir(c);
        if (id != null && id.startsWith("supertonic-")) return new File(new File(c.getFilesDir(), "models"), id);
        if ("pocket-en".equals(id)) return PocketTts.dir(c);
        if (id.startsWith("fasih-")) return new File(new File(Rhvoice.dataDir(c), "voices"), id);
        return new File(new File(c.getFilesDir(), "models"), id);
    }

    /** Installed Fasih voice pack version, or "" when unknown. */
    public static String version(Context c, String id) {
        try {
            File f = new File(dir(c, id), ".ver");
            if (!f.exists()) return "";
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            byte[] b = new byte[256];
            int n;
            while ((n = in.read(b)) != -1) bos.write(b, 0, n);
            in.close();
            return bos.toString("UTF-8").trim();
        } catch (Throwable t) { return ""; }
    }
    static boolean updateAvailable(Context c,Catalog.Voice v){
        if(v.type==Catalog.RHVOICE&&!VoiceImport.imported(v.id))return FasihPackVersion.refreshNeeded(dir(c,v.id),v.version,version(c,v.id),v.sha256,v.md5);
        return v.version!=null&&!v.version.isEmpty()&&!v.version.equals(version(c,v.id));
    }
    static boolean sharedPack(String id){return TinyVoca.id(id)||Phonon.id(id)||FasihNeural.id(id);}
    static boolean individualSharedVoice(Context c,String id){if(FasihNeural.id(id))return false;return Phonon.id(id)?Phonon.importedPack(c,id):TinyVoca.importedPack(c,id);}
    static boolean removablePack(Context c,String id){return sharedPack(id)&&!individualSharedVoice(c,id);}
    static boolean removedSharedVoice(Context c,String id){if(FasihNeural.id(id))return false;return Phonon.id(id)?Phonon.removed(c,id):TinyVoca.removed(c,id);}
    static void restoreSharedVoice(Context c,String id)throws IOException{if(FasihNeural.id(id))return;if(Phonon.id(id))Phonon.restore(c,id);else TinyVoca.restore(c,id);}
    static String groupKey(String id){return FasihNeural.id(id)?FasihNeural.group(id):Phonon.id(id)?Phonon.group(id):TinyVoca.group(id);}
    static String packName(Context c,String id){return FasihNeural.id(id)?FasihNeural.packName(c,id):Phonon.id(id)?Phonon.packName(c,id):TinyVoca.langName(c,id);}
    static String engineName(String id){return FasihNeural.id(id)?"Fasih neural":Phonon.id(id)?"Phonon":"Tiny-voca";}
    /** Engines whose voices live inside one downloaded model file. */
    static boolean sharedModel(String id) {
        return id != null && (id.startsWith("cadence-") || id.startsWith("supertonic-"))
                || FasihNeural.id(id) || Phonon.id(id) || TinyVoca.id(id);
    }

    private static boolean sameModel(String a, String b) {
        if (a == null || b == null) return false;
        if (a.startsWith("cadence-") && b.startsWith("cadence-")) return String.valueOf(Cadence.langOf(a)).equals(String.valueOf(Cadence.langOf(b)));
        if (FasihNeural.id(a) && FasihNeural.id(b)) return FasihNeural.packOf(a).equals(FasihNeural.packOf(b));
        if (Phonon.id(a) && Phonon.id(b)) return Phonon.group(a).equals(Phonon.group(b));
        if (TinyVoca.id(a) && TinyVoca.id(b)) return TinyVoca.group(a).equals(TinyVoca.group(b));
        return a.startsWith("supertonic-") && b.startsWith("supertonic-");
    }

    /** One voice switched off does not remove the model the other voices share. */
    private static boolean otherVoiceOn(Context c, String id) {
        for (Catalog.Voice v : Catalog.ALL) {
            if (v.id.equals(id) || !sameModel(v.id, id)) continue;
            if (Prefs.voiceOn(Prefs.get(c), v.id) && installedBase(c, v.id)) return true;
        }
        return false;
    }

    public static boolean installed(Context c, String id) {
        if (!installedBase(c, id)) return false;
        return !sharedModel(id) || Prefs.voiceOn(Prefs.get(c), id);
    }

    private static boolean installedBase(Context c, String id) {
        migrateLegacy(c, id);
        if (id != null && id.startsWith("cadence-")) return Cadence.installed(c,id);
        if ("mms-ar".equals(id)) return MmsTts.installed(c);
        if ("pocket-en".equals(id)) return PocketTts.installed(c);
        if (id != null && id.startsWith("supertonic-")) {
            File d = dir(c, id);
            return new File(d, ".ok").isFile() && new File(d, "text_encoder.int8.onnx").isFile()
                    && new File(d, "vector_estimator.int8.onnx").isFile() && new File(d, "vocoder.int8.onnx").isFile();
        }
        if (FasihNeural.id(id)) return FasihNeural.installed(c,FasihNeural.packOf(id));
        if (Phonon.id(id)) return Phonon.installed(c,id);
        if (TinyVoca.id(id)) return TinyVoca.installed(c,id);
        if (id.startsWith("espeak-")) return Espeak.installed(c, id.substring("espeak-".length())); // bundled data, one state per voice
        return new File(dir(c, id), ".ok").exists();
    }

    public static void delete(Context c, String id) {
        if (sharedModel(id) && installedBase(c, id)) {
            Prefs.setVoiceOn(Prefs.get(c), id, false);
            if (otherVoiceOn(c, id)) return; // the shared model stays for the other voices
        }
        deleteFiles(c, id);
    }

    private static void deleteFiles(Context c, String id) {
        if (id != null && id.startsWith("cadence-")) { Cadence.delete(c,id); return; }
        if ("mms-ar".equals(id)) { MmsTts.delete(c); return; }
        if (FasihNeural.id(id)) { FasihNeural.delete(c,FasihNeural.packOf(id));return; }
        if (Phonon.id(id)) { Phonon.delete(c,id);return; }
        if (TinyVoca.id(id)) { TinyVoca.delete(c,id);return; }
        if (id.startsWith("espeak-")) { Espeak.uninstallData(c, id.substring("espeak-".length())); return; }
        if(VoiceImport.imported(id)){VoiceImport.remove(c,id);return;}
        File item=dir(c,id);rm(item);if(item.exists())throw new IllegalStateException("Could not remove voice files");
        if(id.startsWith("fasih-")) Rhvoice.invalidate();
    }

    private static void rm(File f) {
        if (f.isDirectory()) { File[] k = f.listFiles(); if (k != null) for (File x : k) rm(x); }
        f.delete();
    }

    private static void fetch(String url, File out, String phase, Progress pr, boolean[] cancel) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        int code = c.getResponseCode();
        if (code != 200) throw new IOException("HTTP " + code);
        long total = c.getContentLengthLong();
        InputStream in = c.getInputStream();
        FileOutputStream os = new FileOutputStream(out);
        try {
            byte[] buf = new byte[65536];
            long done = 0; int n; long last = 0;
            while ((n = in.read(buf)) != -1) {
                if (cancel[0]) throw new IOException("cancelled");
                os.write(buf, 0, n);
                done += n;
                long now = System.currentTimeMillis();
                if (now - last > 250) { last = now; pr.on(phase, done, total); }
            }
            pr.on(phase, done, total);
        } finally { os.close(); in.close(); c.disconnect(); }
    }

    public static void install(Context c, Catalog.Voice v, Progress pr, boolean[] cancel) throws IOException {
        if (sharedModel(v.id)) {
            Prefs.setVoiceOn(Prefs.get(c), v.id, true);
            if (installedBase(c, v.id)) { pr.on("unpack", 1, 1); return; }
        }
        if (v.type == Catalog.CADENCE) { Cadence.install(c,v.id,pr,cancel); return; }
        if (v.type == Catalog.MMSAR) { MmsTts.install(c,pr,cancel); return; }
        if (v.type == Catalog.FNEURAL) { pr.on("download",0,-1); FasihNeural.install(c,FasihNeural.packOf(v.id)); return; }
        if (v.type == Catalog.PHONON) { Phonon.install(c,v.id,pr,cancel);return; }
        if (v.type == Catalog.TINYVOCA) { TinyVoca.install(c,v.id,pr,cancel);return; }
        if (v.type == Catalog.RHVOICE) { installFasih(c, v, pr, cancel); return; }
        if (v.type == Catalog.ESPEAK) { // bundled data: no network, just extract and verify the engine starts
            pr.on("unpack", 0, -1);
            String lang = v.id.substring("espeak-".length());
            Espeak.installData(c, lang);
            java.util.Set<String> ls = Espeak.languages(c);
            if (ls == null || ls.isEmpty()) {
                Espeak.uninstallData(c, lang);
                throw new IOException("eSpeak engine failed to start; see the status line on the eSpeak screen (logcat tag AFTTS)");
            }
            return;
        }
        if (v.rawModel != null) { installRawPiper(c, v, pr, cancel); return; }
        File root = new File(c.getFilesDir(), "models");
        root.mkdirs();
        File target = dir(c, v.id);
        rm(target);
        File tmp = new File(root, v.id + ".part");
        rm(tmp);
        tmp.mkdirs();
        File arch = new File(c.getCacheDir(), v.id + ".tar.bz2");
        try {
            fetch(Catalog.BASE + v.archive, arch, "download", pr, cancel);
            // unpack, stripping the single top-level folder
            long size = arch.length();
            TarArchiveInputStream tar = new TarArchiveInputStream(
                    new BZip2CompressorInputStream(new BufferedInputStream(new FileInputStream(arch), 65536)));
            try {
                TarArchiveEntry e;
                byte[] buf = new byte[65536];
                int count = 0;
                while ((e = tar.getNextTarEntry()) != null) {
                    if (cancel[0]) throw new IOException("cancelled");
                    String name = e.getName();
                    int s = name.indexOf('/');
                    if (s < 0) continue;
                    String rel = name.substring(s + 1);
                    if (rel.isEmpty() || rel.contains("..")) continue;
                    File f = new File(tmp, rel);
                    if (e.isDirectory()) { f.mkdirs(); continue; }
                    f.getParentFile().mkdirs();
                    FileOutputStream os = new FileOutputStream(f);
                    try {
                        int n;
                        while ((n = tar.read(buf)) != -1) os.write(buf, 0, n);
                    } finally { os.close(); }
                    count++;
                    if (count % 20 == 0) pr.on("unpack", count, -1);
                }
            } finally { tar.close(); }
            if (v.vocoder) fetch(Catalog.VOCODER, new File(tmp, v.vocoderName()), "download", pr, cancel);
            new File(tmp, ".ok").createNewFile();
            if (!tmp.renameTo(target)) throw new IOException("rename failed");
        } catch (IOException | RuntimeException ex) {
            rm(tmp);
            throw ex;
        } finally {
            arch.delete();
        }
    }


    private static void varint(java.io.ByteArrayOutputStream o, int n) { while (n >= 128) { o.write((n & 127) | 128); n >>>= 7; } o.write(n); }
    private static void meta(java.io.ByteArrayOutputStream o, String k, String val) throws IOException {
        byte[] kb = k.getBytes("UTF-8"), vb = val.getBytes("UTF-8");
        java.io.ByteArrayOutputStream e = new java.io.ByteArrayOutputStream();
        e.write(0x0A); varint(e, kb.length); e.write(kb); e.write(0x12); varint(e, vb.length); e.write(vb);
        o.write(0x72); varint(o, e.size()); o.write(e.toByteArray());
    }
    /** Plain Piper voice (onnx + json): download, add the sherpa-onnx metadata, write tokens.txt, add the eSpeak data. */
    private static void installRawPiper(Context c, Catalog.Voice v, Progress pr, boolean[] cancel) throws IOException {
        File root = new File(c.getFilesDir(), "models");
        root.mkdirs();
        File target = dir(c, v.id);
        rm(target);
        File tmp = new File(root, v.id + ".part");
        rm(tmp);
        tmp.mkdirs();
        try {
            File json = new File(tmp, "model.onnx.json");
            fetch(v.rawJson, json, "download", pr, cancel);
            File model = new File(tmp, "model.onnx");
            fetch(v.rawModel, model, "download", pr, cancel);
            org.json.JSONObject j;
            try { j = new org.json.JSONObject(new String(java.nio.file.Files.readAllBytes(json.toPath()), "UTF-8")); }
            catch (org.json.JSONException e) { throw new IOException("bad voice config: " + e.getMessage()); }
            org.json.JSONObject map = j.getJSONObject("phoneme_id_map");
            java.io.PrintWriter tw = new java.io.PrintWriter(new java.io.OutputStreamWriter(new FileOutputStream(new File(tmp, "tokens.txt")), "UTF-8"));
            java.util.Iterator<String> it = map.keys();
            while (it.hasNext()) { String k = it.next(); org.json.JSONArray ids = map.getJSONArray(k); for (int i = 0; i < ids.length(); i++) tw.print(k + " " + ids.getInt(i) + "\n"); }
            tw.close();
            java.io.ByteArrayOutputStream md = new java.io.ByteArrayOutputStream();
            String espeak = j.has("espeak") ? j.getJSONObject("espeak").optString("voice", "ar") : "ar";
            int ns = j.optInt("num_speakers", 1);
            int sr = j.getJSONObject("audio").optInt("sample_rate", 22050);
            meta(md, "model_type", "vits"); meta(md, "comment", "piper"); meta(md, "language", j.has("language") ? j.getJSONObject("language").optString("name_english", "Arabic") : "Arabic");
            meta(md, "voice", espeak); meta(md, "has_espeak", "1"); meta(md, "n_speakers", String.valueOf(ns)); meta(md, "sample_rate", String.valueOf(sr));
            FileOutputStream mo = new FileOutputStream(model, true);
            try { mo.write(md.toByteArray()); } finally { mo.close(); }
            Espeak.copyAssets(c, "espeak-ng-data", new File(tmp, "espeak-ng-data"));
            new File(tmp, ".ok").createNewFile();
            if (!tmp.renameTo(target)) throw new IOException("rename failed");
        } catch (IOException | RuntimeException ex) {
            rm(tmp);
            throw ex;
        } catch (org.json.JSONException ex) {
            rm(tmp);
            throw new IOException("bad voice config: " + ex.getMessage());
        }
    }

    /** Voice name RHVoice knows the installed voice by (the name= line of voice.info). */
    public static String engineName(Context c, Catalog.Voice v) {
        try {
            File f = new File(dir(c, v.id), "voice.info");
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(new FileInputStream(f), "UTF-8"));
            try {
                String line;
                while ((line = br.readLine()) != null)
                    if (line.startsWith("name=") && line.trim().length() > 5) return line.substring(5).trim();
            } finally { br.close(); }
        } catch (Throwable ignore) {}
        return v.engineName;
    }

    private static boolean checksumOk(File f, Catalog.Voice v) throws IOException {
        String algo, want, kind;
        if (v.sha256 != null && !v.sha256.isEmpty()) { algo = "SHA-256"; want = v.sha256; kind = "hex"; }
        else if (v.md5 != null && !v.md5.isEmpty()) { algo = "MD5"; want = v.md5; kind = want.matches("(?i)[0-9a-f]{32}") ? "hex" : "b64"; }
        else return true;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance(algo);
            InputStream in = new FileInputStream(f);
            try {
                byte[] b = new byte[65536];
                int n;
                while ((n = in.read(b)) != -1) md.update(b, 0, n);
            } finally { in.close(); }
            byte[] d = md.digest();
            if (kind.equals("b64")) return android.util.Base64.encodeToString(d, android.util.Base64.NO_WRAP).equals(want.trim());
            StringBuilder sb = new StringBuilder();
            for (byte x : d) sb.append(String.format("%02x", x));
            return sb.toString().equalsIgnoreCase(want.trim());
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }

    static void fetchPublisher(String url, File out, long expected, Progress progress, boolean[] cancel) throws IOException {
        if(FasihFeed.approved(url)==null||expected<1||expected>FasihFeed.MAX_VOICE)throw new IOException("Unapproved publisher download");
        java.net.URI u=java.net.URI.create(url);
        for(int hop=0;hop<5;hop++){
            if(cancel[0])throw new IOException("cancelled");
            HttpURLConnection c=(HttpURLConnection)u.toURL().openConnection();
            try {
                c.setConnectTimeout(18000);c.setReadTimeout(25000);c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept-Encoding","identity");
                int code=c.getResponseCode();
                if(code==301||code==302||code==303||code==307||code==308){
                    String to=c.getHeaderField("Location");if(to==null)throw new IOException("Invalid redirect");
                    try{u=u.resolve(to);}catch(IllegalArgumentException e){throw new IOException("Invalid redirect",e);}
                    if(!FasihFeed.officialRedirect(u))throw new IOException("Unapproved publisher redirect");continue;
                }
                if(code!=200)throw new IOException("Publisher HTTP "+code);
                long declared=c.getContentLengthLong();
                if(declared>=0&&declared!=expected)throw new IOException("Publisher file size changed");
                try(InputStream in=c.getInputStream();FileOutputStream os=new FileOutputStream(out)){
                    byte[] b=new byte[65536];int n;long done=0,last=0;
                    while((n=in.read(b))!=-1){
                        if(cancel[0])throw new IOException("cancelled");
                        done+=n;if(done>expected)throw new IOException("Publisher file exceeds catalog size");os.write(b,0,n);
                        long now=android.os.SystemClock.elapsedRealtime();if(now-last>=250){progress.on("download",done,expected);last=now;}
                    }
                    if(done!=expected)throw new IOException("Incomplete publisher download");
                    os.getFD().sync();progress.on("download",done,expected);return;
                }
            }finally{c.disconnect();}
        }
        throw new IOException("Too many publisher redirects");
    }

    private static void putVoice(File tmp,File target) throws IOException {
        File previous=new File(target.getPath()+".backup");
        if(previous.exists()&&!target.exists()&&!previous.renameTo(target))throw new IOException("Could not restore previous voice");
        rm(previous);
        if(target.exists()&&!target.renameTo(previous))throw new IOException("Could not keep previous voice");
        if(!tmp.renameTo(target)){if(previous.exists())previous.renameTo(target);throw new IOException("Could not install voice");}
        rm(previous);
    }

    private static boolean safeZipName(String n){
        if(n==null||n.length()>512||n.startsWith("/")||n.indexOf('\\')>=0||n.indexOf(':')>=0||n.indexOf(0)>=0)return false;
        for(String x:n.split("/",-1))if(x.isEmpty()||x.equals(".")||x.equals(".."))return false;
        return true;
    }

    private static void copyEntry(java.util.zip.ZipFile z, java.util.zip.ZipEntry e, File out, byte[] buf) throws IOException {
        out.getParentFile().mkdirs();
        InputStream in = z.getInputStream(e);
        FileOutputStream os = new FileOutputStream(out);
        try {
            int r;
            long done=0;
            while ((r = in.read(buf)) != -1) {done+=r;if(done>e.getSize())throw new IOException("Archive exceeded entry size");os.write(buf,0,r);}
            if(done!=e.getSize())throw new IOException("Archive entry size mismatch");
        } finally { os.close(); in.close(); }
    }

    /** Fasih voice packs. Three layouts: "android" (voices/Lang/Name/... plus languages/...), "rhvoice"
        (voice.info at the zip root or one folder down) and "fasih_nvda" (data/ and variants/). */
    private static synchronized void installFasih(Context c, Catalog.Voice v, Progress pr, boolean[] cancel) throws IOException {
        File voicesRoot = new File(Rhvoice.dataDir(c), "voices");
        voicesRoot.mkdirs();
        File target = dir(c, v.id);
        File tmp = new File(voicesRoot, v.id + ".part");
        rm(tmp);
        tmp.mkdirs();
        File arch = new File(c.getCacheDir(), v.id + ".zip");
        File langTmp = new File(Rhvoice.dataDir(c), "languages.part");
        rm(langTmp);
        try {
            Rhvoice.ensure(c);
            if(v.requiresLanguage!=null&&!v.requiresLanguage.isEmpty()&&!new File(new File(Rhvoice.dataDir(c),"languages"),v.requiresLanguage).isDirectory())throw new IOException("Required language data is unavailable");
            fetchPublisher(v.archive,arch,v.downloadBytes,pr,cancel);
            if (!checksumOk(arch, v)) throw new IOException("checksum mismatch");
            FasihPackVersion.recordVerified(tmp,v.sha256,v.md5);
            java.util.zip.ZipFile z = new java.util.zip.ZipFile(arch);
            int count = 0;
            boolean hasLang = false;
            try {
                byte[] buf = new byte[65536];
                java.util.List<java.util.zip.ZipEntry> all = new ArrayList<>();
                java.util.Enumeration<? extends java.util.zip.ZipEntry> en = z.entries();
                String infoPrefix = null;
                boolean nvda = false, unit = false;long expanded=0;java.util.Set<String> unique=new java.util.HashSet<>();
                while (en.hasMoreElements()) {
                    java.util.zip.ZipEntry e = en.nextElement();
                    if (e.isDirectory()) continue;
                    String n=e.getName();long size=e.getSize();
                    if(!safeZipName(n)||!unique.add(n)||size<0||size>FasihFeed.MAX_VOICE||all.size()>=20000||(expanded+=size)>768L*1024*1024)throw new IOException("Unsafe or oversized Fasih voice archive");
                    all.add(e);
                    if (n.equals("data/voice.info")) nvda = true;
                    if (n.equals("data/units.bin.q") || n.equals("data/units.bin")) unit = true;
                    if (n.equals("voice.info") || n.endsWith("/voice.info")) {
                        String pf = n.substring(0, n.length() - "voice.info".length());
                        if (infoPrefix == null || pf.length() < infoPrefix.length()) infoPrefix = pf;
                    }
                }
                if (nvda) infoPrefix = null;
                for (java.util.zip.ZipEntry e : all) {
                    if (cancel[0]) throw new IOException("cancelled");
                    String n = e.getName();
                    File out = null;
                    if (nvda && unit) {
                        // Premium (unit selection) voice: the whole data/ folder is the voice folder
                        if (n.startsWith("data/") && !n.startsWith("data/doc/") && !n.equals("data/manifest.ini")) out = new File(tmp, n.substring("data/".length()));
                    } else if (nvda) {
                        String rel = null;
                        if (n.equals("data/voice.info")) rel = "voice.info";
                        else if (n.equals("data/voice.params")) rel = "voice.params";
                        else if (n.equals("data/24000/bpf.txt")) rel = "24000/bpf.txt";
                        else if (n.equals("variants/base.data")) rel = "24000/voice.data";
                        else if (n.equals("variants/ms_gain.txt")) rel = "24000/ms_gain.txt";
                        if (rel != null) out = new File(tmp, rel);
                    } else if (n.startsWith("languages/")) {
                        out = new File(langTmp, n.substring("languages/".length()));
                        hasLang = true;
                    } else if (infoPrefix != null && n.startsWith(infoPrefix)) {
                        out = new File(tmp, n.substring(infoPrefix.length()));
                    }
                    if (out == null) continue;
                    copyEntry(z, e, out, buf);
                    pr.on("unpack", ++count, -1);
                }
            } finally { z.close(); }
            if (!new File(tmp, "voice.info").exists()) throw new IOException("not a Fasih voice pack");
            File uq = new File(tmp, "units.bin.q");
            if (uq.isFile()) {
                try {
                    Class.forName("org.pbt.fasih.UnitsPackageHelper").getMethod("unpackVqUnits", File.class, File.class).invoke(null, uq, new File(tmp, "units.bin"));
                } catch (Throwable t) { throw new IOException("could not unpack the premium voice units: " + t); }
                uq.delete();
            }
            if (new File(tmp, "units.bin").isFile()) {
                try { new File(tmp, ".ok").createNewFile(); } catch (IOException ignore) {}
                if (v.version != null) {try(FileOutputStream vo=new FileOutputStream(new File(tmp,".ver"))){vo.write(v.version.getBytes("UTF-8"));}}
                putVoice(tmp,target);
                Rhvoice.invalidate();
                return;
            }
            boolean any = false;
            File[] kids = tmp.listFiles();
            if (kids != null) for (File k : kids) if (k.isDirectory() && (new File(k, "voice.data").exists() || new File(k, "mgc.pdf").exists())) any = true;
            if (!any) throw new IOException("voice pack has no data");
            if (hasLang) {
                // Never overwrite a working language with files in a voice ZIP.
                File langDst = new File(Rhvoice.dataDir(c), "languages");
                File[] dirs=langTmp.listFiles();if(dirs!=null)for(File next:dirs)if(next.isDirectory()&&FasihFeed.requiredLang(next.getName())&&new File(next,"language.info").isFile()){
                    File dst=new File(langDst,next.getName());if(!dst.exists()&&!next.renameTo(dst))throw new IOException("Language data copy failed");
                }
            }
            if (v.version != null) {
                FileOutputStream os = new FileOutputStream(new File(tmp, ".ver"));
                os.write(v.version.getBytes("UTF-8"));
                os.close();
            }
            new File(tmp, ".ok").createNewFile();
            putVoice(tmp,target);
            Rhvoice.invalidate();
            Repair.applyIfOn(c);
        } catch (IOException | RuntimeException ex) {
            rm(tmp);
            throw ex;
        } finally {
            arch.delete();
            rm(langTmp);
        }
    }

    private static void mergeInto(File src, File dst) throws IOException {
        File[] kids = src.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            File d = new File(dst, k.getName());
            if (k.isDirectory()) { d.mkdirs(); mergeInto(k, d); }
            else {
                d.getParentFile().mkdirs();
                d.delete();
                if (!k.renameTo(d)) throw new IOException("language data copy failed");
            }
        }
    }
}
