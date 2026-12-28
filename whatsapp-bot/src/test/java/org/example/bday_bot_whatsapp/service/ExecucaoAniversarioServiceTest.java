package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.model.ExecucaoAniversario;
import org.example.bday_bot_whatsapp.repository.ExecucaoAniversarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExecucaoAniversarioServiceTest {

    private ExecucaoAniversarioRepository repository;
    private ExecucaoAniversarioService service;

    @BeforeEach
    void setUp() {
        repository = mock(ExecucaoAniversarioRepository.class);
        service = new ExecucaoAniversarioService(repository);
    }

    @Test
    void reivindicaNovoDiaComPrimeiraTentativa() {
        LocalDate today = LocalDate.now();
        when(repository.findByIdForUpdate(today)).thenReturn(Optional.empty());

        assertTrue(service.tentarReclamarData(today));
        verify(repository).saveAndFlush(any(ExecucaoAniversario.class));
    }

    @Test
    void voltaATentarFalhaDepoisDoBackoff() {
        LocalDate today = LocalDate.now();
        ExecucaoAniversario execution = new ExecucaoAniversario(
                today,
                "FALHOU",
                Instant.now().minusSeconds(61),
                "WAHA indisponível",
                1
        );
        when(repository.findByIdForUpdate(today)).thenReturn(Optional.of(execution));

        assertTrue(service.tentarReclamarData(today));
        assertEquals("EM_EXECUCAO", execution.getEstado());
        assertEquals(2, execution.getTentativas());
    }

    @Test
    void naoRepeteEnvioAmbiguoDepoisDoLease() {
        LocalDate today = LocalDate.now();
        ExecucaoAniversario execution = new ExecucaoAniversario(
                today,
                "ENVIANDO",
                Instant.now().minusSeconds(301),
                null,
                1
        );
        when(repository.findByIdForUpdate(today)).thenReturn(Optional.of(execution));

        assertFalse(service.tentarReclamarData(today));
        assertEquals("RESULTADO_AMBIGUO", execution.getEstado());
        verify(repository).save(execution);
    }
}
