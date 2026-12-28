package com.aftts.tts;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dates in words, ported from Fasih 1.2 (AddonNumbers, GPL-3.0-or-later): "22/12/2026" is read as
 * «الثاني والعشرون من ديسمبر ألفان وستة وعشرون», with the day in the oblique form after a preposition or
 * «بتاريخ», impossible dates left alone, and the Hijri date after a Gregorian one when the phone can compute it.
 */
final class FasihDates {
    /** Fasih adds the Hijri date after a Gregorian one only when its option is switched on; it is off by default. */
    private static final boolean HIJRI_AFTER_GREGORIAN = false;

    private FasihDates() {
    }

    private static final String[] MONTHS = {"", "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر",
            "أكتوبر", "نوفمبر", "ديسمبر"};
    private static final String[] HIJRI_MONTHS = {"", "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};
    private static final String[] ORD_M = {"", "الأول", "الثاني", "الثالث", "الرابع", "الخامس", "السادس", "السابع", "الثامن", "التاسع", "العاشر"};
    private static final String[] ORD_F = {"", "الأولى", "الثانية", "الثالثة", "الرابعة", "الخامسة", "السادسة", "السابعة", "الثامنة", "التاسعة", "العاشرة"};
    private static final String[] TENS = {"", "", "عشرون", "ثلاثون", "أربعون", "خمسون", "ستون", "سبعون", "ثمانون", "تسعون"};

    private static final Pattern DATE_NUMERIC = Pattern.compile(
            "(?:\\b|(?<=^[وفبلك])|(?<=[^\u0621-\u064A\\d_][وفبلك]))(\\d{1,2})[/\\-](\\d{1,2})[/\\-](\\d{2,4})\\b");
    private static final Pattern GEN_AT = Pattern.compile("([\u0621-\u064A]+)\\s*$");
    private static final Pattern GEN_TENS = Pattern.compile("(?<=ال(?:عشر|ثلاث|أربع|خمس|ست|سبع|ثمان|تسع))ون(?![\u0621-\u064A])");
    private static final Pattern DAY_OF = Pattern.compile(
            "(?<![\u0621-\u064A])[\u0648\u0641]?(?:يوم|ليلة|صباح|مساء|فجر|ظهر|عصر|نهار|بتاريخ|تاريخ|حتى|لغاية|لتاريخ|بيوم|ليوم|اعتبارا من)\\s*$");
    private static final Pattern WAW_BEFORE = Pattern.compile("(?:^|[^\u0621-\u064A])و\\s*$");

    private static final Set<String> GEN_BEFORE = new HashSet<>(Arrays.asList(
            "في من إلى الى على عن حتى منذ مذ بعد قبل خلال حوالي حوالى نحو لمدة مدة عام سنة العام السنة بين أكثر أقل أي كل "
                    .trim().split("\\s+")));

    private static boolean isGenBefore(String w) {
        if (w == null || w.isEmpty()) return false;
        if (GEN_BEFORE.contains(w)) return true;
        return w.length() > 2 && (w.charAt(0) == 'و' || w.charAt(0) == 'ف') && GEN_BEFORE.contains(w.substring(1));
    }

    private static boolean genAt(String t, int start) {
        Matcher m = GEN_AT.matcher(t.substring(0, start));
        return m.find() && isGenBefore(m.group(1));
    }

    static int daysInMonth(int mo, long y) {
        if (mo == 2) {
            boolean leap = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0;
            return leap ? 29 : 28;
        }
        return mo == 4 || mo == 6 || mo == 9 || mo == 11 ? 30 : 31;
    }

    private static String ordinalDef(long n) {
        return ordinalDef(n, false);
    }

    /** The ordinal in the masculine or the feminine: AddonNumbers.ordinalDef. */
    static String ordinalDef(long n, boolean fem) {
        String[] tbl = fem ? ORD_F : ORD_M;
        if (1 <= n && n <= 10) return tbl[(int) n];
        if (n < 20) {
            if (n == 11) return fem ? "الحادية عشرة" : "الحادي عشر";
            String u = n >= 12 ? tbl[(int) n - 10] : tbl[(int) n + 1];
            return u + (fem ? " عشرة" : " عشر");
        }
        if (n < 100) {
            int t = (int) n / 10;
            int u = (int) n % 10;
            String tens = "ال" + TENS[t];
            if (u == 0) return tens;
            String unit = u == 1 ? (fem ? "الحادية" : "الحادي") : tbl[u];
            return unit + " و" + tens;
        }
        if (n == 100) return "المئة";
        return "ال" + FasihNumbers.cardinal(n, false, false);
    }

    private static String ordinalDay(int d, boolean gen) {
        String o = ordinalDef(d);
        return gen ? GEN_TENS.matcher(o).replaceAll("ين") : o;
    }

    private static String monthSaid(String month) {
        return month.equals("صفر") ? "صَفَر" : month.replace("ذو ", "ذي ");
    }

    /** The Hijri date after a Gregorian one, by the Umm al-Qura calendar; "" when it cannot be computed. */
    private static String hijriOf(int d, int mo, long y) {
        if (!HIJRI_AFTER_GREGORIAN) return "";   // Fasih keeps this behind an option; off there too
        if (android.os.Build.VERSION.SDK_INT < 24 || y < 622 || y > 2200) return "";
        try {
            android.icu.util.GregorianCalendar g = new android.icu.util.GregorianCalendar((int) y, mo - 1, d, 12, 0);
            android.icu.util.IslamicCalendar h = new android.icu.util.IslamicCalendar();
            h.setCalculationType(android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
            h.setTimeInMillis(g.getTimeInMillis());
            int hd = h.get(android.icu.util.Calendar.DAY_OF_MONTH);
            int hm = h.get(android.icu.util.Calendar.MONTH) + 1;
            int hy = h.get(android.icu.util.Calendar.YEAR);
            if (hd < 1 || hd > 30 || hm < 1 || hm > 12 || hy < 1) return "";
            return " الموافق " + ordinalDay(hd, false) + " من " + monthSaid(HIJRI_MONTHS[hm]) + " "
                    + FasihNumbers.cardinal(hy, false, false) + " هجري";
        } catch (Throwable t) {
            return "";
        }
    }

    /** One d/m/y date in words, or null when the numbers cannot be a date. */
    private static String numericDate(int d, int mo, long y, boolean gen) {
        if (!(1 <= d && d <= 31 && 1 <= mo && mo <= 12)) return null;
        if (y < 100) y += y < 50 ? 2000 : 1900;
        if (d > daysInMonth(mo, (int) y)) return null;   // 31/02/2026 and 29/02/2025 are not dates
        return ordinalDay(d, gen) + " من " + monthSaid(MONTHS[mo]) + " " + FasihNumbers.cardinal(y, false, true) + hijriOf(d, mo, y);
    }

    /** One d/m/y date in the Hijri calendar, in words, without the Gregorian conversion. */
    private static String hijriDate(int d, int mo, long y, boolean gen) {
        if (!(1 <= d && d <= 30 && 1 <= mo && mo <= 12)) return null;
        return ordinalDay(d, gen) + " من " + monthSaid(HIJRI_MONTHS[mo]) + " " + FasihNumbers.cardinal(y, false, true) + " هجري";
    }

    /** Numeric dates in Arabic text as words. */
    static String spell(String text) {
        if (text == null || text.indexOf('/') < 0 && text.indexOf('-') < 0) return text;
        Matcher m = DATE_NUMERIC.matcher(text);
        if (!m.find()) return text;
        StringBuffer out = new StringBuffer();
        boolean lastGen = false;
        do {
            int d = Integer.parseInt(m.group(1));
            int mo = Integer.parseInt(m.group(2));
            long y = Long.parseLong(m.group(3));
            String before = text.substring(0, m.start());
            boolean gen = WAW_BEFORE.matcher(before).find() ? lastGen : genAt(text, m.start()) || DAY_OF.matcher(before).find();
            // a date written in the Hijri calendar (15/03/1447 هـ, or a year in the Hijri range) is read with its months
            String after = text.substring(m.end());
            boolean hijri = after.matches("^\\s*(?:هـ|ه\\.|هجري|هجرية).*") || (y >= 1300 && y <= 1500);
            String said = hijri ? hijriDate(d, mo, y, gen) : numericDate(d, mo, y, gen);
            if (said == null) {
                m.appendReplacement(out, Matcher.quoteReplacement(m.group()));
                continue;
            }
            lastGen = gen;
            m.appendReplacement(out, Matcher.quoteReplacement(said));
        } while (m.find());
        m.appendTail(out);
        String done = out.toString();
        for (String marker : new String[]{"هـ", "ه.", "هجري", "هجرية", "ه"}) {
            done = done.replace("هجري " + marker, "هجري").replace("هجري" + marker, "هجري");
        }
        return done;
    }
}
