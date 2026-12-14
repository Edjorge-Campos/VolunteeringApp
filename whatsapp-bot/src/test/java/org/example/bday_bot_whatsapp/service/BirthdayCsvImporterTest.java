package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.model.Aniversariante;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class BirthdayCsvImporterTest {

    @TempDir
    Path tempDir;

    private AniversarianteService aniversarianteService;

    @BeforeEach
    void setUp() {
        aniversarianteService = mock(AniversarianteService.class);
    }

    @Test
    void importaAniversariosEPermitePontoEVirgulaNoNomeEntreAspas() throws Exception {
        Path csv = tempDir.resolve("aniversariantes.csv");
        Files.writeString(csv, """
                whatsappId;nome;data
                351912345678@c.us;"Ana; Silva";25/04
                987654321012345@lid;João Costa;03/11
                """);

        new BirthdayCsvImporter(aniversarianteService, csv.toString()).run(null);

        verify(aniversarianteService).substituirTodos(argThat(imported -> imported.size() == 2
                && hasBirthday(imported.get(0), "351912345678@c.us", "Ana; Silva", 25, 4)
                && hasBirthday(imported.get(1), "987654321012345@lid", "João Costa", 3, 11)));
    }

    @Test
    void dataInvalidaNaoSubstituiLista() throws Exception {
        Path csv = tempDir.resolve("aniversariantes.csv");
        Files.writeString(csv, """
                whatsappId;nome;data
                351912345678@c.us;Ana Silva;31/02
                """);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> new BirthdayCsvImporter(aniversarianteService, csv.toString()).run(null)
        );

        assertEquals("CSV de aniversários inválido na linha 2: data de aniversário inexistente: 31/02",
                exception.getMessage());
        verify(aniversarianteService, never()).substituirTodos(anyList());
    }

    @Test
    void falhaSeFicheiroNaoExiste() {
        Path csv = tempDir.resolve("inexistente.csv");
        BirthdayCsvImporter importer = new BirthdayCsvImporter(aniversarianteService, csv.toString());

        assertThrows(IllegalStateException.class, () -> importer.run(null));
        verify(aniversarianteService, never()).substituirTodos(anyList());
    }

    private boolean hasBirthday(
            Aniversariante aniversariante,
            String whatsappId,
            String nome,
            int dia,
            int mes
    ) {
        return aniversariante.getWhatsappId().equals(whatsappId)
                && aniversariante.getNome().equals(nome)
                && aniversariante.getDia() == dia
                && aniversariante.getMes() == mes;
    }
}
