package com.aftts.tts;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Abbreviations, ported from Fasih 1.2 (AddonNumbers, GPL-3.0-or-later): the titles and the set phrases written with
 * dots are said in full, and a year with م or هـ after it is said as ميلادي or هجري rather than as a letter.
 * The lookarounds that keep «5 د.أ» a currency and «07:02 م.» a time of day are theirs too.
 */
final class FasihAbbrev {
    private FasihAbbrev() {
    }

    private static final String[][] ABBREV = {{"أ.د", "أستاذ دكتور"}, {"ص.ب", "صندوق بريد"}, {"ق.م", "قبل الميلاد"},
            {"ب.م", "بعد الميلاد"}, {"إلخ", "إلى آخره"}, {"ا.هـ", "انتهى"}, {"د.", "دكتور"}, {"م.", "مهندس"}, {"أ.", "أستاذ"},
            {"ت.", "توفي"}, {"ولد.", "ولد"}};

    private static final String WORD = "[\u0610-\u061A\u0620-\u065F\u0660-\u0669\u0670-\u06D3\u06D5-\u06ED\u06FA-\u06FF\uFB50-\uFDFF\uFE70-\uFEFFA-Za-z0-9_]";
    private static final Pattern YEAR_AD = Pattern.compile("(?<![\\d:])(\\d{3,4})\\s*م(?=\\.?(?:$|[\\s.,،؛:!?؟)\\]»]))");
    private static final Pattern YEAR_AH = Pattern.compile("(?<![\\d:])(\\d{3,4})\\s*(?:هـ|ه)(?=\\.?(?:$|[\\s.,،؛:!?؟)\\]»]))");
    private static final Pattern YEAR_WORD = Pattern.compile("(?:عام|سنة|عامي|سنتي|العام|السنة|توفي|ولد|حوالي سنة|القرن|هـ|ميلادي|م)[\\s\\d/\u0640،(–-]*(?:و|إلى)?\\s*$");

    private static final List<Pattern> PATTERNS = new ArrayList<>();
    private static final List<String> SAID = new ArrayList<>();

    static {
        List<String[]> sorted = new ArrayList<>(Arrays.asList(ABBREV));
        sorted.sort((a, b) -> b[0].length() - a[0].length());
        for (String[] ab : sorted) {
            String esc = Pattern.quote(ab[0]);
            String pattern = ab[0].endsWith(".") && ab[0].length() == 2
                    ? "(?<!" + WORD + ")(?<!\\.)(?<![\\d\u0660-\u0669][:\u066B][\\d\u0660-\u0669]{2}[\\s\u00A0]{0,3})"
                    + "(?<!الساعة[\\s\u00A0]{1,3}[\\d\u0660-\u0669]{1,2}[\\s\u00A0]{0,3})" + esc + "(?=\\s*[\u0621-\u064A])"
                    + "(?![\u0621-\u064A](?![\u0621-\u064A\u064B-\u0652\u0640]))"
                    + "(?!\\s+(?![دم]\\.)[\u0621-\u064A]\\.)"
                    : "(?<!" + WORD + ")" + esc + (ab[0].indexOf('.') >= 0 ? "\\.?" : "") + "(?!" + WORD + ")";
            PATTERNS.add(Pattern.compile(pattern));
            SAID.add(ab[1] + " ");
        }
    }

    private static final String EDGE = "[\u0621-\u0652\u0670-\u06D3A-Za-z0-9_.]";
    private static final Pattern REPUBLIC = Pattern.compile("(?<!" + EDGE + ")ج\\.\\s?م\\.\\s?ع(?![\u0621-\u0652])(?:\\.(?=\\s*[\u0621-\u064A(]))?");
    private static final Pattern POST_BOX = Pattern.compile("(?<!" + EDGE + ")ص\\.?\\s?ب\\.?(?=\\s*:?\\s*[\\d\u0660-\u0669])");
    private static final Pattern NEWS_AGENCY = Pattern.compile("(?<!" + EDGE + ")أ\\.\\s?([شف])\\.\\s?([أب])\\.?(?=\\s|$|[،؛:!?؟)])");
    private static final Pattern BC_SPACED = Pattern.compile("(?<=[\\d\u0660-\u0669])(\\s*)ق\\.\\s+م(?![\u0621-\u0652])");
    private static final Pattern TRADE_REGISTER = Pattern.compile("(?<!" + EDGE + ")س\\.\\s?ت\\.?(?=\\s*:?\\s*[\\d\u0660-\u0669])");
    private static final Pattern SHORT_AH = Pattern.compile("((?:سنة|عام)\\s+)([\\d\u0660-\u0669]{1,2})\\s*(?:هـ|ه)(?=\\.?(?:$|[\\s.,،؛:!?؟)\\]»]))");
    private static final Pattern KILOMETRES = Pattern.compile("(?<=[\\d\u0660-\u0669])(\\s*)كلم(?![\u0621-\u0652])");

    /** The set phrases whose dots are not sentence ends, done before the text is cut into sentences. */
    static String phrasesFirst(String t) {
        if (t == null || t.isEmpty()) return t;
        t = REPUBLIC.matcher(t).replaceAll("جمهورية مصر العربية");
        t = POST_BOX.matcher(t).replaceAll("صُنْدُوق بَرِيد");
        t = NEWS_AGENCY.matcher(t).replaceAll("أ.$1.$2");
        t = BC_SPACED.matcher(t).replaceAll("$1ق.م");
        t = TRADE_REGISTER.matcher(t).replaceAll("سجل تجاري");
        t = SHORT_AH.matcher(t).replaceAll("$1$2 هجري");
        return KILOMETRES.matcher(t).replaceAll("$1كم");
    }

    static String apply(String t) {
        if (t == null || t.isEmpty()) return t;
        if (t.indexOf('.') < 0 && t.indexOf('\u0645') < 0 && t.indexOf('\u0647') < 0 && t.indexOf("\u0625\u0644\u062E") < 0) return t;
        final String years = t;
        Matcher ad = YEAR_AD.matcher(years);
        if (ad.find()) {
            StringBuffer out = new StringBuffer();
            do {
                boolean year = ad.group(1).length() == 4 || YEAR_WORD.matcher(years.substring(0, ad.start())).find();
                ad.appendReplacement(out, Matcher.quoteReplacement(ad.group(1) + (year ? " ميلادي" : " متر")));
            } while (ad.find());
            ad.appendTail(out);
            t = out.toString();
        }
        t = YEAR_AH.matcher(t).replaceAll("$1 هجري");
        for (int i = 0; i < PATTERNS.size(); i++) {
            t = PATTERNS.get(i).matcher(t).replaceAll(Matcher.quoteReplacement(SAID.get(i)));
        }
        return t;
    }
}
