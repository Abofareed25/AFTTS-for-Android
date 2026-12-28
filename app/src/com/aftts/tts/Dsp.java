package com.aftts.tts;

/** Small audio helpers: gain, pitch by resampling, tempo by WSOLA. 16-bit mono little-endian PCM. */
public class Dsp {
    public static class Resampler {
        private final double ratio;
        private double pos = 0;
        private short carry;
        private boolean has = false;
        public Resampler(double ratio) { this.ratio = ratio; }
        public short[] process(short[] in) {
            if (in.length == 0) return in;
            int off = has ? 1 : 0;
            short[] s = new short[in.length + off];
            if (has) s[0] = carry;
            System.arraycopy(in, 0, s, off, in.length);
            int n = s.length;
            short[] out = new short[(int) (n / ratio) + 4];
            int k = 0;
            while (pos + 1 < n && k < out.length) {
                int i = (int) pos;
                double f = pos - i;
                out[k++] = (short) Math.round(s[i] * (1 - f) + s[i + 1] * f);
                pos += ratio;
            }
            pos -= (n - 1);
            carry = s[n - 1];
            has = true;
            short[] r = new short[k];
            System.arraycopy(out, 0, r, 0, k);
            return r;
        }
    }

    public static short[] toShorts(byte[] b, int off, int len) {
        short[] s = new short[len / 2];
        for (int i = 0; i < s.length; i++) s[i] = (short) ((b[off + 2 * i] & 0xff) | (b[off + 2 * i + 1] << 8));
        return s;
    }

    public static byte[] toBytes(short[] s, float gain) {
        // A gain above 1 lifts the engine's silent tail too (dither and any DC offset), which is heard
        // as a hiss or a tick just as the reading ends. Anything that quiet is silence: keep it at zero.
        final int gate = gain > 1f ? 64 : 0;
        byte[] b = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            int raw = s[i];
            if (gate > 0 && raw > -gate && raw < gate) { b[2 * i] = 0; b[2 * i + 1] = 0; continue; }
            int v = Math.round(raw * gain);
            if (v > 32767) v = 32767; else if (v < -32768) v = -32768;
            b[2 * i] = (byte) v;
            b[2 * i + 1] = (byte) (v >> 8);
        }
        return b;
    }

    /** Change tempo without changing pitch. t > 1 is faster. */
    public static short[] stretch(short[] x, double t) {
        if (Math.abs(t - 1) < 0.005 || x.length < 4096) return x; // 1 slider point is 2%, so act on it
        final int w = 1024, hs = 512, tol = 256;
        int outLen = (int) (x.length / t) + 2 * w;
        float[] out = new float[outLen], norm = new float[outLen];
        float[] win = new float[w];
        for (int i = 0; i < w; i++) win[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / w));
        int prev = 0;
        for (int k = 0; ; k++) {
            int op = k * hs;
            if (op + w > outLen) break;
            int target = (int) (k * hs * t);
            if (target > x.length - w) break;
            int pos = 0;
            if (k > 0) {
                int ref = prev + hs;
                int lo = Math.max(0, target - tol), hi = Math.min(x.length - w, target + tol);
                double best = -1e30;
                pos = Math.max(lo, Math.min(hi, target));
                for (int p = lo; p <= hi; p += 2) {
                    double c = 0;
                    for (int i = 0; i < hs; i += 2) c += (double) x[ref + i] * x[p + i];
                    if (c > best) { best = c; pos = p; }
                }
            }
            for (int i = 0; i < w; i++) { out[op + i] += x[pos + i] * win[i]; norm[op + i] += win[i]; }
            prev = pos;
        }
        int n = Math.min(outLen, (int) (x.length / t));
        short[] r = new short[n];
        for (int i = 0; i < n; i++) {
            float v = norm[i] > 1e-3f ? out[i] / norm[i] : out[i];
            r[i] = (short) Math.max(-32768, Math.min(32767, Math.round(v)));
        }
        // The two ends are covered by fewer windows, so their level jumps instead of following the
        // speech: that step is the tick and the hiss heard after the last word. Ramp both ends to
        // silence, which is what the ear expects at the start and the end of a reading anyway.
        int fi = Math.min(n / 2, 72);    // about 3 ms at 24 kHz
        int fo = Math.min(n / 2, 240);   // about 10 ms at 24 kHz
        for (int i = 0; i < fi; i++) r[i] = (short) Math.round(r[i] * (i / (double) fi));
        for (int i = 0; i < fo; i++) {
            int idx = n - 1 - i;
            r[idx] = (short) Math.round(r[idx] * (i / (double) fo));
        }
        return r;
    }
}
