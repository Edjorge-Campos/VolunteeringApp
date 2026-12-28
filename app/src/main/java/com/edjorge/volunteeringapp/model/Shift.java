package com.edjorge.volunteeringapp.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.model.enums.ShiftEnrollmentState;
import com.edjorge.volunteeringapp.model.enums.ShiftStatus;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

import java.util.Objects;

// Field names match the existing Firestore 'turnos' documents (DiaDaSemana, Inicio, Status).
public class Shift implements Comparable<Shift> {

    @PropertyName("DiaDaSemana")
    private int diaDaSemana;

    @PropertyName("Inicio")
    private String inicio;

    @PropertyName("Status")
    private String status;

    @Exclude
    private String id;

    public Shift() {
    }

    public Shift(@Nullable String id, @NonNull Weekday weekday, @Nullable String inicio, @NonNull ShiftStatus shiftStatus) {
        this.id = id;
        this.diaDaSemana = weekday.getFirestoreValue();
        this.inicio = inicio;
        this.status = shiftStatus.getFirestoreValue();
    }

    @Exclude
    public String getId() {
        return id;
    }

    @Exclude
    public void setId(String id) {
        this.id = id;
    }

    @PropertyName("DiaDaSemana")
    public int getDiaDaSemana() {
        return diaDaSemana;
    }

    @PropertyName("DiaDaSemana")
    public void setDiaDaSemana(int diaDaSemana) {
        this.diaDaSemana = diaDaSemana;
    }

    @PropertyName("Inicio")
    public String getInicio() {
        return inicio;
    }

    @PropertyName("Inicio")
    public void setInicio(String inicio) {
        this.inicio = inicio;
    }

    @PropertyName("Status")
    public String getStatus() {
        return status;
    }

    @PropertyName("Status")
    public void setStatus(String status) {
        this.status = status;
    }

    @Exclude
    public ShiftStatus getShiftStatus() {
        return ShiftStatus.fromFirestoreValue(status);
    }

    @Exclude
    public void setShiftStatus(@NonNull ShiftStatus shiftStatus) {
        this.status = shiftStatus.getFirestoreValue();
    }

    @Exclude
    @Nullable
    public Weekday getWeekday() {
        return Weekday.fromFirestoreValue(diaDaSemana);
    }

    @Exclude
    public String getWeekdayDisplayName() {
        return Weekday.formatDisplayNameOrDefault(diaDaSemana, "Horário regular");
    }

    @Exclude
    public boolean isOpen() {
        return getShiftStatus().isAcceptingSignups();
    }

    @Exclude
    public String getFormattedStartTime() {
        if (inicio == null || inicio.trim().isEmpty()) {
            return "--:--";
        }
        return inicio.trim();
    }

    @Exclude
    public boolean canUserSignUp(@Nullable String userId, boolean alreadySubscribed) {
        return isOpen()
                && userId != null
                && !userId.trim().isEmpty()
                && !alreadySubscribed;
    }

    @Exclude
    public ShiftEnrollmentState resolveEnrollmentState(@Nullable String currentUserId, boolean alreadySubscribed) {
        return resolveEnrollmentState(currentUserId, alreadySubscribed, false);
    }

    @Exclude
    public ShiftEnrollmentState resolveEnrollmentState(
            @Nullable String currentUserId,
            boolean alreadySubscribed,
            boolean skippedForDate
    ) {
        boolean authenticated = currentUserId != null && !currentUserId.trim().isEmpty();
        if (authenticated && alreadySubscribed) {
            return skippedForDate
                    ? ShiftEnrollmentState.SKIPPED_DATE
                    : ShiftEnrollmentState.SUBSCRIBED;
        }
        if (!isOpen()) {
            return ShiftEnrollmentState.CLOSED;
        }
        if (!authenticated) {
            return ShiftEnrollmentState.REQUIRES_AUTH;
        }
        return ShiftEnrollmentState.AVAILABLE;
    }

    @Override
    public int compareTo(@NonNull Shift other) {
        int dayComparison = Integer.compare(this.diaDaSemana, other.diaDaSemana);
        if (dayComparison != 0) {
            return dayComparison;
        }
        String startA = this.inicio == null ? "" : this.inicio.trim();
        String startB = other.inicio == null ? "" : other.inicio.trim();
        int timeComparison = startA.compareTo(startB);
        if (timeComparison != 0) {
            return timeComparison;
        }
        String idA = this.id == null ? "" : this.id;
        String idB = other.id == null ? "" : other.id;
        return idA.compareTo(idB);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Shift)) return false;
        Shift shift = (Shift) o;
        return diaDaSemana == shift.diaDaSemana
                && Objects.equals(id, shift.id)
                && Objects.equals(inicio, shift.inicio)
                && Objects.equals(status, shift.status);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, diaDaSemana, inicio, status);
    }

    @Override
    public String toString() {
        return "Shift{id='" + id + "', diaDaSemana=" + diaDaSemana
                + ", inicio='" + inicio + "', status='" + status + "'}";
    }
}
