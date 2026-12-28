package com.aftts.tts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Splits text into Arabic / English / number / emoji / punctuation pieces and turns them into "chunks",
 * each chunk being text plus the voice source ("gemini" or "off:id") that should speak it.
 * Pure Java so it can be tested off-device.
 */
public class Reader {
    public static final String AUTO = "auto";
    public static final String LEVEL_ALL = "all", LEVEL_SOME = "some", LEVEL_NONE = "none";

    public static class Cfg {
        public String srcAr = "gemini", srcEn = "gemini";
        public String emoji = AUTO, number = AUTO, punct = AUTO;
        public String level = LEVEL_NONE;
        java.util.function.Function<String,String> arFasihEmoji;

        String srcFor(String lang) { return lang.equals("ar") ? srcAr : srcEn; }
        java.util.function.Function<String,String> retainedOffline = lang -> RemovedVoice.UNAVAILABLE;
        String resolve(String pref, String ctx) {
            if (RemovedVoice.OFFLINE_ONLY.equals(pref)) return retainedOffline.apply(ctx);
            return (pref == null || pref.equals(AUTO)) ? srcFor(ctx) : pref;
        }
        /** Language that words spoken by this source should be in. A chosen offline voice fixes its own language. */
        String voiceLang(String src, String ctx) {
            if (src.startsWith("off:")) {
                Catalog.Voice v = Catalog.find(src.substring(4));
                if (v != null) return v.lang.equals("ar") ? "ar" : "en";
            }
            return ctx;
        }
    }

    public static class Chunk {
        public final String src;
        public final StringBuilder text = new StringBuilder();
        Chunk(String s) { src = s; }
        public String toString() { return src + ": " + text; }
    }

    static final int LETTERS = 0, SPACE = 1, NUM = 2, EMOJI = 3, PUNCT = 4;

    static class Piece {
        int kind; String raw; String lang, dictKey; boolean spaceBefore, spaceAfter;
        Piece(int k, String r) { kind = k; raw = r; }
    }

    // ---- character classes ----
    public static boolean isArabicLetter(int c) {
        return (c >= 0x0600 && c <= 0x06FF && !isDigitAny(c) && !isArabicPunct(c)) || (c >= 0x0750 && c <= 0x077F)
                || (c >= 0x08A0 && c <= 0x08FF) || (c >= 0xFB50 && c <= 0xFDFF) || (c >= 0xFE70 && c <= 0xFEFF);
    }
    static boolean isArabicPunct(int c) {
        return c == 0x060C || c == 0x061B || c == 0x061F || c == 0x066A || c == 0x066B || c == 0x066C || c == 0x066D || c == 0x06D4
                || c == 0x0600 || c == 0x0601 || c == 0x0602 || c == 0x0603 || c == 0x0604 || c == 0x0605 || c == 0x061C || c == 0x06DD;
    }
    static boolean isDigitAny(int c) {
        return (c >= '0' && c <= '9') || (c >= 0x0660 && c <= 0x0669) || (c >= 0x06F0 && c <= 0x06F9);
    }
    static boolean isMark(int c) {
        int t = Character.getType(c);
        return t == Character.NON_SPACING_MARK || t == Character.COMBINING_SPACING_MARK || c == 0x0640;
    }
    static boolean isLatinLetter(int c) {
        return Character.isLetter(c) && !isArabicLetter(c);
    }
    static boolean isApos(int c) { return c == '\'' || c == 0x2019; }
    static boolean isSkippable(int c) {
        int t = Character.getType(c);
        return t == Character.FORMAT || t == Character.CONTROL && !Character.isWhitespace(c) || c == 0xFEFF;
    }

