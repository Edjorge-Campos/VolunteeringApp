package com.example.primeiraapp.repository;

import com.example.primeiraapp.model.Shift;
import com.example.primeiraapp.model.enums.Weekday;

import java.util.List;
import java.util.Set;

/**
 * Contrato de acesso a turnos e gestão de inscrições de voluntários.
 */
public interface ShiftRepository {

    void getOpenShiftsByWeekday(Weekday weekday, ResultCallback<List<Shift>> callback);

    void getAllOpenShifts(ResultCallback<List<Shift>> callback);

    void getSubscribedShiftIds(String userId, List<Shift> shifts, ResultCallback<Set<String>> callback);

    void signUp(String shiftId, String userId, ResultCallback<Void> callback);

    void cancelSignUp(String shiftId, String userId, ResultCallback<Void> callback);
}
