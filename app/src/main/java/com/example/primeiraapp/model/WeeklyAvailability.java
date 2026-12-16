package com.example.primeiraapp.model;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Objeto de valor imutável que modela a disponibilidade semanal com validação de limites
 * de grelha (dia 0..6, hora 0..23) e proteção contra entradas malformadas ou sobredimensionadas.
 */
public final class WeeklyAvailability {

    private static final Pattern SLOT_KEY_PATTERN = Pattern.compile("^(\\d{1,2})-(\\d{1,2})$");
    private static final int MAX_RAW_LENGTH = 1500;
    private static final int MAX_LEGACY_TEXT_LENGTH = 120;
    private static final int MAX_DAY_INDEX = 6;
    private static final int MAX_HOUR_INDEX = 23;

    private final Set<String> selectedSlots;
    private final String legacyPreferenceText;

    private WeeklyAvailability(Set<String> selectedSlots, String legacyPreferenceText) {
        this.selectedSlots = Collections.unmodifiableSet(new HashSet<>(selectedSlots));
        String cleanLegacy = legacyPreferenceText == null ? "" : legacyPreferenceText.trim();
        this.legacyPreferenceText = cleanLegacy.length() > MAX_LEGACY_TEXT_LENGTH
                ? cleanLegacy.substring(0, MAX_LEGACY_TEXT_LENGTH)
                : cleanLegacy;
    }

    public static WeeklyAvailability empty() {
        return new WeeklyAvailability(Collections.emptySet(), "");
    }

    public static WeeklyAvailability fromSlots(@Nullable Set<String> slots) {
        if (slots == null || slots.isEmpty()) {
            return empty();
        }
        Set<String> validSlots = new HashSet<>();
        for (String slot : slots) {
            if (isValidSlotKey(slot)) {
                validSlots.add(slot.trim());
            }
        }
        return new WeeklyAvailability(validSlots, "");
    }

    public static WeeklyAvailability fromRaw(@Nullable String rawAvailability) {
        if (rawAvailability == null || rawAvailability.trim().isEmpty()) {
            return empty();
        }
        String sanitized = rawAvailability.trim();
        if (sanitized.length() > MAX_RAW_LENGTH) {
            sanitized = sanitized.substring(0, MAX_RAW_LENGTH);
        }
        Set<String> parsedSlots = parseSlots(sanitized);
        if (!parsedSlots.isEmpty()) {
            return new WeeklyAvailability(parsedSlots, "");
        }
        return new WeeklyAvailability(Collections.emptySet(), sanitized);
    }

    public static Set<String> parseSlots(@Nullable String rawAvailability) {
        Set<String> values = new HashSet<>();
        if (rawAvailability == null || rawAvailability.trim().isEmpty()) {
            return values;
        }
        String sanitized = rawAvailability.length() > MAX_RAW_LENGTH
                ? rawAvailability.substring(0, MAX_RAW_LENGTH)
                : rawAvailability;
        String[] parts = sanitized.split(",");
        for (String part : parts) {
            String trimmed = part.trim();
            if (isValidSlotKey(trimmed)) {
                values.add(trimmed);
            }
        }
        return values;
    }

    public static String buildSlotKey(int zeroBasedDay, int hour) {
        return zeroBasedDay + "-" + hour;
    }

    public static boolean isValidSlotKey(@Nullable String slotKey) {
        if (slotKey == null) {
            return false;
        }
        Matcher matcher = SLOT_KEY_PATTERN.matcher(slotKey.trim());
        if (!matcher.matches()) {
            return false;
        }
        int day = Integer.parseInt(matcher.group(1));
        int hour = Integer.parseInt(matcher.group(2));
        return day >= 0 && day <= MAX_DAY_INDEX && hour >= 0 && hour <= MAX_HOUR_INDEX;
    }

    public boolean isDefined() {
        return !selectedSlots.isEmpty() || !legacyPreferenceText.isEmpty();
    }

    public boolean containsSlot(@Nullable String slotKey) {
        return slotKey != null && selectedSlots.contains(slotKey.trim());
    }

    public int getSlotCount() {
        return selectedSlots.size();
    }

    public Set<String> getSelectedSlots() {
        return selectedSlots;
    }

    public WeeklyAvailability toggleSlot(String slotKey) {
        if (!isValidSlotKey(slotKey)) {
            return this;
        }
        String normalized = slotKey.trim();
        Set<String> updated = new HashSet<>(selectedSlots);
        if (updated.contains(normalized)) {
            updated.remove(normalized);
        } else {
            updated.add(normalized);
        }
        return new WeeklyAvailability(updated, "");
    }

    public String serializeSlots() {
        if (selectedSlots.isEmpty()) {
            return "";
        }
        List<String> ordered = new ArrayList<>(selectedSlots);
        Collections.sort(ordered);
        return String.join(",", ordered);
    }

    public String serialize() {
        if (!selectedSlots.isEmpty()) {
            return serializeSlots();
        }
        return legacyPreferenceText;
    }

    public String formatBadgeSummary(String undefinedFallback) {
        if (!isDefined()) {
            return undefinedFallback;
        }
        if (!selectedSlots.isEmpty()) {
            return selectedSlots.size() == 1
                    ? "1 bloco semanal"
                    : selectedSlots.size() + " blocos semanais";
        }
        return legacyPreferenceText;
    }

    public String formatEditorSavedStatus() {
        int count = selectedSlots.size();
        if (count == 0) {
            return "Disponibilidade guardada · Nenhum bloco selecionado";
        }
        return count == 1
                ? "Disponibilidade guardada · 1 bloco selecionado"
                : "Disponibilidade guardada · " + count + " blocos selecionados";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof WeeklyAvailability)) return false;
        WeeklyAvailability that = (WeeklyAvailability) o;
        return Objects.equals(selectedSlots, that.selectedSlots)
                && Objects.equals(legacyPreferenceText, that.legacyPreferenceText);
    }

    @Override
    public int hashCode() {
        return Objects.hash(selectedSlots, legacyPreferenceText);
    }

    @Override
    public String toString() {
        return serialize();
    }
}
