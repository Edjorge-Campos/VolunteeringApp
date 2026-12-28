package com.edjorge.volunteeringapp.notifications;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.domain.ShiftReminderCalculator;
import com.edjorge.volunteeringapp.model.enums.Weekday;

import java.util.Objects;

public final class ScheduledReminderEntry {

    private final String shiftId;
    private final int diaDaSemana;
    private final String inicio;

    public ScheduledReminderEntry(@NonNull String shiftId, int diaDaSemana, @NonNull String inicio) {
        this.shiftId = shiftId.trim();
        this.diaDaSemana = diaDaSemana;
        this.inicio = inicio.trim();
    }

    public String getShiftId() {
        return shiftId;
    }

    public int getDiaDaSemana() {
        return diaDaSemana;
    }

    public String getInicio() {
        return inicio;
    }

    @Nullable
    public Weekday getWeekday() {
        return Weekday.fromFirestoreValue(diaDaSemana);
    }

    public String serialize() {
        return diaDaSemana + "|" + inicio + "|" + shiftId;
    }

    @Nullable
    public static ScheduledReminderEntry parse(@Nullable String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        String[] parts = raw.split("\\|", 3);
        if (parts.length != 3) {
            return null;
        }
        int weekday;
        try {
            weekday = Integer.parseInt(parts[0].trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
        if (!Weekday.isValidFirestoreValue(weekday)) {
            return null;
        }
        String startTime = parts[1].trim();
        if (ShiftReminderCalculator.parseStartHourMinute(startTime) == null) {
            return null;
        }
        String id = parts[2].trim();
        if (id.isEmpty()) {
            return null;
        }
        return new ScheduledReminderEntry(id, weekday, startTime);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ScheduledReminderEntry)) return false;
        ScheduledReminderEntry that = (ScheduledReminderEntry) o;
        return diaDaSemana == that.diaDaSemana
                && Objects.equals(shiftId, that.shiftId)
                && Objects.equals(inicio, that.inicio);
    }

    @Override
    public int hashCode() {
        return Objects.hash(shiftId, diaDaSemana, inicio);
    }
}
