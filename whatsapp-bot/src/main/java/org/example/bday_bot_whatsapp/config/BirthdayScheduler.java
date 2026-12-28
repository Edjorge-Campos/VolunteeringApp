package org.example.bday_bot_whatsapp.config;

import org.example.bday_bot_whatsapp.model.Aniversariante;
import org.example.bday_bot_whatsapp.service.AniversarianteService;
import org.example.bday_bot_whatsapp.service.ExecucaoAniversarioService;
import org.example.bday_bot_whatsapp.service.FirestoreBirthdayService;
import org.example.bday_bot_whatsapp.service.WahaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

@Component
public class BirthdayScheduler {

    private static final Logger log = LoggerFactory.getLogger(BirthdayScheduler.class);

    private final AniversarianteService aniversarianteService;
    private final ObjectProvider<FirestoreBirthdayService> firestoreBirthdayServiceProvider;
    private final ExecucaoAniversarioService execucaoService;
    private final WahaService wahaService;
    private final ZoneId zoneId;
    private final String birthdaySource;
    private final LocalTime retryStartTime;

    public BirthdayScheduler(
            AniversarianteService aniversarianteService,
            ObjectProvider<FirestoreBirthdayService> firestoreBirthdayServiceProvider,
            ExecucaoAniversarioService execucaoService,
            WahaService wahaService,
            @Value("${app.time-zone:Europe/Lisbon}") String timeZone,
            @Value("${app.birthdays.source:firestore}") String birthdaySource,
            @Value("${app.birthday.retry-start-time:08:00}") String retryStartTime
    ) {
        this.aniversarianteService = aniversarianteService;
        this.firestoreBirthdayServiceProvider = firestoreBirthdayServiceProvider;
        this.execucaoService = execucaoService;
        this.wahaService = wahaService;
        this.zoneId = ZoneId.of(timeZone);
        this.birthdaySource = birthdaySource;
        this.retryStartTime = LocalTime.parse(retryStartTime);
    }

    @Scheduled(cron = "${app.birthday.cron:0 0 8 * * *}", zone = "${app.time-zone:Europe/Lisbon}")
    public void verificarAniversarios() {
        executarAniversarios(LocalDate.now(zoneId));
    }

    @Scheduled(fixedDelayString = "${app.birthday.retry-check-interval-ms:60000}")
    public void recuperarExecucaoDiaria() {
        LocalDateTime agora = LocalDateTime.now(zoneId);
        if (!agora.toLocalTime().isBefore(retryStartTime)) {
            executarAniversarios(agora.toLocalDate());
        }
    }

    private void executarAniversarios(LocalDate hoje) {
        if (!execucaoService.tentarReclamarData(hoje)) {
            log.info("A verificação de aniversários de {} já foi iniciada.", hoje);
            return;
        }

        FirestoreBirthdayService firestoreService = firestoreBirthdayServiceProvider.getIfAvailable();
        boolean envioIniciado = false;

        try {
            List<Aniversariante> aniversariantes = carregarAniversariantes(hoje, firestoreService);

            if (aniversariantes.isEmpty()) {
                execucaoService.concluir(hoje, "SEM_ANIVERSARIOS", null);
                if (firestoreService != null) {
                    firestoreService.registarLogExecucao(hoje, "SEM_ANIVERSARIOS", 0, null);
                }
                log.info("Não há aniversários registados para {}.", hoje);
                return;
            }

            Set<String> participantes = wahaService.obterIdsDosParticipantesAtuais();
            WahaService.BirthdayMessage mensagem =
                    wahaService.criarMensagemDeParabens(aniversariantes, participantes);

            if (mensagem.mentions().isEmpty()) {
                execucaoService.concluir(hoje, "SEM_MEMBROS_ATUAIS", null);
                if (firestoreService != null) {
                    firestoreService.registarLogExecucao(hoje, "SEM_MEMBROS_ATUAIS", 0, null);
                }
                log.info("Os aniversariantes de {} já não pertencem ao grupo.", hoje);
                return;
            }

            execucaoService.marcarEnvioIniciado(hoje);
            envioIniciado = true;
            wahaService.enviarMensagem(mensagem.text(), mensagem.mentions());
            execucaoService.concluir(hoje, "ENVIADO", null);
            if (firestoreService != null) {
                firestoreService.registarLogExecucao(hoje, "ENVIADO", mensagem.mentions().size(), null);
            }
            log.info("Mensagem de aniversário enviada para {} participante(s).", mensagem.mentions().size());
        } catch (RuntimeException exception) {
            String erro = truncate(exception.getMessage());
            String estado = envioIniciado ? "RESULTADO_AMBIGUO" : "FALHOU";
            execucaoService.concluir(hoje, estado, erro);
            if (firestoreService != null) {
                firestoreService.registarLogExecucao(hoje, estado, 0, erro);
            }
            log.error("Falha na verificação diária de aniversários para {}.", hoje, exception);
            throw exception;
        }
    }

    private List<Aniversariante> carregarAniversariantes(LocalDate hoje, FirestoreBirthdayService firestoreService) {
        if ("firestore".equalsIgnoreCase(birthdaySource)) {
            if (firestoreService == null) {
                throw new IllegalStateException(
                        "app.birthdays.source=firestore requer app.firebase.enabled=true e credenciais Firebase válidas."
                );
            }
            return firestoreService.encontrarPorData(hoje.getDayOfMonth(), hoje.getMonthValue());
        }
        return aniversarianteService.encontrarPorData(hoje.getDayOfMonth(), hoje.getMonthValue());
    }

    private String truncate(String text) {
        if (text == null) {
            return "Erro sem mensagem";
        }
        return text.length() <= 1000 ? text : text.substring(0, 1000);
    }
}
