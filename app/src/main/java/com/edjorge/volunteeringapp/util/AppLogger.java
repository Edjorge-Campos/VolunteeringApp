package com.edjorge.volunteeringapp.util;

import android.util.Log;

public final class AppLogger {

    private static volatile boolean debugLoggingEnabled = false;

    private AppLogger() {
    }

    public static void setDebugLoggingEnabled(boolean enabled) {
        debugLoggingEnabled = enabled;
    }

    public static void w(String tag, String message, Throwable error) {
        if (!debugLoggingEnabled) {
            return;
        }
        try {
            Log.w(tag, message, error);
        } catch (RuntimeException ignored) {
            // android.util.Log throws in plain unit tests
        }
    }

    public static void e(String tag, String message, Throwable error) {
        if (!debugLoggingEnabled) {
            return;
        }
        try {
            Log.e(tag, message, error);
        } catch (RuntimeException ignored) {
            // android.util.Log throws in plain unit tests
        }
    }
}
