package com.aftts.tts;

import android.content.Context;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Fasih's pronunciation dictionary (assets/fasih/Default-dic.json, from the Fasih app, GPL-3.0 project):
 * {cp, tts, type} entries. "phrase" and "word" entries replace plain Arabic with Fasih's vowelled reading
 * before the diacritizers run (marked words are kept as-is downstream, so Fasih's vowelling wins).
 * "char" entries name single characters (Arabic letters, hamza forms, digits, Latin letters in Arabic)
 * and "diacritic" entries name bare vowel marks, both used for TalkBack character echo.
 * Never throws: any load problem disables it and the engine reads as before.
 */
public class Fdict {
    private static boolean tried, ok;
    private static Map<String, String> chars, diacs, words;
    private static final Map<String,String> emoji = new HashMap<>();
    private static List<String[]> phrases; // {cp, tts}, longest cp first

    private static void ensure(Context ctx) { loadFromAssets(ctx); }

    /** Fills the tables from the parsed dictionary. Package-visible so PC tests can load the same JSON. */
    static synchronized void parse(JSONArray a) throws Exception {
        Map<String, String> c = new HashMap<>(), d = new HashMap<>(), w = new HashMap<>();
        List<String[]> ph = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            String cp = o.optString("cp"), tts = o.optString("tts"), type = o.optString("type");
            if (cp.isEmpty() || tts.isEmpty()) continue;
            switch (type) {
                case "char": c.put(cp, tts); break;
                case "diacritic": d.put(cp, tts); break;
                case "symbol": c.putIfAbsent(cp, tts); break; // echo of a symbol key
                case "phrase": ph.add(new String[]{cp, tts}); break;
                case "word":
                    if (cp.trim().contains(" ")) ph.add(new String[]{cp, tts});
                    else w.put(cp, tts);
                    break;
                default: break;
            }
        }
        Collections.sort(ph, (x, y) -> y[0].length() - x[0].length());
        chars = c; diacs = d; words = w; phrases = ph;
    }

    /** Test hook: load from JSON text instead of assets. */
    static synchronized void loadForTest(String json) throws Exception {
        parse(new JSONArray(json));
        tried = true; ok = true;
    }

    private static JSONArray read(Context c,String name)throws Exception{
        try(InputStream in=c.getApplicationContext().getAssets().open("fasih/"+name)){
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] b=new byte[8192];int n;
            while((n=in.read(b))!=-1){if(out.size()+n>1048576)throw new java.io.IOException("dictionary too large");out.write(b,0,n);}
            return new JSONArray(out.toString("UTF-8"));
        }
    }
    private static synchronized void loadFromAssets(Context ctx) {
        if(tried)return;tried=true;
        try{
            JSONArray main=read(ctx,"Default-dic.json");
            try{JSONArray ext=read(ctx,"desktop-supplement-Default-dic.json");for(int i=0;i<ext.length();i++)main.put(ext.getJSONObject(i));}catch(Exception ignored){}
            parse(main);ok=true;
        }catch(Exception e){android.util.Log.w("AFTTS","Fasih dictionary unavailable",e);}
        for(String file:new String[]{"emojis.json","desktop-supplement-emojis.json"})try{
            JSONArray list=read(ctx,file);
            for(int i=0;i<list.length();i++){
                JSONObject o=list.getJSONObject(i);String cp=o.optString("cp"),say=o.optString("tts");
                if(!cp.isEmpty()&&!say.isEmpty()){emoji.putIfAbsent(cp,say);emoji.putIfAbsent(cp.replace("\uFE0F",""),say);}
            }
        }catch(Exception ignored){}
    }

    static String emojiName(Context c,String text){ensure(c);String n=emoji.get(text);return n!=null?n:emoji.get(text.replace("\uFE0F",""));}

    private static boolean isMark(int c) {
        return (c >= 0x064B && c <= 0x0652) || c == 0x0670 || (c >= 0x0653 && c <= 0x0655);
    }

    /** Name for keyboard echo of a single typed character (letter, marked hamza form, symbol or bare vowel
        mark), in vowelled Arabic; null when the text is not a single nameable character. */
    public static String echo(Context ctx, String text) {
        ensure(ctx);
        return echoText(text);
    }

    static String echoText(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.isEmpty()) return null;
        if (!ok) return null;
        String r = chars.get(t);
        if (r != null) return r;
        if (t.length() == 1) {
            String up = t.toUpperCase(java.util.Locale.ROOT);
            r = chars.get(up);
            if (r != null) return r;
        }
        // one letter plus typed vowel marks: try the exact marked form, then name the base letter
        int base = -1, seen = 0, marks = 0;
        for (int i = 0; i < t.length(); ) {
            int c = t.codePointAt(i);
            i += Character.charCount(c);
            if (isMark(c) || c == 0x0640) { marks++; continue; }
            seen++;
            base = c;
        }
        if (seen == 1 && marks > 0) {
            r = chars.get(new String(Character.toChars(base)));
            if (r != null) return r;
        }
        if (seen == 0) {
            // bare vowel marks (the harakat keys): exact table first, then without/with tatweel
            r = diacs.get(t);
            if (r != null) return r;
            String stripped = t.replace("ـ", "");
            if (!stripped.equals(t)) {
                r = diacs.get(stripped);
                if (r != null) return r;
            }
            r = diacs.get("ـ" + stripped);
            if (r != null) return r;
        }
        return null;
    }

    private static boolean boundary(String s, int from, int to) {
        if (from > 0) {
            char p = s.charAt(from - 1);
            if (Character.isLetterOrDigit(p) || isMark(p) || p == 'ـ') return false;
        }
        if (to < s.length()) {
            char nx = s.charAt(to);
            if (Character.isLetterOrDigit(nx) || isMark(nx) || nx == 'ـ') return false;
        }
        return true;
    }

    /** Apply Fasih's phrase and word replacements to Arabic text. Runs before the diacritizers;
        inserted text is vowelled and the diacritizers keep vowelled words, so Fasih's reading wins. */
    public static String apply(Context ctx, String text) {
        ensure(ctx);
        return applyText(text);
    }

    static String applyText(String text) {
        if (text == null || text.isEmpty()) return text;
        if (!ok || !Diacritizer.hasArabic(text)) return text;
        String s = text;
        for (String[] ph : phrases) {
            String cp = ph[0];
            int from = 0, search=0;
            StringBuilder b = null;
            while (true) {
                int at = s.indexOf(cp, search);
                if (at < 0) break;
                int to = at + cp.length();
                if (!boundary(s, at, to)) { search = at + 1; continue; }
                if (b == null) b = new StringBuilder(s.length() + 64);
                b.append(s, from, at).append(ph[1]);
                search = from = to;
            }
            if (b != null) { b.append(s.substring(from)); s = b.toString(); }
        }
        StringBuilder out = new StringBuilder(s.length() + 64);
        int n = s.length(), i = 0;
        while (i < n) {
            char c = s.charAt(i);
            if (Diacritizer.isArabic(c)) {
                int j = i;
                boolean marked = false;
                while (j < n) {
                    char d = s.charAt(j);
                    if (Diacritizer.isArabic(d) || isMark(d) || d == 'ـ') { if (isMark(d)) marked = true; j++; } else break;
                }
                String w = s.substring(i, j);
                String r = marked ? null : words.get(w); // already vowelled words stay untouched
                out.append(r != null ? r : w);
                i = j;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }
}
