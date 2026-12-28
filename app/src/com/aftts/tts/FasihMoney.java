package com.aftts.tts;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Currency signs beside an amount, ported from Fasih 1.2 (AddonNumbers, GPL-3.0-or-later). Fasih's changelog names this
 * fix: ₪50 and ₺50 used to lose the sign and read as a bare number. Here the sign becomes the currency's name after the
 * amount, which is the order Arabic says it in, and the number pass then reads the amount as words.
 */
final class FasihMoney {
    private FasihMoney() {
    }

    private static final Map<String, String> SIGN = new LinkedHashMap<>();

    static {
        String[] kv = {"\u20AA", "شيكل", "\u20BA", "ليرة تركية", "$", "دولار", "USD", "دولار", "\u00A3", "جنيه إسترليني",
                "GBP", "جنيه", "\u20AC", "يورو", "EUR", "يورو", "\u00A5", "ين", "\u20B9", "روبية", "\u20BD", "روبل",
                "\u20BF", "بيتكوين", "\u00A2", "سنت", "\uFDFC", "ريال", "\u20C1", "ريال سعودي", "SAR", "ريال",
                "AED", "درهم"};
        for (int i = 0; i < kv.length; i += 2) SIGN.put(kv[i], kv[i + 1]);
    }

    private static final String AMOUNT = "[0-9\\u0660-\\u0669][0-9\\u0660-\\u0669,\\u066C]*(?:[.\\u066B][0-9\\u0660-\\u0669]+)?";
    private static final Pattern BEFORE = Pattern.compile("(" + Pattern.quote("") + "([\\u20AA\\u20BA\\u20B9\\u20BD\\u20BF\\u00A3\\u00A5\\u00A2\\u20AC$\\uFDFC\\u20C1])\\s?(" + AMOUNT + "))");
    private static final Pattern AFTER = Pattern.compile("((" + AMOUNT + ")\\s?([\\u20AA\\u20BA\\u20B9\\u20BD\\u20BF\\u00A3\\u00A5\\u00A2\\u20AC$\\uFDFC\\u20C1]))");

    /** Sign beside an amount becomes the currency's name after it: ₪50 and 50₪ both read «50 شيكل». */
    static String apply(String text) {
        if (text == null || text.isEmpty()) return text;
        Matcher b = BEFORE.matcher(text);
        if (b.find()) {
            StringBuffer out = new StringBuffer();
            do {
                String name = SIGN.get(b.group(2));
                b.appendReplacement(out, Matcher.quoteReplacement(name == null ? b.group(1) : b.group(3) + " " + name));
            } while (b.find());
            b.appendTail(out);
            text = out.toString();
        }
        Matcher a = AFTER.matcher(text);
        if (a.find()) {
            StringBuffer out = new StringBuffer();
            do {
                String name = SIGN.get(a.group(3));
                a.appendReplacement(out, Matcher.quoteReplacement(name == null ? a.group(1) : a.group(2) + " " + name));
            } while (a.find());
            a.appendTail(out);
            text = out.toString();
        }
        return text;
    }

    /** Currencies said in two parts, with the name of the smaller unit (Fasih's moneyNoun). */
    private static final String[][] SUBUNIT = {
            {"دينار", "فلس"}, {"ريال", "هللة"}, {"دولار", "سنت"}, {"يورو", "سنت"},
            {"جنيه", "قرش"}, {"ليرة", "قرش"}, {"شيكل", "أغورة"}, {"درهم", "فلس"}};

    private static final Pattern TWO_PART = Pattern.compile(
            "([0-9\u0660-\u0669][0-9\u0660-\u0669,\u066C]*)[.\u066B]([0-9\u0660-\u0669]{2,3})\\s+"
                    + "([\u0621-\u064A]+(?:\\s+[\u0621-\u064A]+)?)");

    private static String subunitOf(String currency) {
        for (String[] pair : SUBUNIT) {
            if (currency.startsWith(pair[0])) return pair[1];
        }
        return null;
    }

    /**
     * 85.250 دينار أردني is eighty-five dinars and two hundred and fifty fils, not a decimal: the digits after the
     * point are the smaller unit, and the currency keeps the name it was written with.
     */
    static String twoPart(String text) {
        if (text == null || text.indexOf('.') < 0 && text.indexOf('\u066B') < 0) return text;
        Matcher m = TWO_PART.matcher(text);
        if (!m.find()) return text;
        StringBuffer out = new StringBuffer();
        do {
            String whole = m.group(1).replace(",", "").replace("\u066C", "");
            String frac = m.group(2);
            String currency = m.group(3).trim();
            String sub = subunitOf(currency);
            if (sub == null || frac.length() > 3) {
                m.appendReplacement(out, Matcher.quoteReplacement(m.group()));
                continue;
            }
            String head;
            if (whole.equals("1")) head = currency;
            else if (whole.equals("2")) head = currency + "ان";
            else head = whole + " " + currency;
            String said = head + " و" + frac + " " + sub;
            m.appendReplacement(out, Matcher.quoteReplacement(said));
        } while (m.find());
        m.appendTail(out);
        return out.toString();
    }
}
