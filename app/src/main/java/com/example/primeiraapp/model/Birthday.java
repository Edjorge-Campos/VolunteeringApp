package com.example.primeiraapp.model;

import androidx.annotation.Nullable;

import com.example.primeiraapp.model.enums.BirthdayStatus;
import com.example.primeiraapp.model.enums.UserRole;
import com.example.primeiraapp.util.DateFormatUtils;
import com.google.firebase.firestore.Exclude;

import java.util.Comparator;
import java.util.Objects;

/**
 * Modelo de domínio de um aniversariante na coleção {@code aniversarios},
 * partilhada com o serviço {@code whatsapp-bot}.
 */
public class Birthday {

    public static final Comparator<Birthday> NATURAL_ORDER = Comparator
            .comparingInt(Birthday::getMes)
            .thenComparingInt(Birthday::getDia)
            .thenComparing(
                    b -> b.getNome() == null ? "" : b.getNome(),
                    String.CASE_INSENSITIVE_ORDER
            );

    @Exclude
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

    @Exclude
    public String getId() {
        return id;
    }

    @Exclude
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

    @Exclude
    public BirthdayStatus getStatus() {
        return BirthdayStatus.fromBoolean(ativo);
    }

    @Exclude
    public String getFormattedDate() {
        return DateFormatUtils.formatDayMonth(dia, mes);
    }

    @Exclude
    public String getDisplayContact() {
        if (telefone != null && !telefone.trim().isEmpty()) {
            return telefone.trim();
        }
        return whatsappId == null ? "" : whatsappId.trim();
    }

    @Exclude
    public boolean canBeManagedBy(@Nullable String currentUserId, @Nullable UserRole role) {
        if (role != null && role.isAdmin()) {
            return true;
        }
        return currentUserId != null
                && !currentUserId.trim().isEmpty()
                && currentUserId.equals(createdBy);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Birthday)) return false;
        Birthday birthday = (Birthday) o;
        return dia == birthday.dia
                && mes == birthday.mes
                && ativo == birthday.ativo
                && Objects.equals(id, birthday.id)
                && Objects.equals(nome, birthday.nome)
                && Objects.equals(telefone, birthday.telefone)
                && Objects.equals(whatsappId, birthday.whatsappId)
                && Objects.equals(createdBy, birthday.createdBy);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, nome, telefone, whatsappId, dia, mes, ativo, createdBy);
    }

    @Override
    public String toString() {
        return "Birthday{id='" + id + "', nome='" + nome + "', data=" + getFormattedDate() + ", ativo=" + ativo + '}';
    }
}
