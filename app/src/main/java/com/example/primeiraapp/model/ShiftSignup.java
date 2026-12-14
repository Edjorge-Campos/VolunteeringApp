package com.example.primeiraapp.model;

import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.PropertyName;

import java.util.Objects;

/**
 * Representa uma inscrição de voluntário num turno em {@code turnos/{shiftId}/signups/{uid}}.
 */
public class ShiftSignup {

    @PropertyName("userId")
    private String userId;

    @PropertyName("shiftId")
    private String shiftId;

    @PropertyName("createdAt")
    private Object createdAt;

    public ShiftSignup() {
    }

    public ShiftSignup(String userId, String shiftId, Object createdAt) {
        if (!isValidCandidate(shiftId, userId)) {
            throw new IllegalArgumentException("ShiftId e UID do utilizador são obrigatórios.");
        }
        this.userId = userId.trim();
        this.shiftId = shiftId.trim();
        this.createdAt = createdAt;
    }

    @Exclude
    public static boolean isValidCandidate(String shiftId, String userId) {
        return shiftId != null && !shiftId.trim().isEmpty()
                && userId != null && !userId.trim().isEmpty();
    }

    @PropertyName("userId")
    public String getUserId() {
        return userId;
    }

    @PropertyName("userId")
    public void setUserId(String userId) {
        this.userId = userId;
    }

    @PropertyName("shiftId")
    public String getShiftId() {
        return shiftId;
    }

    @PropertyName("shiftId")
    public void setShiftId(String shiftId) {
        this.shiftId = shiftId;
    }

    @PropertyName("createdAt")
    public Object getCreatedAt() {
        return createdAt;
    }

    @PropertyName("createdAt")
    public void setCreatedAt(Object createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ShiftSignup)) return false;
        ShiftSignup that = (ShiftSignup) o;
        return Objects.equals(userId, that.userId)
                && Objects.equals(shiftId, that.shiftId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, shiftId);
    }

    @Override
    public String toString() {
        return "ShiftSignup{userId='" + userId + "', shiftId='" + shiftId + "'}";
    }
}
