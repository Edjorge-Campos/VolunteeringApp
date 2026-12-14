package org.example.bday_bot_whatsapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "aniversariantes")
public class Aniversariante {

    @Id
    @Column(name = "whatsapp_id", nullable = false, length = 160)
    private String whatsappId;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false)
    private int dia;

    @Column(nullable = false)
    private int mes;

    protected Aniversariante() {
    }

    public Aniversariante(String whatsappId, String nome, int dia, int mes) {
        this.whatsappId = whatsappId;
        this.nome = nome;
        this.dia = dia;
        this.mes = mes;
    }

    public String getWhatsappId() {
        return whatsappId;
    }

    public String getNome() {
        return nome;
    }

    public int getDia() {
        return dia;
    }

    public int getMes() {
        return mes;
    }

    public void atualizar(String nome, int dia, int mes) {
        this.nome = nome;
        this.dia = dia;
        this.mes = mes;
    }
}
