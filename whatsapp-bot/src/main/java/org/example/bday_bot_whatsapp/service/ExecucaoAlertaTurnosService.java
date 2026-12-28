package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.model.ExecucaoAlertaTurnos;
import org.example.bday_bot_whatsapp.repository.ExecucaoAlertaTurnosRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

@Service
public class ExecucaoAlertaTurnosService {

    private static final Duration EXECUTION_LEASE = Duration.ofMinutes(5);
    private static final int MAX_ATTEMPTS = 4;
    private static final Set<String> TERMINAL_STATES = Set.of(
            "ENVIADO",
            "SEM_TURNOS",
            "TODOS_COMPLETOS",
            "RESULTADO_AMBIGUO"
    );

    private final ExecucaoAlertaTurnosRepository repository;

    public ExecucaoAlertaTurnosService(ExecucaoAlertaTurnosRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public boolean tentarReclamarData(LocalDate data) {
        Instant now = Instant.now();
        ExecucaoAlertaTurnos execucao = repository.findByIdForUpdate(data).orElse(null);
        if (execucao == null) {
            repository.saveAndFlush(new ExecucaoAlertaTurnos(data, "EM_EXECUCAO", now, null, 1));
            return true;
        }

        if (TERMINAL_STATES.contains(execucao.getEstado())) {
            return false;
        }

        if ("FALHOU".equals(execucao.getEstado()) && execucao.getTentativas() >= MAX_ATTEMPTS) {
            execucao.concluir("FALHOU", "Número máximo de tentativas atingido.");
            repository.save(execucao);
            return false;
        }

        if ("ENVIANDO".equals(execucao.getEstado())
                && execucao.getAtualizadaEm().plus(EXECUTION_LEASE).isBefore(now)) {
            execucao.concluir(
                    "RESULTADO_AMBIGUO",
                    "O bot parou durante o envio. Não foi repetido para evitar uma mensagem duplicada."
            );
            repository.save(execucao);
            return false;
        }

        boolean staleExecution = "EM_EXECUCAO".equals(execucao.getEstado())
                && execucao.getAtualizadaEm().plus(EXECUTION_LEASE).isBefore(now);
        boolean retryDue = "FALHOU".equals(execucao.getEstado())
                && execucao.getTentativas() < MAX_ATTEMPTS
                && execucao.getAtualizadaEm()
                        .plus(retryDelay(execucao.getTentativas()))
                        .isBefore(now);
        if (!staleExecution && !retryDue) {
            return false;
        }

        if (execucao.getTentativas() >= MAX_ATTEMPTS) {
            execucao.concluir("FALHOU", "Número máximo de tentativas atingido.");
            repository.save(execucao);
            return false;
        }

        execucao.iniciarNovaTentativa();
        repository.save(execucao);
        return true;
    }

    @Transactional
    public void marcarEnvioIniciado(LocalDate data) {
        ExecucaoAlertaTurnos execucao = repository.findByIdForUpdate(data)
                .orElseThrow(() -> new IllegalStateException("Execução diária não encontrada: " + data));
        execucao.concluir("ENVIANDO", null);
        repository.save(execucao);
    }

    @Transactional
    public void concluir(LocalDate data, String estado, String detalhe) {
        ExecucaoAlertaTurnos execucao = repository.findByIdForUpdate(data)
                .orElseThrow(() -> new IllegalStateException("Execução diária não encontrada: " + data));
        execucao.concluir(estado, detalhe);
        repository.save(execucao);
    }

    private Duration retryDelay(int completedAttempts) {
        return switch (completedAttempts) {
            case 1 -> Duration.ofMinutes(1);
            case 2 -> Duration.ofMinutes(5);
            default -> Duration.ofMinutes(15);
        };
    }
}
