package com.aftts.tts;

public class TtsException extends Exception {
    public static final int NO_KEY = 1;
    public static final int NETWORK = 2;
    public static final int BAD_KEY = 3;
    public static final int QUOTA = 4;
    public static final int SERVER = 5;
    public static final int NO_VOICE = 6;
    public static final int TRANSCRIPT = 7;
    public static final int ACCESS = 8;
    public static final int MODEL = 9;
    public static final int REQUEST = 10;
    public final int code;
    public TtsException(int code, String detail) {
        super(detail);
        this.code = code;
    }
}
