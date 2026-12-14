package com.example.primeiraapp.model.enums;

import androidx.annotation.Nullable;

import java.util.Calendar;

/**
 * Dia da semana alinhado com o esquema do Firestore (1 = Segunda-feira .. 7 = Domingo),
 * com métodos auxiliares para conversão a partir de {@link Calendar} e índices de grelha.
 */
public enum Weekday {
    MONDAY(1, Calendar.MONDAY, "Segunda-feira", "SEG"),
    TUESDAY(2, Calendar.TUESDAY, "Terça-feira", "TER"),
    WEDNESDAY(3, Calendar.WEDNESDAY, "Quarta-feira", "QUA"),
    THURSDAY(4, Calendar.THURSDAY, "Quinta-feira", "QUI"),
    FRIDAY(5, Calendar.FRIDAY, "Sexta-feira", "SEX"),
    SATURDAY(6, Calendar.SATURDAY, "Sábado", "SÁB"),
    SUNDAY(7, Calendar.SUNDAY, "Domingo", "DOM");

    private final int firestoreValue;
    private final int calendarConstant;
    private final String displayName;
    private final String shortLabel;

    Weekday(int firestoreValue, int calendarConstant, String displayName, String shortLabel) {
        this.firestoreValue = firestoreValue;
        this.calendarConstant = calendarConstant;
        this.displayName = displayName;
        this.shortLabel = shortLabel;
    }

    public int getFirestoreValue() {
        return firestoreValue;
    }

    public int getZeroBasedIndex() {
        return firestoreValue - 1;
    }

    public int getCalendarConstant() {
        return calendarConstant;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getShortLabel() {
        return shortLabel;
    }

    public boolean isWeekend() {
        return this == SATURDAY || this == SUNDAY;
    }

    public static boolean isValidFirestoreValue(int value) {
        return value >= 1 && value <= 7;
    }

    @Nullable
    public static Weekday fromFirestoreValue(int value) {
        for (Weekday weekday : values()) {
            if (weekday.firestoreValue == value) {
                return weekday;
            }
        }
        return null;
    }

    @Nullable
    public static Weekday fromZeroBasedIndex(int zeroBasedIndex) {
        return fromFirestoreValue(zeroBasedIndex + 1);
    }

    public static Weekday fromCalendarDayOfWeek(int calendarDayOfWeek) {
        for (Weekday weekday : values()) {
            if (weekday.calendarConstant == calendarDayOfWeek) {
                return weekday;
            }
        }
        throw new IllegalArgumentException("Dia de Calendar inválido: " + calendarDayOfWeek);
    }

    public static Weekday fromCalendar(Calendar calendar) {
        return fromCalendarDayOfWeek(calendar.get(Calendar.DAY_OF_WEEK));
    }

    public static Weekday fromDate(int year, int monthZeroBased, int dayOfMonth) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(year, monthZeroBased, dayOfMonth);
        return fromCalendar(calendar);
    }

    public static Weekday today() {
        return fromCalendar(Calendar.getInstance());
    }

    public static String formatDisplayNameOrDefault(int firestoreValue, String fallback) {
        Weekday weekday = fromFirestoreValue(firestoreValue);
        return weekday != null ? weekday.getDisplayName() : fallback;
    }
}
