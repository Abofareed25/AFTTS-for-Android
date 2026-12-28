package com.aftts.tts;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.*;

/**
 * Adds Arabic vowel marks (tashkeel) to plain Arabic before the Arabic RHVoice voices read it.
 * Engines: "barq" (PlanetBlindTech Barq, native, fast), "rawi" (Fasih v1.1 native Rawi), "combined" (Rawi with a Barq fallback),
 * "basic" (the built-in rule of thumb in Rhvoice.vowelize). Words the user already marked are left alone.
 */
public class Diacritizer {
    public static final String BARQ = "barq", RAWI = "rawi", BASIC = "basic", COMBINED = "combined";
    public static final String K_DIAC = "diacritizer";
    /** Set once the user picks an engine themselves, so a later default change never overrides their choice. */
    public static final String K_DIAC_USER = "diacritizer_user_choice";
    static final int MAX_CHUNK = 400;

    private static com.planetblindtech.barq.barq barq;
    private static boolean barqFailed;
    private static final LinkedHashMap<String, String> CACHE = new LinkedHashMap<String, String>(256, 0.75f, true) {
        protected boolean removeEldestEntry(Map.Entry<String, String> e) { return size() > 800; }
    };

    private static boolean migrated;
    /** Default is Rawi and Barq together. An install that still holds the old Barq default is moved once. */
    private static void migrate(Context ctx) {
        if (migrated) return;
        migrated = true;
        try {
            android.content.SharedPreferences p = Prefs.get(ctx);
            if (!p.getBoolean(K_DIAC_USER, false) && BARQ.equals(p.getString(K_DIAC, null)))
                p.edit().putString(K_DIAC, COMBINED).apply();
        } catch (Throwable ignore) {}
    }

    public static String mode(Context ctx) {
        migrate(ctx);
        String m = Prefs.get(ctx).getString(K_DIAC, COMBINED);
        return (m.equals(RAWI) || m.equals(BASIC) || m.equals(BARQ)) ? m : COMBINED;
    }

    static boolean isMark(char c) { return (c >= 0x064B && c <= 0x0652) || c == 0x0670 || c == 0x0653 || c == 0x0654 || c == 0x0655; }
    static boolean isArabic(char c) { return (c >= 0x0621 && c <= 0x063A) || (c >= 0x0641 && c <= 0x064A) || c == 0x0671 || c == 0x067E || c == 0x06A4 || c == 0x06AF || c == 0x0686; }

    static boolean hasArabic(String t) {
        for (int i = 0; i < t.length(); i++) if (isArabic(t.charAt(i))) return true;
        return false;
    }

    /** The Arabic question mark and semicolon mean nothing to the engines; the Latin marks carry the pause and the
        question tone. Fasih's own pipeline does the same, and the ellipsis becomes three dots. */
    static String engineMarks(String text) {
        if (text == null || text.isEmpty()) return text;
        if (text.indexOf('\u061F') < 0 && text.indexOf('\u061B') < 0 && text.indexOf('\u2026') < 0) return text;
        return text.replace('\u061F', '?').replace('\u061B', ';').replace("\u2026", "...");
    }

    /** Text ready for the Arabic voice. Never throws: any engine problem falls back to the built-in rule. */
    public static String prepare(Context ctx, String text) {
        text = engineMarks(text);
        text = FasihAbbrev.phrasesFirst(text); // ج.م.ع, ص.ب and the like, before the text is cut at dots
        text = FasihAbbrev.apply(text);        // titles, إلخ, and a year with م or هـ after it
        text = FasihQuran.apply(text);     // Qur'anic marks and spelling the engine cannot say
        if (!hasArabic(text))return text;
        text = Fdict.apply(ctx,FasihPronunciation.before(text)); // Fasih pronunciation dictionary: its vowelled readings are kept below
        text = FasihTime.apply(text);      // a clock time as words, before the digits are read as numbers
        text = FasihMoney.apply(text);     // a currency sign beside an amount becomes its name, in Arabic order
        text = FasihMoney.twoPart(text);   // 85.250 دينار is dinars and fils, not a decimal
        text = FasihCodes.apply(text);     // codes and dial-pad numbers digit by digit, before anything else reads them
        text = FasihDates.spell(text);     // a numeric date as words, before the digits are spelled out
        text = FasihNumbers.spell(text);   // digits as words, agreeing with the noun, before the vowel marks go on
        String m = mode(ctx);
        if (!m.equals(BASIC)) {
            try {
                String r = diacritizeKeepingUserMarks(ctx, text, m);
                if (r != null) return FasihPronunciation.after(FasihWaqf.apply(Rhvoice.vowelize(r))); // vowelize only touches words that still have no marks
            } catch (Throwable ignore) {}
        }
        return FasihPronunciation.after(FasihWaqf.apply(Rhvoice.vowelize(text)));
    }

    static String prepareArabic(Context ctx,String text){
        text = engineMarks(text);
        if(!hasArabic(text)){String emoji=Fdict.emojiName(ctx,text.trim());if(emoji!=null&&hasArabic(emoji))text=emoji;}
        return prepare(ctx,text);
    }

