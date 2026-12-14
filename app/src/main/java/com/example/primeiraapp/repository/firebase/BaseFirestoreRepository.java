package com.example.primeiraapp.repository.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.primeiraapp.repository.ResultCallback;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.List;

/**
 * Classe base abstrata rasa para repositórios Cloud Firestore.
 * Centraliza a instância {@link FirebaseFirestore}, mapeamento genérico de documentos,
 * validação de identificadores e adaptação de {@link Task} para {@link ResultCallback}.
 */
public abstract class BaseFirestoreRepository {

    protected interface DocumentIdAssigner<T> {
        void assignId(T model, String documentId);
    }

    protected final FirebaseFirestore firestore;

    protected BaseFirestoreRepository() {
        this(FirebaseFirestore.getInstance());
    }

    protected BaseFirestoreRepository(@NonNull FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    protected <T> List<T> mapQuerySnapshot(
            @NonNull QuerySnapshot snapshot,
            @NonNull Class<T> modelClass,
            @Nullable DocumentIdAssigner<T> idAssigner
    ) {
        List<T> items = new ArrayList<>(snapshot.size());
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            T item = document.toObject(modelClass);
            if (item != null) {
                if (idAssigner != null) {
                    idAssigner.assignId(item, document.getId());
                }
                items.add(item);
            }
        }
        return items;
    }

    protected void forwardVoidTask(@NonNull Task<?> task, @NonNull ResultCallback<Void> callback) {
        task.addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(callback::onError);
    }

    protected static boolean isBlank(@Nullable String value) {
        return value == null || value.trim().isEmpty();
    }
}
