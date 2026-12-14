package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.model.Aniversariante;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@ConditionalOnProperty(name = "app.birthdays.source", havingValue = "csv")
public class BirthdayCsvImporter implements ApplicationRunner {

    private static final Pattern DATE_PATTERN = Pattern.compile("^(\\d{2})/(\\d{2})$");

    private final AniversarianteService aniversarianteService;
    private final Path csvPath;

    public BirthdayCsvImporter(
            AniversarianteService aniversarianteService,
            @Value("${app.birthdays.csv-path:./aniversariantes.csv}") String csvPath
    ) {
        this.aniversarianteService = aniversarianteService;
        this.csvPath = Path.of(csvPath);
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!Files.isRegularFile(csvPath)) {
            throw new IllegalStateException(
                    "Não foi encontrado o ficheiro de aniversários: " + csvPath.toAbsolutePath()
            );
        }

        List<Aniversariante> aniversariantes;
        try {
            aniversariantes = lerFicheiro();
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Não foi possível ler o ficheiro de aniversários: " + csvPath.toAbsolutePath(),
                    exception
            );
        }

        aniversarianteService.substituirTodos(aniversariantes);
    }

    private List<Aniversariante> lerFicheiro() throws IOException {
        List<String> linhas = Files.readAllLines(csvPath, StandardCharsets.UTF_8);
        if (linhas.isEmpty()) {
            throw new IllegalStateException("O CSV de aniversários está vazio: " + csvPath.toAbsolutePath());
        }

        String header = linhas.getFirst();
        if (header.startsWith("\uFEFF")) {
            header = header.substring(1);
        }
        if (!parseRecord(header, 1).equals(List.of("whatsappId", "nome", "data"))) {
            throw new IllegalStateException(
                    "Cabeçalho CSV inválido na linha 1. Esperado: whatsappId;nome;data"
            );
        }

        List<Aniversariante> aniversariantes = new ArrayList<>();
        Set<String> whatsappIds = new HashSet<>();
        for (int index = 1; index < linhas.size(); index++) {
            String line = linhas.get(index);
            int lineNumber = index + 1;
            if (line.isBlank() || line.stripLeading().startsWith("#")) {
                continue;
            }

            List<String> fields = parseRecord(line, lineNumber);
            if (fields.size() != 3) {
                throw invalidLine(lineNumber, "esperados exatamente três campos separados por ponto e vírgula");
            }

            String whatsappId = fields.get(0);
            String nome = fields.get(1);
            if (whatsappId.isBlank() || nome.isBlank()) {
                throw invalidLine(lineNumber, "o ID WhatsApp e o nome são obrigatórios");
            }
            if (!whatsappIds.add(whatsappId)) {
                throw invalidLine(lineNumber, "ID WhatsApp duplicado: " + whatsappId);
            }

            Matcher matcher = DATE_PATTERN.matcher(fields.get(2));
            if (!matcher.matches()) {
                throw invalidLine(lineNumber, "data inválida; usa DD/MM, por exemplo 25/04");
            }

            int dia = Integer.parseInt(matcher.group(1));
            int mes = Integer.parseInt(matcher.group(2));
            try {
                LocalDate.of(2000, mes, dia);
            } catch (DateTimeException exception) {
                throw invalidLine(lineNumber, "data de aniversário inexistente: " + fields.get(2));
            }
            aniversariantes.add(new Aniversariante(whatsappId, nome, dia, mes));
        }
        return aniversariantes;
    }

    private List<String> parseRecord(String line, int lineNumber) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;

        for (int index = 0; index < line.length(); index++) {
            char current = line.charAt(index);
            if (quoted) {
                if (current == '"' && index + 1 < line.length() && line.charAt(index + 1) == '"') {
                    field.append('"');
                    index++;
                } else if (current == '"') {
                    quoted = false;
                } else {
                    field.append(current);
                }
            } else if (current == ';') {
                fields.add(field.toString().trim());
                field.setLength(0);
            } else if (current == '"') {
                if (!field.toString().isBlank()) {
                    throw invalidLine(lineNumber, "aspas numa posição inválida");
                }
                field.setLength(0);
                quoted = true;
            } else {
                field.append(current);
            }
        }

        if (quoted) {
            throw invalidLine(lineNumber, "campo entre aspas não terminado");
        }
        fields.add(field.toString().trim());
        return fields;
    }

    private IllegalStateException invalidLine(int lineNumber, String reason) {
        return new IllegalStateException(
                "CSV de aniversários inválido na linha " + lineNumber + ": " + reason
        );
    }
}
