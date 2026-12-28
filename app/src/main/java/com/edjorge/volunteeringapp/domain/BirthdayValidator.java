package com.edjorge.volunteeringapp.domain;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BirthdayValidator {

    private static final Pattern DATE_PATTERN = Pattern.compile("^(\\d{1,2})/(\\d{1,2})$");
    private static final int[] MAX_DAYS_PER_MONTH = {
            31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31
    };

    private BirthdayValidator() {
    }

    public static final class ParsedBirthdayInput {
        private final String nome;
        private final String telefone;
        private final String whatsappId;
        private final int dia;
        private final int mes;

        public ParsedBirthdayInput(String nome, String telefone, String whatsappId, int dia, int mes) {
            this.nome = nome;
            this.telefone = telefone;
            this.whatsappId = whatsappId;
            this.dia = dia;
            this.mes = mes;
        }

        public String getNome() {
            return nome;
        }

        public String getTelefone() {
            return telefone;
        }

        public String getWhatsappId() {
            return whatsappId;
        }

        public int getDia() {
            return dia;
        }

        public int getMes() {
            return mes;
        }
    }

    public static ParsedBirthdayInput validate(String rawName, String rawPhoneOrId, String rawDate) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Insira o nome do aniversariante.");
        }
        if (name.length() > 120) {
            throw new IllegalArgumentException("O nome não pode ultrapassar 120 caracteres.");
        }

        String phoneInput = rawPhoneOrId == null ? "" : rawPhoneOrId.trim();
        String whatsappId = normalizeToWhatsappId(phoneInput);
        if (whatsappId == null) {
            throw new IllegalArgumentException(
                    "Insira um número de telemóvel válido (ex: 912345678 ou +351912345678) ou um ID WhatsApp."
            );
        }

        String dateText = rawDate == null ? "" : rawDate.trim();
        Matcher matcher = DATE_PATTERN.matcher(dateText);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Data inválida. Use o formato DD/MM (ex: 25/04).");
        }

        int dia = Integer.parseInt(matcher.group(1));
        int mes = Integer.parseInt(matcher.group(2));
        if (mes < 1 || mes > 12 || dia < 1 || dia > MAX_DAYS_PER_MONTH[mes - 1]) {
            throw new IllegalArgumentException("A data " + dateText + " não existe.");
        }

        String cleanPhone = phoneInput.length() > 60 ? phoneInput.substring(0, 60) : phoneInput;
        return new ParsedBirthdayInput(name, cleanPhone, whatsappId, dia, mes);
    }

    public static String normalizeToWhatsappId(String rawPhoneOrId) {
        if (rawPhoneOrId == null) {
            return null;
        }
        String trimmed = rawPhoneOrId.trim();
        if (trimmed.isEmpty()) {
            return null;
        }

        if (trimmed.contains("@")) {
            if (trimmed.endsWith("@c.us") || trimmed.endsWith("@lid") || trimmed.endsWith("@s.whatsapp.net")) {
                return trimmed.endsWith("@s.whatsapp.net")
                        ? trimmed.replace("@s.whatsapp.net", "@c.us")
                        : trimmed;
            }
            return null;
        }

        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.length() == 9) {
            digits = "351" + digits;
        }
        if (digits.length() < 9 || digits.length() > 15) {
            return null;
        }
        return digits + "@c.us";
    }
}
