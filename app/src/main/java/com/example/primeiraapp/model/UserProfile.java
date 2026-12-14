package com.example.primeiraapp.model;

import androidx.annotation.Nullable;

import com.example.primeiraapp.util.DateFormatUtils;

import java.util.Objects;

/**
 * Modelo de domínio imutável do perfil do voluntário na coleção {@code Users}.
 */
public final class UserProfile {
    private final String userId;
    private final String email;
    private final String displayName;
    private final String phoneNumber;
    private final WeeklyAvailability weeklyAvailability;

    public UserProfile(String userId, String email, String displayName, String availability) {
        this(userId, email, displayName, "", WeeklyAvailability.fromRaw(availability));
    }

    public UserProfile(
            String userId,
            @Nullable String email,
            @Nullable String displayName,
            @Nullable String phoneNumber,
            @Nullable WeeklyAvailability weeklyAvailability
    ) {
        this.userId = userId == null ? "" : userId.trim();
        this.email = email == null ? "" : email.trim();
        this.displayName = displayName == null ? "" : displayName.trim();
        this.phoneNumber = phoneNumber == null ? "" : phoneNumber.trim();
        this.weeklyAvailability = weeklyAvailability == null
                ? WeeklyAvailability.empty()
                : weeklyAvailability;
    }

    public String getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getAvailability() {
        return weeklyAvailability.serialize();
    }

    public WeeklyAvailability getWeeklyAvailability() {
        return weeklyAvailability;
    }

    public boolean hasDisplayName() {
        return !displayName.isEmpty();
    }

    public boolean hasPhoneNumber() {
        return !phoneNumber.isEmpty();
    }

    public String getEffectiveDisplayName(String defaultFallback) {
        if (hasDisplayName()) {
            return displayName;
        }
        if (!email.isEmpty()) {
            return email;
        }
        return defaultFallback;
    }

    public String resolveFirstName(@Nullable String authDisplayNameFallback) {
        String candidate = hasDisplayName() ? displayName : sanitize(authDisplayNameFallback);
        if (candidate.isEmpty()) {
            candidate = extractNameFromEmail(email);
        }
        if (candidate.isEmpty()) {
            return "";
        }
        return candidate.split("\\s+")[0];
    }

    public String resolveAvatarInitial(@Nullable String authDisplayNameFallback, String defaultInitial) {
        String firstName = resolveFirstName(authDisplayNameFallback);
        if (firstName.isEmpty()) {
            return defaultInitial;
        }
        return firstName.substring(0, 1).toUpperCase(DateFormatUtils.PT_PT);
    }

    public static String extractFallbackName(@Nullable String authDisplayName, @Nullable String email) {
        String cleanName = sanitize(authDisplayName);
        if (!cleanName.isEmpty()) {
            return cleanName;
        }
        return extractNameFromEmail(email);
    }

    private static String extractNameFromEmail(@Nullable String rawEmail) {
        String cleanEmail = sanitize(rawEmail);
        if (cleanEmail.contains("@")) {
            String local = cleanEmail.substring(0, cleanEmail.indexOf('@'))
                    .replace('.', ' ')
                    .replace('_', ' ')
                    .trim();
            if (!local.isEmpty()) {
                return Character.toUpperCase(local.charAt(0)) + local.substring(1);
            }
        }
        return "";
    }

    private static String sanitize(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UserProfile)) return false;
        UserProfile that = (UserProfile) o;
        return Objects.equals(userId, that.userId)
                && Objects.equals(email, that.email)
                && Objects.equals(displayName, that.displayName)
                && Objects.equals(phoneNumber, that.phoneNumber)
                && Objects.equals(weeklyAvailability, that.weeklyAvailability);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, email, displayName, phoneNumber, weeklyAvailability);
    }

    @Override
    public String toString() {
        return "UserProfile{userId='" + userId + "', displayName='" + displayName + "'}";
    }
}
