package com.example.primeiraapp.repository.firebase;

import com.example.primeiraapp.util.AppLogger;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.MemoryCacheSettings;
import com.google.firebase.firestore.MemoryLruGcSettings;

/**
 * Gestor seguro da instância {@link FirebaseFirestore}.
 * Configura cache apenas em memória (evitando persistir PII em SQLite não encriptado no disco)
 * e permite limpeza completa de sessão no logout sem deixar instâncias terminadas inválidas.
 */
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
