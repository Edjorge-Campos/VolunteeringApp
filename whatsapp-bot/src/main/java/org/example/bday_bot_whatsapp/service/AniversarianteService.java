package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.model.Aniversariante;
import org.example.bday_bot_whatsapp.repository.AniversarianteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AniversarianteService {

    private final AniversarianteRepository repository;

    public AniversarianteService(AniversarianteRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Aniversariante registarOuAtualizar(String whatsappId, String nome, int dia, int mes) {
        validarData(dia, mes);

        Aniversariante aniversariante = repository.findById(whatsappId)
                .orElseGet(() -> new Aniversariante(whatsappId, nome, dia, mes));

        if (!nome.equals(aniversariante.getNome())
                || dia != aniversariante.getDia()
                || mes != aniversariante.getMes()) {
            aniversariante.atualizar(nome, dia, mes);
        }

        return repository.save(aniversariante);
    }

    @Transactional
    public void substituirTodos(List<Aniversariante> aniversariantes) {
        Set<String> whatsappIds = new HashSet<>();
        for (Aniversariante aniversariante : aniversariantes) {
            validarData(aniversariante.getDia(), aniversariante.getMes());
            if (aniversariante.getWhatsappId() == null || aniversariante.getWhatsappId().isBlank()) {
                throw new IllegalArgumentException("O ID WhatsApp de cada aniversariante é obrigatório.");
            }
            if (aniversariante.getNome() == null || aniversariante.getNome().isBlank()) {
                throw new IllegalArgumentException("O nome de cada aniversariante é obrigatório.");
            }
            if (!whatsappIds.add(aniversariante.getWhatsappId())) {
                throw new IllegalArgumentException(
                        "ID WhatsApp duplicado na lista de aniversários: " + aniversariante.getWhatsappId()
                );
            }
        }

        repository.deleteAllInBatch();
        repository.saveAll(aniversariantes);
    }

    @Transactional(readOnly = true)
    public List<Aniversariante> encontrarPorData(int dia, int mes) {
        return repository.findByDiaAndMes(dia, mes);
    }

    private void validarData(int dia, int mes) {
        try {
            LocalDate.of(2000, mes, dia);
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException("Data de aniversário inválida.", exception);
        }
    }
}
