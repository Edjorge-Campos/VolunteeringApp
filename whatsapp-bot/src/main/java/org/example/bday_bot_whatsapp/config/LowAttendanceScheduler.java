package org.example.bday_bot_whatsapp.config;

import com.google.cloud.firestore.Firestore;
import org.example.bday_bot_whatsapp.service.ExecucaoAlertaTurnosService;
import org.example.bday_bot_whatsapp.service.FirestoreShiftAttendanceService;
import org.example.bday_bot_whatsapp.service.FirestoreShiftAttendanceService.ShiftAttendanceSummary;
import org.example.bday_bot_whatsapp.service.WahaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
@ConditionalOnBean(Firestore.class)
@ConditionalOnProperty(name = "app.shift-alert.enabled", havingValue = "true", matchIfMissing = true)
public class LowAttendanceScheduler {

    private static final Logger log = LoggerFactory.getLogger(LowAttendanceScheduler.class);
    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final FirestoreShiftAttendanceService attendanceService;
    private final ExecucaoAlertaTurnosService execucaoService;
    private final WahaService wahaService;
    private final ZoneId zoneId;
    private final LocalTime retryStartTime;
    private final int minVolunteers;

    public LowAttendanceScheduler(
            FirestoreShiftAttendanceService attendanceService,
            ExecucaoAlertaTurnosService execucaoService,
            WahaService wahaService,
            @Value("${app.time-zone:Europe/Lisbon}") String timeZone,
            @Value("${app.shift-alert.retry-start-time:16:00}") String retryStartTime,
            @Value("${app.shift-alert.min-volunteers:3}") int minVolunteers
    ) {
        this.attendanceService = attendanceService;
        this.execucaoService = execucaoService;
        this.wahaService = wahaService;
        this.zoneId = ZoneId.of(timeZone);
        this.retryStartTime = LocalTime.parse(retryStartTime);
        this.minVolunteers = minVolunteers;
    }

    @Scheduled(cron = "${app.shift-alert.cron:0 0 16 * * *}", zone = "${app.time-zone:Europe/Lisbon}")
    public void verificarTurnosComPoucosMembros() {
        executarVerificacao(LocalDate.now(zoneId));
    }

    @Scheduled(fixedDelayString = "${app.shift-alert.retry-check-interval-ms:60000}")
    public void recuperarExecucaoDiaria() {
        LocalDateTime agora = LocalDateTime.now(zoneId);
        if (!agora.toLocalTime().isBefore(retryStartTime)) {
            executarVerificacao(agora.toLocalDate());
        }
    }

    public void executarVerificacao(LocalDate hoje) {
        if (!execucaoService.tentarReclamarData(hoje)) {
            log.info("A verificação de turnos de {} já foi iniciada.", hoje);
            return;
        }

        boolean envioIniciado = false;
        try {
            List<ShiftAttendanceSummary> turnos = attendanceService.encontrarTurnosAbertosComInscritos(hoje);
            if (turnos.isEmpty()) {
                execucaoService.concluir(hoje, "SEM_TURNOS", null);
                attendanceService.registarLogAlerta(hoje, "SEM_TURNOS", 0, null);
                log.info("Não há turnos abertos para {}.", hoje);
                return;
            }

            List<ShiftAttendanceSummary> turnosEmAlerta = turnos.stream()
                    .filter(turno -> turno.confirmedCount() < minVolunteers)
                    .toList();

            if (turnosEmAlerta.isEmpty()) {
                execucaoService.concluir(hoje, "TODOS_COMPLETOS", null);
                attendanceService.registarLogAlerta(hoje, "TODOS_COMPLETOS", 0, null);
                log.info("Todos os turnos de {} têm pelo menos {} voluntários.", hoje, minVolunteers);
                return;
            }

            String mensagem = formatarMensagemAlerta(hoje, turnosEmAlerta, minVolunteers);
            execucaoService.marcarEnvioIniciado(hoje);
            envioIniciado = true;
            wahaService.enviarMensagem(mensagem, List.of());

            execucaoService.concluir(hoje, "ENVIADO", null);
            attendanceService.registarLogAlerta(hoje, "ENVIADO", turnosEmAlerta.size(), null);
            log.info("Alerta de poucos voluntários enviado para {} turno(s) em {}.", turnosEmAlerta.size(), hoje);
        } catch (RuntimeException exception) {
            String erro = truncate(exception.getMessage());
            String estado = envioIniciado ? "RESULTADO_AMBIGUO" : "FALHOU";
            execucaoService.concluir(hoje, estado, erro);
            attendanceService.registarLogAlerta(hoje, estado, 0, erro);
            log.error("Falha na verificação diária de turnos para {}.", hoje, exception);
            throw exception;
        }
    }

    public static String formatarMensagemAlerta(
            LocalDate data,
            List<ShiftAttendanceSummary> turnosEmAlerta,
            int minVolunteers
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("⚠️ Atenção: poucos voluntários hoje (")
                .append(data.format(DISPLAY_DATE))
                .append(")\n");
        for (ShiftAttendanceSummary turno : turnosEmAlerta) {
            sb.append("• ")
                    .append(turno.inicio())
                    .append(" — ")
                    .append(turno.confirmedCount())
                    .append(turno.confirmedCount() == 1 ? " confirmado" : " confirmados")
                    .append(" (mínimo: ")
                    .append(minVolunteers)
                    .append(")\n");
        }
        sb.append("Se puderes ajudar, inscreve-te na VolunteeringApp.");
        return sb.toString();
    }

    private String truncate(String text) {
        if (text == null) {
            return "Erro sem mensagem";
        }
        return text.length() <= 1000 ? text : text.substring(0, 1000);
    }
}
