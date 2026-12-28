package com.aftts.tts;

import android.util.Base64;

public class B64 {
    public static byte[] decode(String s) {
        return Base64.decode(s, Base64.DEFAULT);
    }
}
