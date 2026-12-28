package com.edjorge.volunteeringapp.ui.birthday;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import androidx.annotation.Nullable;

final class QrBitmapCache {

    private String lastBase64 = "";
    @Nullable
    private Bitmap lastBitmap;

    @Nullable
    Bitmap decode(@Nullable String qrBase64) {
        if (qrBase64 == null || qrBase64.isEmpty()) {
            lastBase64 = "";
            lastBitmap = null;
            return null;
        }
        if (qrBase64.equals(lastBase64) && lastBitmap != null) {
            return lastBitmap;
        }
        try {
            byte[] decoded = Base64.decode(qrBase64, Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
            if (bitmap != null) {
                lastBase64 = qrBase64;
                lastBitmap = bitmap;
                return bitmap;
            }
        } catch (IllegalArgumentException ignored) {
        }
        lastBase64 = "";
        lastBitmap = null;
        return null;
    }
}
