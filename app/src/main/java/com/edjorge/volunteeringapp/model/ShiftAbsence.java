package com.edjorge.volunteeringapp.model;

import androidx.annotation.Nullable;

import java.util.Objects;
import java.util.regex.Pattern;

public class ShiftAbsence {

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private String userId;
    private String shiftId;
    private String date;
    private Object createdAt;

    public ShiftAbsence() {
    }

    public ShiftAbsence(String userId, String shiftId, String date, Object createdAt) {
        this.userId = userId == null ? "" : userId.trim();
        this.shiftId = shiftId == null ? "" : shiftId.trim();
        this.date = date == null ? "" : date.trim();
        this.createdAt = createdAt;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId == null ? "" : userId.trim();
    }

    public String getShiftId() {
        return shiftId;
    }

    public void setShiftId(String shiftId) {
        this.shiftId = shiftId == null ? "" : shiftId.trim();
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date == null ? "" : date.trim();
    }

    public Object getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Object createdAt) {
        this.createdAt = createdAt;
    }

    public static boolean isValidIsoDate(@Nullable String date) {
        return date != null && ISO_DATE_PATTERN.matcher(date.trim()).matches();
    }

    public static String buildDocumentId(String isoDate, String userId) {
        return isoDate.trim() + "_" + userId.trim();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ShiftAbsence)) return false;
        ShiftAbsence that = (ShiftAbsence) o;
        return Objects.equals(userId, that.userId)
                && Objects.equals(shiftId, that.shiftId)
                && Objects.equals(date, that.date);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, shiftId, date);
    }
}
