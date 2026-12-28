package com.edjorge.volunteeringapp;

import com.edjorge.volunteeringapp.model.Birthday;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.ShiftAbsence;
import com.edjorge.volunteeringapp.model.UserProfile;
import com.edjorge.volunteeringapp.model.WeeklyAvailability;
import com.edjorge.volunteeringapp.model.enums.ShiftEnrollmentState;
import com.edjorge.volunteeringapp.model.enums.ShiftStatus;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.edjorge.volunteeringapp.model.enums.Weekday;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class DomainModelsAndEnumsTest {

    @Test
    public void shiftStatusMapping() {
        assertEquals(ShiftStatus.OPEN, ShiftStatus.fromFirestoreValue("open"));
        assertEquals(ShiftStatus.OPEN, ShiftStatus.fromFirestoreValue(" OPEN "));
        assertEquals(ShiftStatus.CANCELLED, ShiftStatus.fromFirestoreValue("cancelled"));
        assertEquals(ShiftStatus.CLOSED, ShiftStatus.fromFirestoreValue("desconhecido"));
        assertEquals(ShiftStatus.CLOSED, ShiftStatus.fromFirestoreValue(null));
    }

    @Test
    public void weekdayConversions() {
        assertEquals(Weekday.MONDAY, Weekday.fromFirestoreValue(1));
        assertEquals(Weekday.SUNDAY, Weekday.fromFirestoreValue(7));
        assertNull(Weekday.fromFirestoreValue(0));
        assertNull(Weekday.fromFirestoreValue(8));

        assertEquals(Weekday.MONDAY, Weekday.fromCalendarDayOfWeek(Calendar.MONDAY));
        assertEquals(Weekday.SUNDAY, Weekday.fromCalendarDayOfWeek(Calendar.SUNDAY));
        assertEquals(0, Weekday.MONDAY.getZeroBasedIndex());
        assertEquals(6, Weekday.SUNDAY.getZeroBasedIndex());
        assertTrue(Weekday.SATURDAY.isWeekend());
        assertFalse(Weekday.FRIDAY.isWeekend());
    }

    @Test
    public void adminRoleFromClaims() {
        assertEquals(UserRole.VOLUNTEER, UserRole.fromClaims(null));
        assertEquals(UserRole.VOLUNTEER, UserRole.fromClaims(Collections.singletonMap("admin", false)));
        assertEquals(UserRole.ADMIN, UserRole.fromClaims(Collections.singletonMap("admin", true)));
        assertEquals(UserRole.TESTER, UserRole.fromClaims(Collections.singletonMap("tester", true)));

        java.util.Map<String, Object> both = new java.util.HashMap<>();
        both.put("admin", true);
        both.put("tester", true);
        assertEquals(UserRole.TESTER, UserRole.fromClaims(both));

        assertFalse(UserRole.VOLUNTEER.isAdmin());
        assertFalse(UserRole.VOLUNTEER.isTester());
        assertTrue(UserRole.ADMIN.isAdmin());
        assertFalse(UserRole.ADMIN.isTester());
        assertTrue(UserRole.TESTER.isAdmin());
        assertTrue(UserRole.TESTER.isTester());
    }

    @Test
    public void shiftEnrollmentAndSorting() {
        Shift morning = new Shift("s2", Weekday.SUNDAY, "08:00", ShiftStatus.OPEN);
        Shift afternoon = new Shift("s1", Weekday.SUNDAY, "14:00", ShiftStatus.OPEN);
        Shift closed = new Shift("s3", Weekday.SUNDAY, "18:00", ShiftStatus.CLOSED);

        assertTrue(morning.canUserSignUp("uid-1", false));
        assertFalse(morning.canUserSignUp("uid-1", true));
        assertFalse(morning.canUserSignUp(null, false));
        assertFalse(closed.canUserSignUp("uid-1", false));

        assertEquals(ShiftEnrollmentState.SUBSCRIBED, morning.resolveEnrollmentState("uid-1", true));
        assertEquals(ShiftEnrollmentState.SKIPPED_DATE, morning.resolveEnrollmentState("uid-1", true, true));
        assertEquals(ShiftEnrollmentState.AVAILABLE, morning.resolveEnrollmentState("uid-1", false));
        assertEquals(ShiftEnrollmentState.REQUIRES_AUTH, morning.resolveEnrollmentState(null, false));
        assertEquals(ShiftEnrollmentState.CLOSED, closed.resolveEnrollmentState("uid-1", false));

        List<Shift> shifts = Arrays.asList(afternoon, morning);
        Collections.sort(shifts);
        assertEquals("08:00", shifts.get(0).getInicio());
        assertEquals("14:00", shifts.get(1).getInicio());
    }

    @Test
    public void weeklyAvailabilityGridAndLegacy() {
        WeeklyAvailability legacy = WeeklyAvailability.fromRaw("Segunda-feira");
        assertTrue(legacy.isDefined());
        assertEquals("Segunda-feira", legacy.formatBadgeSummary("Por definir"));
        assertEquals("Segunda-feira", legacy.serialize());

        WeeklyAvailability grid = WeeklyAvailability.fromRaw("2-10, 0-8");
        assertEquals(2, grid.getSlotCount());
        assertEquals("0-8,2-10", grid.serialize());
        assertEquals("2 blocos semanais", grid.formatBadgeSummary("Por definir"));

        WeeklyAvailability toggled = grid.toggleSlot("2-10");
        assertEquals(1, toggled.getSlotCount());
        assertEquals("1 bloco semanal", toggled.formatBadgeSummary("Por definir"));
    }

    @Test
    public void birthdayPermissionsAndOrder() {
        Birthday may = new Birthday("b1", "Carlos", "910000000", "351910000000@c.us", 10, 5, true, "owner-1");
        Birthday jan = new Birthday("b2", "Ana", "", "351920000000@c.us", 2, 1, false, "owner-2");

        assertTrue(may.canBeManagedBy("owner-1", UserRole.VOLUNTEER));
        assertFalse(may.canBeManagedBy("other-uid", UserRole.VOLUNTEER));
        assertTrue(may.canBeManagedBy("other-uid", UserRole.ADMIN));
        assertEquals("910000000", may.getDisplayContact());
        assertEquals("351920000000@c.us", jan.getDisplayContact());

        List<Birthday> list = Arrays.asList(may, jan);
        list.sort(Birthday.NATURAL_ORDER);
        assertEquals("Ana", list.get(0).getNome());
    }

    @Test
    public void userProfileDisplayNameFallback() {
        UserProfile withEmailOnly = new UserProfile("u1", "joao.silva@example.com", "", "");
        assertEquals("joao.silva@example.com", withEmailOnly.getEffectiveDisplayName("Utilizador"));
        assertEquals("Joao silva", UserProfile.extractFallbackName(null, "joao.silva@example.com"));
    }

    @Test
    public void shiftAbsenceValidationAndDocId() {
        assertTrue(ShiftAbsence.isValidIsoDate("2026-12-28"));
        assertFalse(ShiftAbsence.isValidIsoDate("28/12/2026"));
        assertFalse(ShiftAbsence.isValidIsoDate(null));
        assertEquals("2026-12-28_uid-1", ShiftAbsence.buildDocumentId("2026-12-28", "uid-1"));
    }
}
