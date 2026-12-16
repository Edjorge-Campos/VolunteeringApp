package com.example.primeiraapp.util;

import android.util.Log;

/**
 * Logger defensivo centralizado: evita expor stacktraces ou identificadores internos
 * no Logcat em builds de produção e permanece seguro em testes unitários JVM.
 */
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
            // Ignorado em ambiente JVM de testes unitários sem mocks Android.
        }
    }

    public static void e(String tag, String message, Throwable error) {
        if (!debugLoggingEnabled) {
            return;
        }
        try {
            Log.e(tag, message, error);
        } catch (RuntimeException ignored) {
            // Ignorado em ambiente JVM de testes unitários sem mocks Android.
        }
    }
}
