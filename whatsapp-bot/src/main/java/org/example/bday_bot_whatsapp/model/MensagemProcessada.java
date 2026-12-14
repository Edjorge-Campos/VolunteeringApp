package org.example.bday_bot_whatsapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "mensagens_processadas")
public class MensagemProcessada {

    @Id
    @Column(name = "mensagem_id", nullable = false, length = 255)
    private String mensagemId;

    @Column(name = "processada_em", nullable = false)
    private Instant processadaEm;

    protected MensagemProcessada() {
    }

    public MensagemProcessada(String mensagemId, Instant processadaEm) {
        this.mensagemId = mensagemId;
        this.processadaEm = processadaEm;
    }
}
