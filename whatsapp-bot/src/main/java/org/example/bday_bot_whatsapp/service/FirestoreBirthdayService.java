package org.example.bday_bot_whatsapp.service;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QuerySnapshot;
import org.example.bday_bot_whatsapp.model.Aniversariante;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

@Service
@ConditionalOnBean(Firestore.class)
public class FirestoreBirthdayService {

    private static final Logger log = LoggerFactory.getLogger(FirestoreBirthdayService.class);

    private final Firestore firestore;
    private final String birthdaysCollection;
    private final String logsCollection;

    public FirestoreBirthdayService(
            Firestore firestore,
            @Value("${app.firebase.birthdays-collection:aniversarios}") String birthdaysCollection,
            @Value("${app.firebase.logs-collection:whatsapp_logs}") String logsCollection
    ) {
        this.firestore = firestore;
        this.birthdaysCollection = birthdaysCollection;
        this.logsCollection = logsCollection;
    }

    public List<Aniversariante> encontrarPorData(int dia, int mes) {
        try {
            QuerySnapshot snapshot = firestore.collection(birthdaysCollection)
                    .whereEqualTo("dia", dia)
                    .whereEqualTo("mes", mes)
                    .whereEqualTo("ativo", true)
                    .get()
                    .get();

            List<Aniversariante> resultado = new ArrayList<>();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                Aniversariante aniversariante = mapearDocumento(doc);
                if (aniversariante != null) {
                    resultado.add(aniversariante);
                }
            }
            return resultado;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Consulta de aniversários no Firestore interrompida.", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Erro ao consultar aniversários no Firestore.", exception.getCause());
        }
    }

    public void registarLogExecucao(LocalDate data, String estado, int totalMencoes, String detalhe) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("data", data.toString());
            payload.put("estado", estado);
            payload.put("totalMencoes", totalMencoes);
            payload.put("detalhe", detalhe == null ? "" : detalhe);
            payload.put("updatedAt", FieldValue.serverTimestamp());

            firestore.collection(logsCollection)
                    .document(data.toString())
                    .set(payload)
                    .get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Registo de log no Firestore interrompido para {}.", data, exception);
        } catch (ExecutionException exception) {
            log.warn("Não foi possível gravar log de execução no Firestore para {}.", data, exception);
        }
    }

    static Aniversariante mapearDocumento(DocumentSnapshot doc) {
        String nome = doc.getString("nome");
        String whatsappId = doc.getString("whatsappId");
        String telefone = doc.getString("telefone");
        Long diaLong = doc.getLong("dia");
        Long mesLong = doc.getLong("mes");

        if (nome == null || nome.isBlank() || diaLong == null || mesLong == null) {
            return null;
        }

        String resolvedId = (whatsappId != null && !whatsappId.isBlank())
                ? whatsappId.trim()
                : normalizarTelefoneParaWhatsappId(telefone);

        if (resolvedId == null || resolvedId.isBlank()) {
            return null;
        }

        return new Aniversariante(resolvedId, nome.trim(), diaLong.intValue(), mesLong.intValue());
    }

    static String normalizarTelefoneParaWhatsappId(String telefone) {
        if (telefone == null || telefone.isBlank()) {
            return null;
        }
        String trimmed = telefone.trim();
        if (trimmed.contains("@")) {
            return trimmed;
        }
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) {
            return null;
        }
        if (digits.length() == 9) {
            digits = "351" + digits;
        }
        return digits + "@c.us";
    }
}