    /** Warm the selected engine and load the Fasih dictionary in the background, so the first Arabic chunk does not wait. */
    public static void warm(final Context ctx) {
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            try { Fdict.apply(app, "مرحبا"); String m = mode(app); if (!m.equals(BASIC)) engine(app, m, "بسم"); } catch (Throwable ignore) {}
        }, "diac-warm").start();
    }

    private static String diacritizeKeepingUserMarks(Context ctx, String text, String m) throws Exception {
        // split into pieces of at most MAX_CHUNK characters at sentence ends or spaces, diacritize each, then
        // put back any word the user had already marked
        StringBuilder out = new StringBuilder();
        int n = text.length(), i = 0;
        while (i < n) {
            int end = Math.min(n, i + MAX_CHUNK);
            if (end < n) {
                int cut = -1;
                for (int k = end; k > i + MAX_CHUNK / 2; k--) {
                    char c = text.charAt(k - 1);
                    if (c == '.' || c == '\u061F' || c == '?' || c == '!' || c == '\n' || c == '\u060C' || c == ',' || c == ';' || c == '\u061B') { cut = k; break; }
                }
                if (cut < 0) for (int k = end; k > i + MAX_CHUNK / 2; k--) if (Character.isWhitespace(text.charAt(k - 1))) { cut = k; break; }
                if (cut > 0) end = cut;
            }
            out.append(piece(ctx, text.substring(i, end), m));
            i = end;
        }
        return out.toString();
    }

    private static String piece(Context ctx, String src, String m) throws Exception {
        if (!hasArabic(src)) return src;
        String key = m + "|" + src;
        synchronized (CACHE) { String c = CACHE.get(key); if (c != null) return c; }
        StringBuilder plain = new StringBuilder();
        for (int i = 0; i < src.length(); i++) { char c = src.charAt(i); if (!isMark(c) && c != '\u0640') plain.append(c); }
        String d = engine(ctx, m, plain.toString());
        String res = d == null ? null : merge(src, d);
        if (res == null) return src;
        synchronized (CACHE) { CACHE.put(key, res); }
        return res;
    }

    /** Take the engine's output, but keep the original spelling for every word that already carried marks. */
    static String merge(String src, String prediction) {
        StringBuilder b=new StringBuilder();int i=0,j=0;
        while(i<src.length()){
            char c=src.charAt(i);
            if(!isArabic(c)){if(j>=prediction.length()||c!=prediction.charAt(j++))return null;b.append(c);i++;continue;}
            int end=i;boolean marked=false;
            while(end<src.length()&&(isArabic(src.charAt(end))||isMark(src.charAt(end))||src.charAt(end)=='\u0640')){marked|=isMark(src.charAt(end));end++;}
            StringBuilder word=new StringBuilder();
            for(int k=i;k<end;k++){
                char a=src.charAt(k);if(isMark(a))continue;
                word.append(a);if(a=='\u0640')continue;
                if(j>=prediction.length()||a!=prediction.charAt(j++))return null;
                while(j<prediction.length()&&isMark(prediction.charAt(j)))word.append(prediction.charAt(j++));
            }
            b.append(marked?src.substring(i,end):word.toString());i=end;
        }
        return j==prediction.length()?b.toString():null;
    }

    private static String engine(Context ctx, String mode, String plain) throws Exception {
        if(mode.equals(BARQ))return barq(ctx,plain);
        org.pbt.fasih.RawiBridge.Result r=org.pbt.fasih.RawiBridge.run(ctx,plain,mode.equals(COMBINED));
        if(r==null)return mode.equals(COMBINED)?barq(ctx,plain):null;
        if(!mode.equals(COMBINED))return r.text;
        String bar=barq(ctx,plain);
        if(bar==null||merge(plain,bar)==null)return r.text;
        String[] p=plain.split(" ",-1), ra=r.text.split(" ",-1), ba=bar.split(" ",-1);
        if(p.length!=ra.length||p.length!=ba.length)return r.text;
        StringBuilder out=new StringBuilder();int pos=0;
        for(int k=0;k<p.length;k++){
            float min=1;int arabic=0;
            for(int n=0;n<p[k].length();n++)if(isArabic(p[k].charAt(n))){min=Math.min(min,r.confidence[pos+n]);arabic++;}
            if(k!=0)out.append(' ');
            out.append(arabic>=2&&min<0.75f?ba[k]:ra[k]);pos+=p[k].length()+1;
        }
        return out.toString();
    }

    // ---- Barq ----
    private static synchronized String barq(Context ctx, String plain) throws Exception {
        if (barqFailed) return null;
        try {
            if (barq == null || !barq.isOpen()) barq = com.planetblindtech.barq.barq.fromAssets(ctx.getApplicationContext());
            return barq.diacritize(plain);
        } catch (Throwable t) { barqFailed = true; android.util.Log.w("AFTTS", "Barq unavailable: " + t); return null; }
    }

}
