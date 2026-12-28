package com.edjorge.volunteeringapp.repository;

import com.edjorge.volunteeringapp.domain.BirthdayValidator;
import com.edjorge.volunteeringapp.model.Birthday;

import java.util.List;

public interface BirthdayRepository {

    void getAllBirthdays(ResultCallback<List<Birthday>> callback);

    void addBirthday(
            BirthdayValidator.ParsedBirthdayInput input,
            String createdByUid,
            ResultCallback<Void> callback
    );

    void updateActiveStatus(Birthday birthday, boolean active, ResultCallback<Void> callback);

    void deleteBirthday(String birthdayId, ResultCallback<Void> callback);
}