    // ---- pass 1: tokenize ----
    static List<Piece> tokenize(String s) {
        List<Piece> out = new ArrayList<>();
        int n = s.length();
        int i = 0;
        while (i < n) {
            int c = s.codePointAt(i);
            int len = Character.charCount(c);
            if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
                Piece last = out.isEmpty() ? null : out.get(out.size() - 1);
                if (last != null && last.kind == SPACE) { i += len; continue; }
                out.add(new Piece(SPACE, " ")); i += len; continue;
            }
            if (isSkippable(c) && !Emoji.isModifier(c)) { i += len; continue; }
            // keycap: digit/#/* + optional FE0F + 20E3
            if ((isDigitAny(c) && c < 128 || c == '#' || c == '*')) {
                int j = i + 1;
                if (j < n && s.charAt(j) == 0xFE0F) j++;
                if (j < n && s.charAt(j) == 0x20E3) {
                    Piece e=new Piece(EMOJI,"KEYCAP"+(char)c);e.dictKey=s.substring(i,j+1);out.add(e);
                    i = j + 1; continue;
                }
            }
            if (isArabicLetter(c) || (isMark(c) && !out.isEmpty() && out.get(out.size() - 1).kind == LETTERS)) {
                boolean arabicStart = isArabicLetter(c);
                int j = i;
                StringBuilder b = new StringBuilder();
                while (j < n) {
                    int d = s.codePointAt(j);
                    if (isArabicLetter(d) || isMark(d)) { b.appendCodePoint(d); j += Character.charCount(d); } else break;
                }
                if (arabicStart) { Piece p = new Piece(LETTERS, b.toString()); p.lang = "ar"; out.add(p); i = j; continue; }
                // stray mark after Latin text: append to previous piece
                out.get(out.size() - 1).raw += b; i = j; continue;
            }
            if (isLatinLetter(c)) {
                int j = i;
                StringBuilder b = new StringBuilder();
                while (j < n) {
                    int d = s.codePointAt(j);
                    int dl = Character.charCount(d);
                    if (isLatinLetter(d) || isMark(d) && !isArabicLetter(d)) { b.appendCodePoint(d); j += dl; }
                    else if (isApos(d) && j + dl < n && isLatinLetter(s.codePointAt(j + dl)) && b.length() > 0) { b.append('\''); j += dl; }
                    else break;
                }
                Piece p = new Piece(LETTERS, b.toString()); p.lang = "en"; out.add(p); i = j; continue;
            }
            boolean minusNum = (c == '-' || c == 0x2212) && i + 1 < n && isDigitAny(s.charAt(i + 1))
                    && (i == 0 || Character.isWhitespace(s.charAt(i - 1)));
            if (isDigitAny(c) || minusNum) {
                int j = i;
                StringBuilder b = new StringBuilder();
                if (minusNum) { b.append('-'); j++; }
                while (j < n && isDigitAny(s.charAt(j))) b.append(s.charAt(j++));
                boolean decimal = false;
                while (j + 1 < n) {
                    char d = s.charAt(j);
                    if ((d == ',' || d == 0x066C) && !decimal && grp3(s, j + 1)) {
                        b.append(','); j++;
                        for (int k = 0; k < 3; k++) b.append(s.charAt(j++));
                        while (j < n && isDigitAny(s.charAt(j))) b.append(s.charAt(j++)); // safety, grp3 guarantees none
                    } else if ((d == '.' || d == 0x066B) && !decimal && isDigitAny(s.charAt(j + 1))) {
                        decimal = true; b.append('.'); j++;
                        while (j < n && isDigitAny(s.charAt(j))) b.append(s.charAt(j++));
                    } else break;
                }
                out.add(new Piece(NUM, b.toString())); i = j; continue;
            }
            if (Emoji.isRegional(c)) {
                int j = i + len;
                if (j < n && Emoji.isRegional(s.codePointAt(j))) {
                    int c2 = s.codePointAt(j);
                    Piece e=new Piece(EMOJI,"FLAG"+new String(Character.toChars(c))+new String(Character.toChars(c2)));e.dictKey=s.substring(i,j+Character.charCount(c2));out.add(e);
                    i = j + Character.charCount(c2); continue;
                }
                out.add(new Piece(EMOJI, new String(Character.toChars(c)))); i += len; continue;
            }
            if (Emoji.isEmoji(c) && !(c >= 0x2768 && c <= 0x2775)) {
                StringBuilder b = new StringBuilder();
                b.appendCodePoint(c);
                int j = i + len;
                while (j < n) {
                    int d = s.codePointAt(j);
                    int dl = Character.charCount(d);
                    if (Emoji.isModifier(d) && d != 0x200D && d != 0x20E3) { j += dl; }
                    else if (d == 0x200D && j + dl < n && Emoji.isEmoji(s.codePointAt(j + dl))) {
                        int e = s.codePointAt(j + dl);
                        b.appendCodePoint(e);
                        j += dl + Character.charCount(e);
                    } else break;
                }
                Piece e=new Piece(EMOJI,b.toString());e.dictKey=s.substring(i,j);out.add(e); i = j; continue;
            }
            if (Emoji.isModifier(c)) { i += len; continue; }
            out.add(new Piece(PUNCT, new String(Character.toChars(c))));
            i += len;
        }
        // neighbour info for punctuation
        for (int k = 0; k < out.size(); k++) {
            Piece p = out.get(k);
            p.spaceBefore = k == 0 || (out.get(k - 1).kind != LETTERS && out.get(k - 1).kind != NUM);
            p.spaceAfter = k == out.size() - 1 || (out.get(k + 1).kind != LETTERS && out.get(k + 1).kind != NUM);
        }
        return out;
    }

    private static boolean grp3(String s, int j) {
        if (j + 2 >= s.length()) return false;
        for (int k = 0; k < 3; k++) if (!isDigitAny(s.charAt(j + k))) return false;
        return !(j + 3 < s.length() && isDigitAny(s.charAt(j + 3)));
    }

    // ---- pass 2: language of neutral pieces ----
    static void assignLang(List<Piece> ps, String hint) {
        String prev = null;
        for (Piece p : ps) {
            if (p.kind == LETTERS) prev = p.lang; else p.lang = prev;
        }
        String next = null;
        for (int k = ps.size() - 1; k >= 0; k--) {
            Piece p = ps.get(k);
            if (p.kind == LETTERS) next = p.lang; else if (p.lang == null) p.lang = next != null ? next : hint;
        }
    }

    // ---- punctuation names ----
    private static final Map<Integer, String[]> PN = new HashMap<>();
    private static void pn(int c, String en, String ar) { PN.put(c, new String[]{en, ar}); }
    private static final String SOME = "?!:;()[]{}\"\u00AB\u00BB\u201C\u201D\u201E@#%&+=/\\*_<>~^$\u20AC\u00A3\u00A5|\u00B0\u061F\u061B\u2026`";
    private static final String INTERNAL = ".,\u060C-\u2013\u2014'\u2019";
    static {
        pn('.', "dot", "نُقْطَةٌ"); pn(',', "comma", "فَاصِلَةٌ"); pn(0x060C, "comma", "فَاصِلَةٌ");
        pn('?', "question mark", "عَلَامَةُ اسْتِفْهَامٍ"); pn(0x061F, "question mark", "عَلَامَةُ اسْتِفْهَامٍ");
        pn('!', "exclamation mark", "عَلَامَةُ تَعَجُّبٍ"); pn(':', "colon", "نُقْطَتَانِ"); pn(';', "semicolon", "فَاصِلَةٌ مَنْقُوطَةٌ");
        pn(0x061B, "semicolon", "فَاصِلَةٌ مَنْقُوطَةٌ"); pn('-', "dash", "شَرْطَةٌ"); pn(0x2013, "dash", "شرطة"); pn(0x2014, "long dash", "شرطة طويلة");
        pn('(', "open parenthesis", "قَوْسٌ مَفْتُوحٌ"); pn(')', "close parenthesis", "قَوْسٌ مُغْلَقٌ");
        pn('[', "open bracket", "قَوْسٌ مَعْقُوفٌ مَفْتُوحٌ"); pn(']', "close bracket", "قَوْسٌ مَعْقُوفٌ مُغْلَقٌ");
        pn('{', "open brace", "حَاصِرَةٌ مَفْتُوحَةٌ"); pn('}', "close brace", "حَاصِرَةٌ مُغْلَقَةٌ");
        pn('"', "quote", "عَلَامَةُ تَنْصِيصٍ"); pn(0x201C, "open quote", "بداية اقتباس"); pn(0x201D, "close quote", "نهاية اقتباس");
        pn(0x201E, "open quote", "بداية اقتباس"); pn(0x00AB, "open quote", "فَتْحُ تَنْصِيصٍ"); pn(0x00BB, "close quote", "إِغْلَاقُ تَنْصِيصٍ");
        pn('\'', "apostrophe", "عَلَامَةُ تَنْصِيصٍ مُفْرَدَةٌ"); pn(0x2019, "apostrophe", "فاصلة عليا"); pn(0x2018, "apostrophe", "فاصلة عليا");
        pn('@', "at", "عَلَامَةُ آت"); pn('#', "hash", "مُرَبَّعٌ"); pn('%', "percent", "بِالْمِئَةِ"); pn(0x066A, "percent", "بِالْمِئَةِ");
        pn('&', "and", "عَلَامَةُ العَطْفِ"); pn('+', "plus", "زَائِدٌ"); pn('=', "equals", "يُسَاوِي"); pn('/', "slash", "شَرْطَةٌ مَائِلَةٌ");
        pn('\\', "backslash", "شرطة مائلة عكسية"); pn('*', "star", "نَجْمَةٌ"); pn('_', "underscore", "شَرْطَةٌ سُفْلِيَّةٌ");
        pn('<', "less than", "أَصْغَرُ مِنْ"); pn('>', "greater than", "أَكْبَرُ مِنْ"); pn('~', "tilde", "تِلْدَةٌ");
        pn('^', "caret", "أُسٌّ"); pn('$', "dollar", "دُولَارٌ"); pn(0x20AC, "euro", "يورو"); pn(0x00A3, "pound", "جنيه");
        pn(0x00A5, "yen", "ين"); pn('|', "vertical bar", "خَطٌّ عَمُودِيٌّ"); pn(0x00B0, "degrees", "درجة");
        pn(0x2026, "ellipsis", "ثلاث نقاط"); pn('`', "backtick", "نَبْرَةٌ حَادَّةٌ"); pn(0x2022, "bullet", "نقطة قائمة");
        pn(0x00A9, "copyright", "حقوق النشر"); pn(0x00AE, "registered", "علامة مسجلة"); pn(0x00D7, "times", "ضرب");
        pn(0x00F7, "divided by", "قسمة"); pn(0x00A7, "section sign", "علامة القسم"); pn(0x00B7, "middle dot", "نُقْطَةٌ وَسَطِيَّةٌ");
        pn(0x066D, "star", "نَجْمَةٌ"); pn(0x06D4, "dot", "نقطة");
    }

    static String punctName(int c, String lang) {
        String[] n = PN.get(c);
        if (n != null) return lang.equals("ar") ? n[1] : n[0];
        if (lang.equals("ar")) return "رمز";
        try { String g = Character.getName(c); if (g != null) return g.toLowerCase(Locale.ENGLISH); } catch (Throwable ignore) {}
        return "symbol";
    }

    static boolean readsPunct(String level, Piece p) {
        if (level.equals(LEVEL_NONE)) return false;
        int c = p.raw.codePointAt(0);
        if (level.equals(LEVEL_ALL)) return true;
        if (c < 0x10000 && SOME.indexOf(c) >= 0) return true;
        if (c < 0x10000 && INTERNAL.indexOf(c) >= 0) return !p.spaceBefore && !p.spaceAfter;
        return false;
    }

    static String emojiWords(String raw, String lang) {
        boolean ar = lang.equals("ar");
        if (raw.startsWith("KEYCAP")) return (ar ? "مفتاح " : "keycap ") + (raw.charAt(6) == '#' ? (ar ? "هاش" : "hash") : raw.charAt(6) == '*' ? (ar ? "نجمة" : "star") : Words.say(raw.substring(6), lang));
        if (raw.startsWith("FLAG")) {
            int a = raw.codePointAt(4);
            int b = raw.codePointAt(4 + Character.charCount(a));
            return Emoji.flag(a, b, lang);
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < raw.length(); ) {
            int c = raw.codePointAt(i);
            i += Character.charCount(c);
            if (b.length() > 0) b.append(' ');
            b.append(Emoji.name(c, lang));
        }
        return b.toString();
    }

    // ---- pass 3: chunks ----
    public static List<Chunk> plan(String text, String hint, Cfg cfg) {
        List<Piece> ps = tokenize(text);
        assignLang(ps, hint == null ? "en" : hint);
        List<Chunk> chunks = new ArrayList<>();
        StringBuilder pending = new StringBuilder();
        for (Piece p : ps) {
            switch (p.kind) {
                case LETTERS: add(chunks, pending, cfg.srcFor(p.lang), p.raw); break;
                case SPACE: attach(chunks, pending, " "); break;
                case NUM: {
                    String src = cfg.resolve(cfg.number, p.lang);
                    add(chunks, pending, src, " " + Words.say(p.raw, cfg.voiceLang(src, p.lang)) + " ");
                    break;
                }
                case EMOJI: {
                    String src = cfg.resolve(cfg.emoji, p.lang);
                    String language=cfg.voiceLang(src,p.lang);String label=null;
                    if(language.equals("ar")&&cfg.arFasihEmoji!=null&&(src.startsWith("off:fasih-")||src.startsWith("off:cadence-")||src.startsWith("off:tinyvoca-")||src.startsWith("off:phonon-")))
                        label=cfg.arFasihEmoji.apply(p.dictKey==null?p.raw:p.dictKey);
                    add(chunks,pending,src," "+(label==null?emojiWords(p.raw,language):label)+" ");
                    break;
                }
                default: {
                    if (readsPunct(cfg.level, p)) {
                        String src = cfg.resolve(cfg.punct, p.lang);
                        add(chunks, pending, src, " " + punctName(p.raw.codePointAt(0), cfg.voiceLang(src, p.lang)) + " ");
                    } else attach(chunks, pending, p.raw);
                }
            }
        }
        List<Chunk> res = new ArrayList<>();
        for (Chunk c : chunks) {
            String t = c.text.toString().replaceAll("\\s+", " ").trim();
            boolean speakable = false;
            for (int i = 0; i < t.length(); i++) if (Character.isLetterOrDigit(t.charAt(i))) { speakable = true; break; }
            if (!speakable) continue;
            c.text.setLength(0); c.text.append(t);
            res.add(c);
        }
        return res;
    }

    private static void add(List<Chunk> chunks, StringBuilder pending, String src, String t) {
        Chunk last = chunks.isEmpty() ? null : chunks.get(chunks.size() - 1);
        if (last == null || !last.src.equals(src)) { last = new Chunk(src); chunks.add(last); }
        if (pending.length() > 0) { last.text.append(pending); pending.setLength(0); }
        last.text.append(t);
    }

    private static void attach(List<Chunk> chunks, StringBuilder pending, String t) {
        if (chunks.isEmpty()) { if (!t.equals(" ")) pending.append(t); return; }
        chunks.get(chunks.size() - 1).text.append(t);
    }
}
