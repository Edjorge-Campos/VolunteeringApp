package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.model.ExecucaoAniversario;
import org.example.bday_bot_whatsapp.repository.ExecucaoAniversarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;

@Service
public class ExecucaoAniversarioService {

    private final ExecucaoAniversarioRepository repository;

    public ExecucaoAniversarioService(ExecucaoAniversarioRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public synchronized boolean tentarReclamarData(LocalDate data) {
        if (repository.existsById(data)) {
            return false;
        }

        repository.saveAndFlush(new ExecucaoAniversario(data, "EM_EXECUCAO", Instant.now(), null));
        return true;
    }

    @Transactional
    public void concluir(LocalDate data, String estado, String detalhe) {
        ExecucaoAniversario execucao = repository.findById(data)
                .orElseThrow(() -> new IllegalStateException("Execução diária não encontrada: " + data));
        execucao.concluir(estado, detalhe);
        repository.save(execucao);
    }
}
