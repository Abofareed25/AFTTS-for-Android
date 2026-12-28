package com.aftts.tts;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pausal endings for Arabic, ported from Fasih 1.2 (AddonText.waqfWord / pausalEnding / lightCase, GPL-3.0-or-later,
 * github.com/PlanetBlindTech/Fasih-Android). A word at the end of a sentence, or before a comma, a colon or a bracket,
 * is said in its pausal form: the case ending goes, a final ta marbuta is said as h, and a fathatan is carried by an
 * alif. That is how Fasih's own voices pause, and it applies to every Arabic voice here because it runs on the text.
 */
public final class FasihWaqf {
    private static final String MARKS = "\u064B-\u0652\u0670";
    private static final String LET = "\u0621-\u063A\u0641-\u064A\u0671\u067E\u0686\u0698\u06A4\u06A8\u06AF\u06A9\u06CC";

    private static final Pattern END = Pattern.compile(
            "([" + LET + "\u0671][" + LET + "\u0671" + MARKS + "]*)(?=\\s*[)\\]}\"\u00BB\u201D']*\\s*(?:[.!?\u061F\u06D4\n]"
                    + "|[,\u060C\u061B;:!\\-_\u2026]*\\s*$))");
    private static final Pattern END_INSIDE = Pattern.compile(
            "([" + LET + "\u0671][" + LET + "\u0671" + MARKS + "]*)(?=\\s*[.!?\u061F\u06D4\n])");
    private static final Pattern PHRASE_END = Pattern.compile(
            "([" + LET + "\u0671][" + LET + "\u0671" + MARKS + "]*)(?=\\s*[,:\u060C\u061B;])");

    private static final Pattern TAN_FATH_ALIF_END = Pattern.compile("(\u064B(\u0651?)\u0627|\u0627\u064B)$");
    private static final Pattern TAN_FATH_YA_END = Pattern.compile("(\u064B(\u0651?)\u0649|\u0649\u064B)$");
    private static final Pattern TA_MARBUTA_END = Pattern.compile("\u0629[" + MARKS + "]*$");
    private static final Pattern FINAL_MARKS = Pattern.compile("[" + MARKS + "]+$");
    private static final Pattern VOWEL_OR_TANWEEN = Pattern.compile("[\u064B-\u0650]");
    private static final Pattern MARKS_ONLY = Pattern.compile("[" + MARKS + "]");

    private FasihWaqf() {
    }

    /** One word in its pausal form; the final fatha of اللَّهُمَّ belongs to the word, not to a case ending. */
    public static String word(String w) {
        if ("\u0627\u0644\u0644\u0647\u0645".equals(MARKS_ONLY.matcher(w).replaceAll(""))) return w;
        Matcher m = TAN_FATH_ALIF_END.matcher(w);
        if (m.find()) return w.substring(0, m.start()) + (m.group(2) != null ? m.group(2) : "") + "\u064E\u0627";
        m = TAN_FATH_YA_END.matcher(w);
        if (m.find()) return w.substring(0, m.start()) + (m.group(2) != null ? m.group(2) : "") + "\u064E\u0649";
        m = TA_MARBUTA_END.matcher(w);
        if (m.find()) return w.substring(0, m.start()) + "\u0629";
        m = FINAL_MARKS.matcher(w);
        if (m.find()) return w.substring(0, m.start()) + VOWEL_OR_TANWEEN.matcher(m.group()).replaceAll("");
        return w;
    }

    private static String all(Pattern p, String text) {
        Matcher m = p.matcher(text);
        if (!m.find()) return text;
        StringBuffer sb = new StringBuffer();
        do {
            m.appendReplacement(sb, Matcher.quoteReplacement(word(m.group(1))));
        } while (m.find());
        m.appendTail(sb);
        return sb.toString();
    }

    /** The text with every pause position in its pausal form: sentence ends, and the word before , : ; and brackets. */
    static String apply(String text) {
        if (text == null || text.isEmpty()) return text;
        text = all(END, text);
        text = all(END_INSIDE, text);
        return all(PHRASE_END, text);
    }
}
