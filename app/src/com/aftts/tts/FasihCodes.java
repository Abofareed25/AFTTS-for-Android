package com.aftts.tts;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Codes and dial-pad numbers, ported from Fasih 1.2 (AddonNumbers, GPL-3.0-or-later): after رمز، كود، كلمة المرور،
 * PIN or OTP a run of digits is said one digit at a time, and inside the run the names lose the h people do not say
 * («سَبْعَ تِسْعَ»). Star and hash in service codes are named too, so *100# is not read as "star one hundred".
 */
final class FasihCodes {
    private FasihCodes() {
    }

    private static final Map<Character, String> DIGIT_NAMES = new HashMap<>();

    static {
        String[] names = {"صِفْرْ", "وَاحِدْ", "اِثْنَانْ", "ثَلَاثَهْ", "أَرْبَعَهْ", "خَمْسَهْ", "سِتَّهْ", "سَبْعَهْ", "ثَمَانِيَهْ", "تِسْعَهْ"};
        for (int i = 0; i < 10; i++) DIGIT_NAMES.put((char) ('0' + i), names[i]);
    }

    private static final Pattern MARKS = Pattern.compile("[\u064B-\u0652\u0670]");

    private static String insideRun(String name) {
        return name.endsWith("\u0647\u0652") ? name.substring(0, name.length() - 2) : name;
    }

    /** A run of digits read one by one, the last one in its pausal form. */
    static String spellDigits(String digits) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0) b.append(' ');
            char c = digits.charAt(i);
            String n = DIGIT_NAMES.get(c);
            b.append(n == null ? String.valueOf(c) : i + 1 < digits.length() ? insideRun(n) : n);
        }
        return b.toString();
    }

    private static String ascii(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') b.append((char) ('0' + (c - '\u0660')));
            else if (c >= '\u06F0' && c <= '\u06F9') b.append((char) ('0' + (c - '\u06F0')));
            else b.append(c);
        }
        return b.toString();
    }

    private static final Pattern CODE = Pattern.compile(
            "((?:رمز|الرمز|كود|الكود|رقم الهاتف|رقم الجوال|رقم الموبايل|الهاتف|هاتف|جوال|موبايل|رقم الحساب|رمز التحقق|"
                    + "كلمة المرور|الرقم السري|PIN|OTP|code)(?:\\s+الخاص بك)?(?:\\s+هو)?\\s*:?\\s*)(\\d[\\d\\s-]{2,}\\d)");
    private static final Pattern NON_DIGIT = Pattern.compile("\\D");

    /** Service codes such as *100# or *888*2#: the digits are said one by one and the star and hash are named. */
    private static final Pattern DIAL = Pattern.compile("(?<![\\d*#])(\\*{1,2})([0-9\\u0660-\\u0669]{1,6}(?:\\*[0-9\\u0660-\\u0669]{1,6})*)(#)");

    static String apply(String text) {
        if (text == null || text.isEmpty()) return text;
        Matcher d = DIAL.matcher(text);
        if (d.find()) {
            StringBuffer out = new StringBuffer();
            do {
                StringBuilder b = new StringBuilder("نجمة ");
                String body = ascii(d.group(2));
                String[] parts = body.split("\\*");
                for (int i = 0; i < parts.length; i++) {
                    if (i > 0) b.append(" نجمة ");
                    b.append(spellDigits(parts[i]));
                }
                b.append(" مربع");
                d.appendReplacement(out, Matcher.quoteReplacement(b.toString()));
            } while (d.find());
            d.appendTail(out);
            text = out.toString();
        }
        Matcher m = CODE.matcher(text);
        if (!m.find()) return text;
        StringBuffer out = new StringBuffer();
        do {
            String digits = NON_DIGIT.matcher(ascii(m.group(2))).replaceAll("");
            m.appendReplacement(out, Matcher.quoteReplacement(m.group(1) + spellDigits(digits)));
        } while (m.find());
        m.appendTail(out);
        return out.toString();
    }
}
