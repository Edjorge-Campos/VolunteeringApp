package org.example.bday_bot_whatsapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "execucoes_aniversario")
public class ExecucaoAniversario {

    @Id
    @Column(name = "data_execucao", nullable = false)
    private LocalDate dataExecucao;

    @Column(nullable = false, length = 40)
    private String estado;

    @Column(name = "atualizada_em", nullable = false)
    private Instant atualizadaEm;

    @Column(length = 1000)
    private String detalhe;

    protected ExecucaoAniversario() {
    }

    public ExecucaoAniversario(LocalDate dataExecucao, String estado, Instant atualizadaEm, String detalhe) {
        this.dataExecucao = dataExecucao;
        this.estado = estado;
        this.atualizadaEm = atualizadaEm;
        this.detalhe = detalhe;
    }

    public String getEstado() {
        return estado;
    }

    public void concluir(String estado, String detalhe) {
        this.estado = estado;
        this.atualizadaEm = Instant.now();
        this.detalhe = detalhe;
    }
}
