package org.example.bday_bot_whatsapp.repository;

import jakarta.persistence.LockModeType;
import org.example.bday_bot_whatsapp.model.ExecucaoAlertaTurnos;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface ExecucaoAlertaTurnosRepository extends JpaRepository<ExecucaoAlertaTurnos, LocalDate> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from ExecucaoAlertaTurnos e where e.dataExecucao = :data")
    Optional<ExecucaoAlertaTurnos> findByIdForUpdate(@Param("data") LocalDate data);
}
