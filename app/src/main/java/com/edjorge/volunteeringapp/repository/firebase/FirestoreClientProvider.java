package com.edjorge.volunteeringapp.repository.firebase;

import com.edjorge.volunteeringapp.util.AppLogger;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.MemoryCacheSettings;
import com.google.firebase.firestore.MemoryLruGcSettings;

// Uses an in-memory cache so we can drop cached data cleanly on sign-out.
public final class FirestoreClientProvider {

    private static final String TAG = "FirestoreClientProvider";
    private static boolean configured = false;

    private FirestoreClientProvider() {
    }

    public static synchronized FirebaseFirestore getInstance() {
        FirebaseFirestore instance = FirebaseFirestore.getInstance();
        if (!configured) {
            try {
                MemoryCacheSettings memoryCache = MemoryCacheSettings.newBuilder()
                        .setGcSettings(MemoryLruGcSettings.newBuilder().build())
                        .build();
                FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(memoryCache)
                        .build();
                instance.setFirestoreSettings(settings);
            } catch (IllegalStateException alreadyStarted) {
                AppLogger.w(TAG, "Firestore já inicializado anteriormente na sessão", alreadyStarted);
            }
            configured = true;
        }
        return instance;
    }

    public static synchronized void clearSessionCache() {
        FirebaseFirestore instance = FirebaseFirestore.getInstance();
        configured = false;
        instance.terminate()
                .addOnCompleteListener(task -> instance.clearPersistence());
    }
}
