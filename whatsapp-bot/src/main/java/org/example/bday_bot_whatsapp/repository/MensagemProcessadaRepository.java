package org.example.bday_bot_whatsapp.repository;

import org.example.bday_bot_whatsapp.model.MensagemProcessada;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MensagemProcessadaRepository extends JpaRepository<MensagemProcessada, String> {
}
