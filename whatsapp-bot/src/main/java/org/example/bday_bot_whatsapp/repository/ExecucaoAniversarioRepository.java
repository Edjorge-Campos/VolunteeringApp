package org.example.bday_bot_whatsapp.repository;

import org.example.bday_bot_whatsapp.model.ExecucaoAniversario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;

public interface ExecucaoAniversarioRepository extends JpaRepository<ExecucaoAniversario, LocalDate> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from ExecucaoAniversario e where e.dataExecucao = :data")
    Optional<ExecucaoAniversario> findByIdForUpdate(@Param("data") LocalDate data);
}
