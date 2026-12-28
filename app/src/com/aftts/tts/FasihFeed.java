package com.aftts.tts;

import java.net.URI;
import java.util.*;
import org.json.*;

/** Fasih Android v1.1 metadata only. Never installs a model or executable as part of refresh. */
final class FasihFeed {
    static final int UPSTREAM_LEVEL=47;
    static final int MAX_FEED=2*1024*1024;
    static final long MAX_VOICE=384L*1024*1024;
    static final String SHA="(?i)[0-9a-f]{64}", MD5="(?i)[0-9a-f]{32}|[A-Za-z0-9+/]{22}==";
    static final class Entry {
        String id, lang, name, ar, format, data, sample, sha, md5, version, quality, architecture, needs, gender;
        boolean nonCommercial;
        long bytes; boolean bilingual;
    }
    static String approved(String value) {
        if (value==null || value.isEmpty()) return null;
        try {
            URI u=new URI(value);String host=u.getHost(),p=u.getRawPath();
            if (!"https".equals(u.getScheme())||u.getRawUserInfo()!=null||u.getPort()!=-1||u.getRawFragment()!=null||p==null||p.contains("..")||p.indexOf('%')>=0) return null;
            boolean github="github.com".equals(host)||"raw.githubusercontent.com".equals(host);
            if(github && (p.startsWith("/riadassoum/Fasih/")||p.startsWith("/PlanetBlindTech/Fasih-Android/")
                    || p.startsWith("/notex29/cadence-pulse-android-sdk/") || p.startsWith("/RHVoice/"))) return value;
            if("rhvoice.org".equals(host)&&p.startsWith("/download/")) return value;
            return null;
        } catch (Exception ignored) { return null; }
    }
    static boolean officialRedirect(URI u) {
        if(u==null || !"https".equals(u.getScheme()) || u.getRawUserInfo()!=null || u.getPort()!=-1) return false;
        String h=u.getHost();
        return "release-assets.githubusercontent.com".equals(h)||"objects.githubusercontent.com".equals(h)||approved(u.toString())!=null;
    }
    static boolean requiredLang(String lang){return lang==null||lang.isEmpty()||"ArabicEnglish".equals(lang)||"EnglishGB".equals(lang);}
    static List<Entry> voices(String json) throws JSONException {
        JSONArray langs=new JSONObject(json).getJSONArray("languages");
        List<Entry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(int i=0;i<langs.length();i++){
            JSONObject group=langs.getJSONObject(i);
            String l=group.optString("id"), code=l.equals("Arabic")?"ar":l.equals("English")?"en":null;
            if(code==null)continue;
            JSONArray vs=group.getJSONArray("voices");
            for(int j=0;j<vs.length();j++){
                JSONObject v=vs.getJSONObject(j), o=v.optJSONObject("appOverrides");
                Entry e=new Entry();e.id=v.optString("id");
                if(!e.id.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,79}")||excluded(e.id))continue;
                if(group.optInt("minAppVersion")>UPSTREAM_LEVEL||v.optInt("minAppVersion")>UPSTREAM_LEVEL)continue;
                e.format=attr(v,o,"packageFormat"); e.architecture=attr(v,o,"architecture");
                if(!Arrays.asList("android","rhvoice","fasih_nvda").contains(e.format) || !Arrays.asList("hts","world","unit","").contains(e.architecture))continue;
                e.needs=attr(v,o,"requiresLanguage");if(!requiredLang(e.needs))continue;
                e.data=approved(attr(v,o,"dataUrl"));e.bytes=o==null?v.optLong("sizeBytes"):o.optLong("sizeBytes",v.optLong("sizeBytes"));
                if(e.data==null||e.bytes<1||e.bytes>MAX_VOICE)continue;
                e.sha=attr(v,o,"sha256"); e.md5=attr(v,o,"dataMd5");
                // Community RHVoice packs without a digest are kept on the publisher HTTPS endpoint.
                // Unverified checksums are never presented as verified for that row.
                if(!e.sha.isEmpty()&&!e.sha.matches(SHA)||!e.md5.isEmpty()&&!e.md5.matches(MD5))continue;
                if(!seen.add(e.id.toLowerCase(Locale.ROOT)))continue;
                e.lang=code;e.name=limited(v.optString("nameEn",e.id));e.ar=limited(v.optString("nameAr"));
                e.sample=v.optBoolean("hasSample",true)?approved(attr(v,o,"sampleUrl")):null;
                e.version=limited(attr(v,o,"version"));e.quality=attr(v,o,"quality");e.gender=limited(attr(v,o,"gender"));
                e.bilingual=o==null?v.optBoolean("bilingual"):o.optBoolean("bilingual",v.optBoolean("bilingual"));out.add(e);
            }
        }
        if(out.isEmpty())throw new JSONException("empty Fasih feed");
        return out;
    }
    static boolean excluded(String id){return id.toLowerCase(Locale.ROOT).matches("linda(?:[-_].*)?");}
    static List<Entry> desktop(String json) throws JSONException {
        JSONArray a=new JSONObject(json).getJSONArray("voices");
        List<Entry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        if(a.length()>1200)throw new JSONException("Oversized Fasih Desktop catalog");
        for(int i=0;i<a.length();i++){
            JSONObject v=a.getJSONObject(i);Entry e=new Entry();e.id=v.optString("id");
            if(!e.id.matches("[a-z0-9][a-z0-9_-]{0,79}")||excluded(e.id)||!v.optString("kind").isEmpty())continue;
            String lang=v.optString("language","Arabic");
            if(!Arrays.asList("Arabic","English","ArabicEnglish","EnglishGB").contains(lang))continue;
            String desc=v.optString("description").toLowerCase(Locale.ROOT);
            e.bilingual=lang.equals("ArabicEnglish")||desc.contains("reads arabic and english itself");
            e.lang=lang.startsWith("English")?"en":"ar";
            e.needs=e.bilingual?"ArabicEnglish":lang.equals("EnglishGB")?"EnglishGB":"";
            e.quality=v.optString("quality");
            if(!e.quality.equals("compact")&&!e.quality.equals("premium"))continue;
            e.format="fasih_nvda";e.architecture=e.quality.equals("compact")?"world":"unit";
            e.data=v.optString("dataUrl");e.bytes=v.optLong("size");e.sha=v.optString("dataSha256");e.md5="";
            if(!e.data.matches("https://github\\.com/riadassoum/Fasih/releases/download/voices/Fasih-voice-[A-Za-z0-9_-]{1,100}\\.zip")||
               e.bytes<1||e.bytes>MAX_VOICE||!e.sha.matches(SHA)||!seen.add(e.id))continue;
            e.sample=v.optString("sampleUrl");if(!e.sample.matches("https://github\\.com/riadassoum/Fasih/releases/download/voices/Fasih-sample-[A-Za-z0-9_-]{1,100}\\.(wav|mp3)"))e.sample=null;
            e.name=limited(v.optString("name",e.id));e.ar=limited(v.optString("name_ar"));e.version=limited(v.optString("version"));e.gender=limited(v.optString("gender"));
            if(!e.version.matches("[0-9]+(?:\\.[0-9]+){0,5}"))continue;
            e.nonCommercial=desc.contains("non-commercial")||desc.contains("personal use only");
            out.add(e);
        }
        if(out.isEmpty())throw new JSONException("Empty Fasih Desktop feed");
        return out;
    }
    static Entry mergeDigest(Entry a,Entry b){
        Entry e=new Entry();e.id=a.id;e.lang=a.lang;e.name=a.name;e.ar=a.ar;e.format=a.format;e.data=a.data;e.sample=a.sample;
        e.version=a.version;e.quality=a.quality;e.architecture=a.architecture;e.needs=a.needs;e.gender=a.gender;
        e.bytes=a.bytes;e.bilingual=a.bilingual;e.nonCommercial=a.nonCommercial||b.nonCommercial;e.md5=a.md5;e.sha=b.sha;return e;
    }
    static String attr(JSONObject v,JSONObject o,String key){return o!=null&&o.has(key)?o.optString(key):v.optString(key);}
    private static String limited(String s){s=s.replaceAll("[\\p{Cntrl}]", " ").trim();return s.length()>120?s.substring(0,120):s;}
}
