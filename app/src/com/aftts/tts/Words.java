package com.aftts.tts;

/** Spells numbers out in English or Arabic (Modern Standard Arabic, masculine form). Pure Java. */
public class Words {
    private static final String[] EN_ONES = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
            "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
    private static final String[] EN_TENS = {"", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};
    private static final String[] AR_ONES = {"صفر", "واحد", "اثنان", "ثلاثة", "أربعة", "خمسة", "ستة", "سبعة", "ثمانية", "تسعة",
            "عشرة", "أحد عشر", "اثنا عشر", "ثلاثة عشر", "أربعة عشر", "خمسة عشر", "ستة عشر", "سبعة عشر", "ثمانية عشر", "تسعة عشر"};
    private static final String[] AR_TENS = {"", "", "عشرون", "ثلاثون", "أربعون", "خمسون", "ستون", "سبعون", "ثمانون", "تسعون"};
    private static final String[] AR_HUND = {"", "مائة", "مائتان", "ثلاثمائة", "أربعمائة", "خمسمائة", "ستمائة", "سبعمائة", "ثمانمائة", "تسعمائة"};

    /** Maps Arabic-Indic and Persian digits to ASCII; other characters are kept. */
    public static String asciiDigits(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x0660 && c <= 0x0669) b.append((char) ('0' + c - 0x0660));
            else if (c >= 0x06F0 && c <= 0x06F9) b.append((char) ('0' + c - 0x06F0));
            else if (c == 0x066B) b.append('.');
            else if (c == 0x066C) b.append(',');
            else b.append(c);
        }
        return b.toString();
    }

    private static String digit(char c, boolean ar) {
        int d = c - '0';
        return ar ? AR_ONES[d] : EN_ONES[d];
    }

    private static String digitByDigit(String ds, boolean ar) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < ds.length(); i++) {
            char c = ds.charAt(i);
            if (c < '0' || c > '9') continue;
            if (b.length() > 0) b.append(' ');
            b.append(digit(c, ar));
        }
        return b.toString();
    }

    /** raw may contain digits (any script), thousands separators, one decimal separator, and a leading minus. */
    public static String say(String raw, String lang) {
        boolean ar = lang.equals("ar");
        String s = asciiDigits(raw.trim());
        boolean neg = false;
        if (s.startsWith("-") || s.startsWith("\u2212")) { neg = true; s = s.substring(1); }
        String intPart = s, frac = null;
        int dot = lastDecimalDot(s);
        if (dot >= 0) { intPart = s.substring(0, dot); frac = s.substring(dot + 1); }
        boolean hadSep = intPart.indexOf(',') >= 0;
        intPart = intPart.replace(",", "");
        StringBuilder out = new StringBuilder();
        if (neg) out.append(ar ? "سالب " : "minus ");
        boolean spell = intPart.length() > 12 || (!hadSep && intPart.length() > 9) || (intPart.length() > 1 && intPart.charAt(0) == '0');
        if (intPart.isEmpty()) out.append(ar ? "صفر" : "zero");
        else if (spell) out.append(digitByDigit(intPart, ar));
        else out.append(ar ? arabic(Long.parseLong(intPart)) : english(Long.parseLong(intPart)));
        if (frac != null && !frac.isEmpty()) {
            out.append(ar ? " فاصلة " : " point ").append(digitByDigit(frac, ar));
        }
        return out.toString();
    }

    private static int lastDecimalDot(String s) {
        int d = s.lastIndexOf('.');
        return d;
    }

    public static String english(long n) {
        if (n < 20) return EN_ONES[(int) n];
        if (n < 100) return EN_TENS[(int) (n / 10)] + (n % 10 > 0 ? "-" + EN_ONES[(int) (n % 10)] : "");
        if (n < 1000) return EN_ONES[(int) (n / 100)] + " hundred" + (n % 100 > 0 ? " " + english(n % 100) : "");
        String[] names = {"thousand", "million", "billion", "trillion"};
        long[] base = {1000L, 1000000L, 1000000000L, 1000000000000L};
        for (int i = 3; i >= 0; i--) {
            if (n >= base[i]) {
                return english(n / base[i]) + " " + names[i] + (n % base[i] > 0 ? " " + english(n % base[i]) : "");
            }
        }
        return String.valueOf(n);
    }

    private static String arBelow1000(int n) {
        java.util.ArrayList<String> parts = new java.util.ArrayList<>();
        int h = n / 100, r = n % 100;
        if (h > 0) parts.add(AR_HUND[h]);
        if (r > 0) {
            if (r < 20) parts.add(AR_ONES[r]);
            else if (r % 10 == 0) parts.add(AR_TENS[r / 10]);
            else parts.add(AR_ONES[r % 10] + " و" + AR_TENS[r / 10]);
        }
        return join(parts);
    }

    private static String join(java.util.List<String> parts) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) b.append(" و");
            b.append(parts.get(i));
        }
        return b.toString();
    }

    private static String arScale(long n, String one, String two, String few, String many) {
        if (n == 1) return one;
        if (n == 2) return two;
        if (n >= 3 && n <= 10) return arBelow1000((int) n) + " " + few;
        return arBelow1000((int) n) + " " + many;
    }

    public static String arabic(long n) {
        if (n == 0) return AR_ONES[0];
        java.util.ArrayList<String> parts = new java.util.ArrayList<>();
        long billions = n / 1000000000L, millions = (n / 1000000L) % 1000, thousands = (n / 1000L) % 1000, rest = n % 1000;
        if (billions > 0) parts.add(arScale(billions, "مليار", "ملياران", "مليارات", "مليار"));
        if (millions > 0) parts.add(arScale(millions, "مليون", "مليونان", "ملايين", "مليون"));
        if (thousands > 0) parts.add(arScale(thousands, "ألف", "ألفان", "آلاف", "ألف"));
        if (rest > 0) parts.add(arBelow1000((int) rest));
        return join(parts);
    }
}
