package com.aftts.tts;

/** Smallest content padding that makes an exact viewport-centered result reachable. */
final class CenterScroll {
    final int before, after, scrollY;
    private CenterScroll(int before,int after,int scrollY) {
        this.before=before;this.after=after;this.scrollY=scrollY;
    }
    static CenterScroll plan(int viewport,int contentHeight,int targetCenter) {
        int desired=targetCenter-viewport/2;
        int before=Math.max(0,-desired);
        int after=Math.max(0,desired+viewport-contentHeight);
        return new CenterScroll(before,after,desired+before);
    }
}
