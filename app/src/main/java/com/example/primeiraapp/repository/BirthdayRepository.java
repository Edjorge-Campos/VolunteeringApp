package com.example.primeiraapp.repository;

import com.example.primeiraapp.domain.BirthdayValidator;
import com.example.primeiraapp.model.Birthday;

import java.util.List;

/**
 * Contrato de persistência para a gestão de aniversários da equipa.
 */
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
