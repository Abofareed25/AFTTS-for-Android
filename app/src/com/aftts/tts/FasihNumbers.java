package com.aftts.tts;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Arabic number reading, ported from Fasih 1.2 (AddonNumbers, GPL-3.0-or-later, github.com/PlanetBlindTech/Fasih-Android):
 * the same words, the same agreement with the counted noun, and the same genitive forms, so an amount reads as
 * "مئتين وخمسين دينارًا" and not "مئتان وخمسون دينار".
 *
 * <p>Digits are turned into words here, before diacritization, so the vowel-mark engine still voices them.</p>
 */
final class FasihNumbers {
    private FasihNumbers() {
    }

    private static final String[] U_M = {"صفر", "واحد", "اثنان", "ثلاثة", "أربعة", "خمسة", "ستة", "سبعة", "ثمانية", "تسعة", "عشرة"};
    private static final String[] U_F = {"صفر", "واحدة", "اثنتان", "ثلاث", "أربع", "خمس", "ست", "سبع", "ثماني", "تسع", "عشر"};
    private static final String[] TENS = {"", "", "عشرون", "ثلاثون", "أربعون", "خمسون", "ستون", "سبعون", "ثمانون", "تسعون"};
    private static final Set<String> TENS_VALUES = new HashSet<>(Arrays.asList(TENS).subList(2, 10));
    private static final String[] HUND = {"", "مئة", "مئتان", "ثلاثمئة", "أربعمئة", "خمسمئة", "ستمئة", "سبعمئة", "ثمانمئة", "تسعمئة"};
    private static final long[] SCALE_SIZE = {1_000_000_000_000L, 1_000_000_000L, 1_000_000L, 1_000L};
    private static final String[][] SCALE_WORDS = {
            {"تريليون", "تريليونان", "تريليونات", "تريليونا"},
            {"مليار", "ملياران", "مليارات", "مليارا"},
            {"مليون", "مليونان", "ملايين", "مليونا"},
            {"ألف", "ألفان", "آلاف", "ألفا"}};

    private static String below100(int n, boolean fem) {
        if (n <= 10) return (fem ? U_F : U_M)[n];
        if (n < 20) {
            int u = n - 10;
            if (u == 1) return fem ? "إحدى عشرة" : "أحد عشر";
            if (u == 2) return fem ? "اثنتا عشرة" : "اثنا عشر";
            return fem ? U_F[u] + " عشرة" : U_M[u] + " عشر";
        }
        int t = n / 10;
        int u = n % 10;
        if (u == 0) return TENS[t];
        String unit = u == 1 ? (fem ? "إحدى" : "واحد") : (fem ? U_F : U_M)[u];
        return unit + " و" + TENS[t];
    }

    private static String below1000(int n, boolean fem) {
        int h = n / 100;
        int r = n % 100;
        List<String> parts = new ArrayList<>(2);
        if (h != 0) parts.add(HUND[h]);
        if (r != 0 || h == 0) parts.add(below100(r, fem));
        return String.join(" و", parts);
    }

