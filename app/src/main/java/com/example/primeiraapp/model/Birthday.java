package com.example.primeiraapp.model;

import java.util.Locale;

public class Birthday {

    private String id;
    private String nome;
    private String telefone;
    private String whatsappId;
    private int dia;
    private int mes;
    private boolean ativo;
    private String createdBy;

    public Birthday() {
    }

    public Birthday(
            String id,
            String nome,
            String telefone,
            String whatsappId,
            int dia,
            int mes,
            boolean ativo,
            String createdBy
    ) {
        this.id = id;
        this.nome = nome;
        this.telefone = telefone;
        this.whatsappId = whatsappId;
        this.dia = dia;
        this.mes = mes;
        this.ativo = ativo;
        this.createdBy = createdBy;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getTelefone() {
        return telefone;
    }

    public void setTelefone(String telefone) {
        this.telefone = telefone;
    }

    public String getWhatsappId() {
        return whatsappId;
    }

    public void setWhatsappId(String whatsappId) {
        this.whatsappId = whatsappId;
    }

    public int getDia() {
        return dia;
    }

    public void setDia(int dia) {
        this.dia = dia;
    }

    public int getMes() {
        return mes;
    }

    public void setMes(int mes) {
        this.mes = mes;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getFormattedDate() {
        return String.format(Locale.getDefault(), "%02d/%02d", dia, mes);
    }
}
