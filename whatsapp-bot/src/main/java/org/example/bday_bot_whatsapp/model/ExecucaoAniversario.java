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

    @Column(name = "tentativas", nullable = false, columnDefinition = "integer default 0")
    private int tentativas;

    @Column(length = 1000)
    private String detalhe;

    protected ExecucaoAniversario() {
    }

    public ExecucaoAniversario(LocalDate dataExecucao, String estado, Instant atualizadaEm, String detalhe) {
        this(dataExecucao, estado, atualizadaEm, detalhe, 0);
    }

    public ExecucaoAniversario(
            LocalDate dataExecucao,
            String estado,
            Instant atualizadaEm,
            String detalhe,
            int tentativas
    ) {
        this.dataExecucao = dataExecucao;
        this.estado = estado;
        this.atualizadaEm = atualizadaEm;
        this.detalhe = detalhe;
        this.tentativas = tentativas;
    }

    public String getEstado() {
        return estado;
    }

    public Instant getAtualizadaEm() {
        return atualizadaEm;
    }

    public int getTentativas() {
        return tentativas;
    }

    public void iniciarNovaTentativa() {
        this.estado = "EM_EXECUCAO";
        this.atualizadaEm = Instant.now();
        this.tentativas++;
        this.detalhe = null;
    }

    public void concluir(String estado, String detalhe) {
        this.estado = estado;
        this.atualizadaEm = Instant.now();
        this.detalhe = detalhe;
    }
}
