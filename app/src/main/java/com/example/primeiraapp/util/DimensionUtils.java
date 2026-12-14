package com.example.primeiraapp.util;

import android.content.Context;
import android.content.res.Resources;

/**
 * Conversões de dimensões independentes de densidade (dp para px).
 */
public final class DimensionUtils {

    private DimensionUtils() {
    }

    public static int dpToPx(Context context, int dp) {
        return dpToPx(context.getResources(), dp);
    }

    public static int dpToPx(Resources resources, int dp) {
        return Math.round(dp * resources.getDisplayMetrics().density);
    }
}
