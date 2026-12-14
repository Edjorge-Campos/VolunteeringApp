package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.model.MensagemProcessada;
import org.example.bday_bot_whatsapp.repository.MensagemProcessadaRepository;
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

    @Transactional
    public void marcarProcessada(String mensagemId) {
        repository.saveAndFlush(new MensagemProcessada(mensagemId, Instant.now()));
    }
}