    /** The number in words: {@code fem} when the counted noun is feminine, {@code gen} for the genitive forms. */
    static String cardinal(long n, boolean fem, boolean gen) {
        if (n == 0) return "صفر";
        boolean neg = n < 0;
        n = Math.abs(n);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < SCALE_SIZE.length; i++) {
            long m = n / SCALE_SIZE[i];
            n = n % SCALE_SIZE[i];
            if (m == 0) continue;
            String[] w = SCALE_WORDS[i];
            if (m == 1) {
                parts.add(w[0]);
            } else if (m == 2) {
                parts.add(w[1]);
            } else {
                long r = m % 100;
                String word = 3 <= r && r <= 10 ? w[2] : (r >= 11 ? w[3] : w[0]);
                parts.add(below1000((int) m, false) + " " + word);
            }
        }
        if (n != 0) parts.add(below1000((int) n, fem));
        String out = String.join(" و", parts);
        if (gen) out = genitive(out);
        return neg ? "سالب " + out : out;
    }

    private static final Map<String, String> GEN_REP = new HashMap<>();

    static {
        String[][] r = {{"اثنان", "اثنين"}, {"اثنتان", "اثنتين"}, {"اثنا", "اثني"}, {"اثنتا", "اثنتي"}, {"مئتان", "مئتين"},
                {"ألفان", "ألفين"}, {"مليونان", "مليونين"}, {"ملياران", "مليارين"}, {"تريليونان", "تريليونين"}};
        for (String[] kv : r) GEN_REP.put(kv[0], kv[1]);
    }

    private static String genitive(String s) {
        String[] w = s.split(" ", -1);
        List<String> out = new ArrayList<>(w.length);
        for (String x : w) {
            boolean waw = x.startsWith("و") && (GEN_REP.containsKey(x.substring(1)) || TENS_VALUES.contains(x.substring(1)));
            String pre = waw ? "و" : "";
            String core = x.substring(pre.length());
            if (GEN_REP.containsKey(core)) {
                core = GEN_REP.get(core);
            } else if (TENS_VALUES.contains(core)) {
                core = core.substring(0, core.length() - 2) + "ين";
            }
            out.add(pre + core);
        }
        return String.join(" ", out);
    }

    // ---------------------------------------------------------------- nouns that decide the gender

    private static Set<String> words(String s) {
        return new HashSet<>(Arrays.asList(s.trim().split("\\s+")));
    }

    private static final Set<String> MASC_AT = words("ملفات حسابات مطارات فيديوهات مستشفيات حيوانات مشروعات منتجات مسلسلات "
            + "مليارات مستويات سجلات مجلدات مؤتمرات مكونات محركات متغيرات مخططات قطارات جنيهات دولارات "
            + "كيلومترات سنتيمترات مترات بايتات ميغابايتات جيجابايتات ميجابايتات تيرابايتات مقررات "
            + "مليمترات كيلوغرامات غرامات مليلترات لترات "
            + "مهرجانات معسكرات مختبرات مسدسات موتورات تلفزيونات تليفونات باصات أوتوبيسات بنطلونات "
            + "إعلانات حمامات نباتات ملحقات مرفقات مقترحات مواعيد");
    private static final Set<String> FEM_BROKEN = words("دقائق رسائل مدن دول نساء ليال ليالي جوائز وسائل قصص صور غرف نقاط "
            + "قطع مدارس قرى سور أعين أيد أرجل حروب شمس أنفس نفوس أرض أراض أراضي طرق مرات سنين "
            + "شقق نتائج أشجار مواد نوافذ سفن قوائم أغان أغاني أمهات قصائد جرائد صحف وظائف مزارع نسخ حصص فرص تجارب قضايا هدايا زوايا ضحايا خلايا مزايا وصايا "
            + "قطط أوراق ثمار أزهار معارك أفكار مشاكل قنابل مناطق عواصم مراحل مسائل ألعاب لعب علب جمل أسر أمم مهام فواصل عيون فتيات نظارات وثائق أسنان آذان أصابع "
            + "شبكات أدوات قلاع لوائح حقن جرع فقرات خطط غيوم بيوض دور عجائب مصائب روايات ساحات "
            + "حقائب جزر ذخائر ركائز فرائض شرائح خرائط حدائق كنائس بطاقات نجوم ثوان ثواني نواح نواحي");

    private static final Pattern NOUN_MARKS = Pattern.compile("[\u064B-\u0652\u0640]");
    private static final Pattern NOUN_VERBAL = Pattern.compile("^(?:است|ا.ت)");

    /** Whether the noun the number counts is feminine: AddonNumbers.nounGender, copied rule for rule. */
    static boolean nounGender(String word, long n) {
        String w = NOUN_MARKS.matcher(word == null ? "" : word).replaceAll("");
        if (w.startsWith("بال")) return false;              // «85 بالمئة»: not the noun the number counts
        if (w.startsWith("ال")) w = w.substring(2);
        if (w.isEmpty() || MASC_AT.contains(w)) return false;
        if (FEM_BROKEN.contains(w)) return true;
        if (w.endsWith("ات") && w.length() > 3) {
            if ((w.startsWith("ت") && w.length() >= 7) || NOUN_VERBAL.matcher(w).find()) return false;
            return true;
        }
        long r = n % 100;
        if (w.endsWith("ة")) return !(3 <= r && r <= 10);
        return false;
    }

    /** Words before which a number is in the oblique form: في، من، إلى، على، عن and the like (AddonNumbers.GEN_BEFORE). */
    private static final Set<String> GEN_BEFORE = words("في من إلى الى على عن حتى منذ مذ بعد قبل خلال حوالي حوالى نحو لمدة مدة "
            + "عام سنة العام السنة بين أكثر أقل أي كل بحوالي بنحو وفي ومن وإلى وعلى وعن وبعد وقبل وخلال وحوالي "
            + "فمن ففي لكل بكل يساوي زائد ناقص ضرب قسمة");

    // ---------------------------------------------------------------- digits in running text

    private static final Pattern DIGITS = Pattern.compile("(?<![\\d\\u0660-\\u0669])([0-9\\u0660-\\u0669][0-9\\u0660-\\u0669,\\u066C]*)"
            + "(?:\\.([0-9\\u0660-\\u0669]+))?(?![\\d\\u0660-\\u0669])");
    private static final Pattern NEXT_WORD = Pattern.compile("\\s+([\\p{IsArabic}\\u0671-\\u06D3]+)");

    private static String ascii(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') b.append((char) ('0' + (c - '\u0660')));
            else if (c == '\u066C') b.append(',');
            else b.append(c);
        }
        return b.toString();
    }

    private static final Pattern LATIN_WORD = Pattern.compile("[A-Za-z][A-Za-z0-9'\u2019._+-]*");

    /** True when the word just before or just after the digits is a Latin one. */
    private static boolean inLatinText(String text, int start, int end) {
        if (start > 0 && isLatin(text.charAt(start - 1))) return true;
        if (end < text.length() && isLatin(text.charAt(end))) return true;
        // part of a time or a ratio (15:30, 1:2): the clock pass or the engine reads it, not this one
        if (start > 0 && text.charAt(start - 1) == ':') return true;
        if (end < text.length() && text.charAt(end) == ':') return true;
        int i = start;
        while (i > 0 && Character.isWhitespace(text.charAt(i - 1))) i--;
        int wordStart = i;
        while (wordStart > 0 && !Character.isWhitespace(text.charAt(wordStart - 1))) wordStart--;
        if (i > wordStart && LATIN_WORD.matcher(text.substring(wordStart, i)).find()) return true;
        int j = end;
        while (j < text.length() && Character.isWhitespace(text.charAt(j))) j++;
        int wordEnd = j;
        while (wordEnd < text.length() && !Character.isWhitespace(text.charAt(wordEnd))) wordEnd++;
        return j < wordEnd && LATIN_WORD.matcher(text.substring(j, wordEnd)).find();
    }

    private static boolean isLatin(char c) {
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || c == '\u2019' || c == '\'';
    }

    private static final Pattern PREV_WORD = Pattern.compile("([\\p{IsArabic}\\u0671-\\u06D3]+)\\s*$");

    /** Digits in Arabic text as words, agreeing with the noun that follows and with a preposition before them. */
    static String spell(String text) {
        if (text == null || text.isEmpty()) return text;
        Matcher m = DIGITS.matcher(text);
        if (!m.find()) return text;
        StringBuffer out = new StringBuffer();
        do {
            // a number inside Latin text (iPhone 15 Pro, MP3, 5 PM) is left to the voice that reads Latin
            if (inLatinText(text, m.start(), m.end())) {
                continue;
            }
            String whole = ascii(m.group(1)).replace(",", "");
            String frac = m.group(2) == null ? null : ascii(m.group(2));
            String next = null;
            Matcher nw = NEXT_WORD.matcher(text.substring(m.end()));
            if (nw.lookingAt()) next = nw.group(1);
            Matcher pw = PREV_WORD.matcher(text.substring(0, m.start()));
            boolean gen = pw.find() && GEN_BEFORE.contains(NOUN_MARKS.matcher(pw.group(1)).replaceAll(""));
            String said;
            try {
                long n = Long.parseLong(whole);
                said = cardinal(n, nounGender(next, n), gen);
            } catch (NumberFormatException e) {
                said = whole;   // longer than a long: leave the digits to the engine
            }
            if (frac != null) {
                try {
                    said = said + " فاصلة " + cardinal(Long.parseLong(frac), false, false);
                } catch (NumberFormatException e) {
                    said = said + " فاصلة " + frac;
                }
            }
            m.appendReplacement(out, Matcher.quoteReplacement(said));
        } while (m.find());
        m.appendTail(out);
        return out.toString();
    }
}
