package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.model.MensagemProcessada;
import org.example.bday_bot_whatsapp.repository.MensagemProcessadaRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class MensagemProcessadaService {

    private final MensagemProcessadaRepository repository;

    public MensagemProcessadaService(MensagemProcessadaRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public boolean jaFoiProcessada(String mensagemId) {
        return repository.existsById(mensagemId);
    }

    public boolean tentarReclamar(String mensagemId) {
        try {
            repository.saveAndFlush(new MensagemProcessada(mensagemId, Instant.now()));
            return true;
        } catch (DataIntegrityViolationException exception) {
            if (repository.existsById(mensagemId)) {
                return false;
            }
            throw exception;
        }
    }

    @Transactional
    public void concluir(String mensagemId, String estado) {
        MensagemProcessada mensagem = repository.findById(mensagemId)
                .orElseThrow(() -> new IllegalStateException("Mensagem reclamada não encontrada."));
        mensagem.concluir(estado);
        repository.save(mensagem);
    }
}
