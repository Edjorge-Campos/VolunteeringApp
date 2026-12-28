package com.edjorge.volunteeringapp.repository;

import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.ShiftSignup;
import com.edjorge.volunteeringapp.model.enums.Weekday;

import java.util.List;
import java.util.Set;

public interface ShiftRepository {

    void getOpenShiftsByWeekday(Weekday weekday, ResultCallback<List<Shift>> callback);

    void getShiftsByWeekday(Weekday weekday, ResultCallback<List<Shift>> callback);

    void getAllOpenShifts(ResultCallback<List<Shift>> callback);

    void getShiftSignups(
            String shiftId,
            String testDataOwnerUid,
            ResultCallback<List<ShiftSignup>> callback
    );

    void getSubscribedShiftIds(String userId, List<Shift> shifts, ResultCallback<Set<String>> callback);

    void signUp(String shiftId, String userId, String displayName, ResultCallback<Void> callback);

    void cancelSignUp(String shiftId, String userId, ResultCallback<Void> callback);
}
