package com.k2fsa.sherpa.onnx;

public class LibraryLoader {
    private static boolean isLoaded = false;
    public static synchronized void setAutoLoadEnabled(boolean enabled) {}
    static synchronized void maybeLoad() {
        if (!isLoaded) {
            System.loadLibrary("sherpa-onnx-jni");
            isLoaded = true;
        }
    }
}
