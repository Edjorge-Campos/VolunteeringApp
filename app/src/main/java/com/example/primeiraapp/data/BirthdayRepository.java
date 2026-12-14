package com.example.primeiraapp.data;

import com.example.primeiraapp.domain.BirthdayValidator;
import com.example.primeiraapp.model.Birthday;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BirthdayRepository {

    public static final String COLLECTION_ANIVERSARIOS = "aniversarios";

    private final FirebaseFirestore firestore;

    public BirthdayRepository() {
        this(FirebaseFirestore.getInstance());
    }

    BirthdayRepository(FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    public void carregarAniversarios(BirthdayCallback callback) {
        firestore.collection(COLLECTION_ANIVERSARIOS)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Birthday> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        Birthday birthday = doc.toObject(Birthday.class);
                        if (birthday != null) {
                            birthday.setId(doc.getId());
                            list.add(birthday);
                        }
                    }
                    list.sort(Comparator.comparingInt(Birthday::getMes)
                            .thenComparingInt(Birthday::getDia)
                            .thenComparing(b -> b.getNome() == null ? "" : b.getNome(), String.CASE_INSENSITIVE_ORDER));
                    callback.onSuccess(list);
                })
                .addOnFailureListener(callback::onError);
    }

    public Task<DocumentReference> adicionarAniversario(
            BirthdayValidator.ParsedBirthdayInput input,
            String createdByUid
    ) {
        if (createdByUid == null || createdByUid.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Sessão inválida. Inicie sessão primeiro."));
        }

        Map<String, Object> payload = buildPayload(input, true, createdByUid);
        return firestore.collection(COLLECTION_ANIVERSARIOS).add(payload);
    }

    public Task<Void> atualizarEstado(Birthday birthday, boolean ativo) {
        if (birthday == null || birthday.getId() == null || birthday.getId().trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Aniversário inválido."));
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("nome", birthday.getNome());
        payload.put("telefone", birthday.getTelefone() == null ? "" : birthday.getTelefone());
        payload.put("whatsappId", birthday.getWhatsappId());
        payload.put("dia", birthday.getDia());
        payload.put("mes", birthday.getMes());
        payload.put("ativo", ativo);
        payload.put("createdBy", birthday.getCreatedBy());
        payload.put("updatedAt", FieldValue.serverTimestamp());

        return firestore.collection(COLLECTION_ANIVERSARIOS)
                .document(birthday.getId())
                .set(payload);
    }

    public Task<Void> removerAniversario(String birthdayId) {
        if (birthdayId == null || birthdayId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("ID de aniversário inválido."));
        }

        return firestore.collection(COLLECTION_ANIVERSARIOS)
                .document(birthdayId)
                .delete();
    }

    public Map<String, Object> buildPayload(
            BirthdayValidator.ParsedBirthdayInput input,
            boolean ativo,
            String createdByUid
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("nome", input.getNome());
        payload.put("telefone", input.getTelefone());
        payload.put("whatsappId", input.getWhatsappId());
        payload.put("dia", input.getDia());
        payload.put("mes", input.getMes());
        payload.put("ativo", ativo);
        payload.put("createdBy", createdByUid);
        payload.put("updatedAt", FieldValue.serverTimestamp());
        return payload;
    }
}
