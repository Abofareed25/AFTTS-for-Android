package com.aftts.tts;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Times in words, ported from Fasih 1.2 (AddonNumbers, GPL-3.0-or-later): 15:30 is «الساعة الثالثة والنصف مساء»,
 * 14:45 «الساعة الثالثة إلا ربعا مساء», and «الساعة» already in the text is not said twice.
 */
final class FasihTime {
    private FasihTime() {
    }

    private static final String PERIOD_WORDS = "(?:صباحا|صباحًا|صباحاً|مساء|مساءً|مساءا|ظهرا|ظهرًا|ليلا|ليلًا|فجرا|فجرًا|عصرا|عصرًا|ص|م)(?![\\u0621-\\u064A])";
    private static final Pattern TIME = Pattern.compile(
            "(?<![\\d:])(\\d{1,2}):(\\d{2})(?::(\\d{2}))?(?![\\d:])(?:\\s*(" + PERIOD_WORDS + "))?");
    private static final Pattern CLOCK_BEFORE = Pattern.compile("(?:الساعة|ساعة|في تمام|تمام)\\s*$");
    private static final Pattern SAID_HOUR = Pattern.compile("ساعة(?:\\s+\\S+){0,2}\\s*$");

    private static String hourName(int hh) {
        return hh == 1 ? "الواحدة" : FasihDates.ordinalDef(hh, true);
    }

    private static String[] dayPart(int h) {
        if (h == 0) return new String[]{"12", "ليلا"};
        if (h < 12) return new String[]{String.valueOf(h), "صباحا"};
        if (h == 12) return new String[]{"12", "ظهرا"};
        return new String[]{String.valueOf(h - 12), "مساء"};
    }

    private static String toPhrase(int mi) {
        switch (mi) {
            case 40: return "إلا ثلثا";
            case 45: return "إلا ربعا";
            case 50: return "إلا عشر دقائق";
            case 55: return "إلا خمس دقائق";
            default: return null;
        }
    }

    private static String period(String given) {
        String g = given.trim();
        return g.equals("ص") ? "صباحا" : g.equals("م") ? "مساء" : g;
    }

    private static String clock(int h, int mi, String given, String before) {
        String to = toPhrase(mi);
        String[] dp = dayPart(to != null ? (h + 1) % 24 : h);
        int hh = Integer.parseInt(dp[0]);
        String period = dp[1];
        if (given != null) {
            period = period(given);
            if (to != null && h % 12 == 11) period = period.equals("مساء") ? "ليلا" : "ظهرا";
        }
        boolean said = SAID_HOUR.matcher(before).find();
        String base = (said ? "" : "الساعة ") + hourName(hh);
        if (to != null) {
            base += " " + to;
        } else if (mi == 15) {
            base += " والربع";
        } else if (mi == 20) {
            base += " والثلث";
        } else if (mi == 30) {
            base += " والنصف";
        } else if (mi == 1) {
            base += " ودقيقة";
        } else if (mi == 2) {
            base += " ودقيقتان";
        } else if (mi != 0) {
            base += " و" + FasihNumbers.cardinal(mi, true, false) + " " + (3 <= mi && mi <= 10 ? "دقائق" : "دقيقة");
        }
        return base + " " + period;
    }

    /** Times in Arabic text as words. A duration (1:02:15) is left to the number pass for now. */
    static String apply(String text) {
        if (text == null || text.indexOf(':') < 0) return text;
        Matcher m = TIME.matcher(text);
        if (!m.find()) return text;
        StringBuffer out = new StringBuffer();
        do {
            int h = Integer.parseInt(m.group(1));
            int mi = Integer.parseInt(m.group(2));
            if (h > 23 || mi > 59) {
                m.appendReplacement(out, Matcher.quoteReplacement(m.group()));
                continue;
            }
            String given = m.group(4);
            String before = text.substring(0, m.start());
            boolean isClock = given != null || CLOCK_BEFORE.matcher(before).find();
            if (!isClock) {
                m.appendReplacement(out, Matcher.quoteReplacement(m.group()));
                continue;
            }
            m.appendReplacement(out, Matcher.quoteReplacement(clock(h, mi, given, before)));
        } while (m.find());
        m.appendTail(out);
        return out.toString();
    }
}
