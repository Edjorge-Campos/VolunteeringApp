package com.edjorge.volunteeringapp.domain;

import com.edjorge.volunteeringapp.model.ShiftSignup;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.edjorge.volunteeringapp.notifications.ScheduledReminderEntry;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.TimeZone;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ShiftReminderCalculatorTest {

    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");

    private static long utcMillis(int year, int monthZeroBased, int day, int hour, int minute) {
        Calendar cal = Calendar.getInstance(UTC);
        cal.set(year, monthZeroBased, day, hour, minute, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    @Test
    public void parseStartHourMinuteValidatesFormat() {
        assertArrayEquals(new int[]{8, 0}, ShiftReminderCalculator.parseStartHourMinute("08:00"));
        assertArrayEquals(new int[]{23, 59}, ShiftReminderCalculator.parseStartHourMinute(" 23:59 "));
        assertNull(ShiftReminderCalculator.parseStartHourMinute(null));
        assertNull(ShiftReminderCalculator.parseStartHourMinute(""));
        assertNull(ShiftReminderCalculator.parseStartHourMinute("8:00"));
        assertNull(ShiftReminderCalculator.parseStartHourMinute("24:00"));
        assertNull(ShiftReminderCalculator.parseStartHourMinute("12:60"));
        assertNull(ShiftReminderCalculator.parseStartHourMinute("abc"));
    }

    @Test
    public void sameDayBeforeLeadWindowSchedulesToday() {
        // 2026-12-28 is a Monday
        long now = utcMillis(2026, Calendar.DECEMBER, 28, 6, 30);
        long trigger = ShiftReminderCalculator.computeNextTriggerMillis(
                Weekday.MONDAY, "08:00", 60, now, UTC
        );
        assertEquals(utcMillis(2026, Calendar.DECEMBER, 28, 7, 0), trigger);
    }

    @Test
    public void sameDayInsideLeadWindowRollsToNextWeek() {
        // 2026-12-28 is a Monday; at 07:30 the 07:00 trigger for 08:00 has passed
        long now = utcMillis(2026, Calendar.DECEMBER, 28, 7, 30);
        long trigger = ShiftReminderCalculator.computeNextTriggerMillis(
                Weekday.MONDAY, "08:00", 60, now, UTC
        );
        assertEquals(utcMillis(2027, Calendar.JANUARY, 4, 7, 0), trigger);
    }

    @Test
    public void wrapsAroundSundayToMonday() {
        // 2026-12-27 is a Sunday
        long now = utcMillis(2026, Calendar.DECEMBER, 27, 10, 0);
        long trigger = ShiftReminderCalculator.computeNextTriggerMillis(
                Weekday.MONDAY, "09:30", 30, now, UTC
        );
        assertEquals(utcMillis(2026, Calendar.DECEMBER, 28, 9, 0), trigger);
    }

    @Test
    public void dayBeforeLeadTimeFiresPreviousDay() {
        // 2026-12-28 is a Monday; Sunday shift at 10:00 with 1440 min (24h) lead -> Saturday 10:00
        long now = utcMillis(2026, Calendar.DECEMBER, 28, 12, 0);
        long trigger = ShiftReminderCalculator.computeNextTriggerMillis(
                Weekday.SUNDAY, "10:00", 1440, now, UTC
        );
        assertEquals(utcMillis(2027, Calendar.JANUARY, 2, 10, 0), trigger);
    }

    @Test
    public void invalidInputsReturnMinusOne() {
        long now = utcMillis(2026, Calendar.DECEMBER, 28, 12, 0);
        assertEquals(-1L, ShiftReminderCalculator.computeNextTriggerMillis(null, "08:00", 60, now, UTC));
        assertEquals(-1L, ShiftReminderCalculator.computeNextTriggerMillis(Weekday.MONDAY, "invalid", 60, now, UTC));
        assertEquals(-1L, ShiftReminderCalculator.computeNextTriggerMillis(Weekday.MONDAY, "08:00", -5, now, UTC));
    }

    @Test
    public void buildRequestCodeIsDeterministicAndPositive() {
        int codeA = ShiftReminderCalculator.buildRequestCode("shift-alpha");
        int codeB = ShiftReminderCalculator.buildRequestCode("shift-alpha");
        assertEquals(codeA, codeB);
        assertTrue(codeA >= 10_000);
        assertEquals(10_000, ShiftReminderCalculator.buildRequestCode("   "));
    }

    @Test
    public void leadTimeIndexDefaultsToSixtyMinutes() {
        assertEquals(0, ShiftReminderCalculator.indexOfLeadMinutes(30));
        assertEquals(1, ShiftReminderCalculator.indexOfLeadMinutes(60));
        assertEquals(2, ShiftReminderCalculator.indexOfLeadMinutes(120));
        assertEquals(3, ShiftReminderCalculator.indexOfLeadMinutes(1440));
        assertEquals(1, ShiftReminderCalculator.indexOfLeadMinutes(999));
    }

    @Test
    public void scheduledReminderEntryRoundTripAndMalformed() {
        ScheduledReminderEntry original = new ScheduledReminderEntry("shift|id|1", 7, "10:30");
        ScheduledReminderEntry parsed = ScheduledReminderEntry.parse(original.serialize());
        assertNotNull(parsed);
        assertEquals(original, parsed);
        assertEquals(Weekday.SUNDAY, parsed.getWeekday());

        assertNull(ScheduledReminderEntry.parse(null));
        assertNull(ScheduledReminderEntry.parse(""));
        assertNull(ScheduledReminderEntry.parse("bad"));
        assertNull(ScheduledReminderEntry.parse("8|08:00|shift-1"));
        assertNull(ScheduledReminderEntry.parse("1|99:00|shift-1"));
        assertNull(ScheduledReminderEntry.parse("1|08:00|   "));
    }

    @Test
    public void computeNextDailyTimeSchedulesTodayOrTomorrow() {
        long before = utcMillis(2026, Calendar.DECEMBER, 28, 15, 30);
        assertEquals(
                utcMillis(2026, Calendar.DECEMBER, 28, 16, 0),
                ShiftReminderCalculator.computeNextDailyTimeMillis(16, 0, before, UTC)
        );

        long after = utcMillis(2026, Calendar.DECEMBER, 28, 16, 5);
        assertEquals(
                utcMillis(2026, Calendar.DECEMBER, 29, 16, 0),
                ShiftReminderCalculator.computeNextDailyTimeMillis(16, 0, after, UTC)
        );
    }

    @Test
    public void countEffectiveSignupsSubtractsAbsencesAndDeduplicates() {
        ShiftSignup s1 = new ShiftSignup("u1", "s1", "Ana", null);
        ShiftSignup s2 = new ShiftSignup("u2", "s1", "Bruno", null);
        ShiftSignup s2Dup = new ShiftSignup("u2", "s1", "Bruno", null);
        ShiftSignup s3 = new ShiftSignup("u3", "s1", "Carla", null);

        assertEquals(
                2,
                ShiftReminderCalculator.countEffectiveSignups(
                        Arrays.asList(s1, s2, s2Dup, s3),
                        new HashSet<>(Collections.singletonList("u2"))
                )
        );
        assertEquals(0, ShiftReminderCalculator.countEffectiveSignups(null, null));
    }
}
