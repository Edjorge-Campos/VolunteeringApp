package com.example.primeiraapp.ui;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Aplica automaticamente margens seguras para a barra de estado, recorte de câmara
 * (display cutout), barra de navegação e teclado (IME), garantindo que o conteúdo
 * nunca fica colado ou sobreposto às extremidades do ecrã (incluindo Android 15+).
 */
public final class SystemBarInsetsHelper {

    private SystemBarInsetsHelper() {
    }

    public static void apply(Activity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) {
            return;
        }
        View root = content.getChildAt(0);
        if (root instanceof ViewGroup) {
            ((ViewGroup) root).setClipToPadding(false);
        }

        final int initialLeft = root.getPaddingLeft();
        final int initialTop = root.getPaddingTop();
        final int initialRight = root.getPaddingRight();
        final int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            int bottomInset = Math.max(bars.bottom, ime.bottom);

            v.setPadding(
                    initialLeft + bars.left,
                    initialTop + bars.top,
                    initialRight + bars.right,
                    initialBottom + bottomInset
            );
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }
}
