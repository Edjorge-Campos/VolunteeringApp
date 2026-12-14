package org.example.bday_bot_whatsapp.repository;

import org.example.bday_bot_whatsapp.model.ExecucaoAniversario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;

public interface ExecucaoAniversarioRepository extends JpaRepository<ExecucaoAniversario, LocalDate> {
}
