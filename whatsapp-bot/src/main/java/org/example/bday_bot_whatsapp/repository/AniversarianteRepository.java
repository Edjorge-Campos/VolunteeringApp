package org.example.bday_bot_whatsapp.repository;

import org.example.bday_bot_whatsapp.model.Aniversariante;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AniversarianteRepository extends JpaRepository<Aniversariante, String> {

    List<Aniversariante> findByDiaAndMes(int dia, int mes);
}
