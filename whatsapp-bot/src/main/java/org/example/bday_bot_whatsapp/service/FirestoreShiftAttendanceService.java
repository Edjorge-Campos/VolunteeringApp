package org.example.bday_bot_whatsapp.service;

import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QuerySnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;

@Service
@ConditionalOnBean(Firestore.class)
public class FirestoreShiftAttendanceService {

    private static final Logger log = LoggerFactory.getLogger(FirestoreShiftAttendanceService.class);

    public record ShiftAttendanceSummary(
            String shiftId,
            int diaDaSemana,
            String inicio,
            int confirmedCount
    ) {
    }

    private final Firestore firestore;
    private final String shiftsCollection;
    private final String alertsCollection;

    public FirestoreShiftAttendanceService(
            Firestore firestore,
            @Value("${app.firebase.shifts-collection:turnos}") String shiftsCollection,
            @Value("${app.firebase.shift-alerts-collection:whatsapp_shift_alerts}") String alertsCollection
    ) {
        this.firestore = firestore;
        this.shiftsCollection = shiftsCollection;
        this.alertsCollection = alertsCollection;
    }

    public List<ShiftAttendanceSummary> encontrarTurnosAbertosComInscritos(LocalDate data) {
        int weekdayValue = data.getDayOfWeek().getValue();
        String isoDate = data.toString();

        try {
            QuerySnapshot shiftsSnapshot = firestore.collection(shiftsCollection)
                    .whereEqualTo("DiaDaSemana", weekdayValue)
                    .whereEqualTo("Status", "open")
                    .get()
                    .get();

            List<ShiftAttendanceSummary> result = new ArrayList<>();
            for (DocumentSnapshot shiftDoc : shiftsSnapshot.getDocuments()) {
                DocumentReference shiftRef = shiftDoc.getReference();
                QuerySnapshot signupsSnapshot = shiftRef.collection("signups").get().get();
                Set<String> signupIds = new HashSet<>();
                for (DocumentSnapshot signupDoc : signupsSnapshot.getDocuments()) {
                    String uid = signupDoc.getString("userId");
                    if (uid == null || uid.isBlank()) {
                        uid = signupDoc.getId();
                    }
                    if (uid != null && !uid.isBlank()) {
                        signupIds.add(uid.trim());
                    }
                }

                QuerySnapshot absencesSnapshot = shiftRef.collection("absences")
                        .whereEqualTo("date", isoDate)
                        .get()
                        .get();
                Set<String> absentIds = new HashSet<>();
                for (DocumentSnapshot absenceDoc : absencesSnapshot.getDocuments()) {
                    String uid = absenceDoc.getString("userId");
                    if (uid != null && !uid.isBlank()) {
                        absentIds.add(uid.trim());
                    }
                }

                String inicio = shiftDoc.getString("Inicio");
                if (inicio == null || inicio.isBlank()) {
                    inicio = "--:--";
                }
                int confirmed = calcularConfirmados(signupIds, absentIds);
                result.add(new ShiftAttendanceSummary(shiftDoc.getId(), weekdayValue, inicio.trim(), confirmed));
            }

            result.sort(Comparator.comparing(ShiftAttendanceSummary::inicio));
            return result;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Consulta de turnos no Firestore interrompida.", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Erro ao consultar turnos no Firestore.", exception.getCause());
        }
    }

    public void registarLogAlerta(LocalDate data, String estado, int turnosEmAlerta, String detalhe) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("data", data.toString());
            payload.put("estado", estado);
            payload.put("turnosEmAlerta", turnosEmAlerta);
            payload.put("detalhe", detalhe == null ? "" : detalhe);
            payload.put("updatedAt", FieldValue.serverTimestamp());

            firestore.collection(alertsCollection)
                    .document(data.toString())
                    .set(payload)
                    .get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Registo de alerta de turnos interrompido para {}.", data, exception);
        } catch (ExecutionException exception) {
            log.warn("Não foi possível gravar alerta de turnos no Firestore para {}.", data, exception);
        }
    }

    public static int calcularConfirmados(Set<String> signupIds, Set<String> absentIds) {
        if (signupIds == null || signupIds.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (String uid : signupIds) {
            if (uid == null || uid.isBlank()) {
                continue;
            }
            if (absentIds != null && absentIds.contains(uid.trim())) {
                continue;
            }
            count++;
        }
        return count;
    }
}
