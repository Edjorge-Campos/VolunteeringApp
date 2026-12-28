package com.edjorge.volunteeringapp.repository;

import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.ShiftSignup;
import com.edjorge.volunteeringapp.model.enums.ShiftStatus;
import com.edjorge.volunteeringapp.model.enums.Weekday;

import java.util.List;
import java.util.Set;

public interface ShiftRepository {

    void getOpenShiftsByWeekday(Weekday weekday, ResultCallback<List<Shift>> callback);

    void getShiftsByWeekday(Weekday weekday, ResultCallback<List<Shift>> callback);

    void getAllOpenShifts(ResultCallback<List<Shift>> callback);

    void getShiftSignups(String shiftId, ResultCallback<List<ShiftSignup>> callback);

    void getSubscribedShiftIds(String userId, List<Shift> shifts, ResultCallback<Set<String>> callback);

    void getSkippedShiftIdsForDate(
            String userId,
            String isoDate,
            List<Shift> shifts,
            ResultCallback<Set<String>> callback
    );

    void getShiftAbsencesForDate(String shiftId, String isoDate, ResultCallback<Set<String>> callback);

    void signUp(String shiftId, String userId, String displayName, ResultCallback<Void> callback);

    void cancelSignUp(String shiftId, String userId, ResultCallback<Void> callback);

    void skipShiftForDate(String shiftId, String userId, String isoDate, ResultCallback<Void> callback);

    void undoSkipShiftForDate(String shiftId, String userId, String isoDate, ResultCallback<Void> callback);

    void createShift(Weekday weekday, String inicio, ShiftStatus status, ResultCallback<String> callback);

    void updateShiftStatus(String shiftId, ShiftStatus newStatus, ResultCallback<Void> callback);

    void deleteShift(String shiftId, ResultCallback<Void> callback);
}
