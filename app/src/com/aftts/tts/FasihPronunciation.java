package com.aftts.tts;

import java.util.regex.Pattern;

/** Shared Arabic frontend rules ported from Fasih 3.2 (GPL-3.0). */
final class FasihPronunciation {
    private static final String EDGE="[\u0621-\u0652\u0670-\u06D3A-Za-z0-9_.]";
    private static final String BOUND="(?<!"+EDGE+")";
    private static final String NUM="[0-9\u0660-\u0669\u06F0-\u06F9]";
    private static final String Q="((?<![\u0621-\u0652\u0670\u0671])[وف]?َ?أَ(?:[وفك]َ|[بل]ِ)*)";
    private static final Pattern[] A={
        Pattern.compile(Q+"هَ(?=ذ|ؤُلَ|كَذَ)"),Pattern.compile(Q+"ذَ(?=لِك)"),
        Pattern.compile("(?<![\u0621-\u064A\u0671])((?:[وفك]َ|[بل]ِ)*)هَ(?=هُنَا)"),
        Pattern.compile("(?<![\u0621-\u064A\u0671])((?:[وفك]َ|[بل]ِ|أَ)*)هَ(?=أَنَ?ذَا)"),
        Pattern.compile("(?<![\u0621-\u064A\u0671])((?:[وفك]َ|[بل]ِ)*رَحْمَ)(?=ن[\u064B-\u0650\u0652]*(?![\u0621-\u0652]))")};
    private static final String[] SAID={"$1هَا","$1ذَا","$1هَا","$1هَا","$1ا"};
    private static final Pattern[] SHORT={
        Pattern.compile(BOUND+"ج\\.\\s?م\\.\\s?ع(?![\u0621-\u0652])(?:\\.(?=\\s*[\u0621-\u064A(]))?"),
        Pattern.compile(BOUND+"ص\\.?\\s?ب\\.?(?=\\s*:?\\s*"+NUM+")"),
        Pattern.compile(BOUND+"س\\.\\s?ت\\.?(?=\\s*:?\\s*"+NUM+")"),
        Pattern.compile(BOUND+"أ\\.\\s?ش\\.\\s?أ\\.?(?=\\s|$|[،؛:!?؟)])"),
        Pattern.compile(BOUND+"أ\\.\\s?ف\\.\\s?ب\\.?(?=\\s|$|[،؛:!?؟)])"),
        Pattern.compile("((?:سنة|عام)\\s+)("+NUM+"{1,2})\\s*(?:هـ|ه)(?=\\.?(?:$|[\\s.,،؛:!?؟)\\]»]))"),
        Pattern.compile("(?<="+NUM+")(\\s*)ق\\.\\s*م(?![\u0621-\u0652])"),
        Pattern.compile("(?<="+NUM+")(\\s*)كلم(?![\u0621-\u0652])"),
        Pattern.compile("(?<="+NUM+")\\s+م\\.(?=\\s*[\u0621-\u064A])")};
    private static final String[] WORDS={"جُمْهُورِيَّةُ مِصْرَ الْعَرَبِيَّةُ","صُنْدُوق بَرِيد","سِجِلّ تِجَارِيّ","أَلِفْ شِينْ أَلِفْ","أَلِفْ فَاءْ بَاءْ","$1$2 هِجْرِيّ","$1قَبْلَ الْمِيلَاد","$1كِيلُومِتْر"," مِتْر."};
    static String before(String t){for(int i=0;i<SHORT.length;i++)t=SHORT[i].matcher(t).replaceAll(WORDS[i]);return t;}
    static String after(String t){for(int i=0;i<A.length;i++)t=A[i].matcher(t).replaceAll(SAID[i]);return t;}
}
