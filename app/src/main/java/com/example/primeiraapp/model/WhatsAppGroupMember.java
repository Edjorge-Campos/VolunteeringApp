package com.example.primeiraapp.model;

import java.util.Objects;

/**
 * Participante do grupo WhatsApp selecionado, sincronizado pelo {@code whatsapp-bot}
 * para permitir adicionar aniversariantes sem escrever números manualmente.
 */
public final class WhatsAppGroupMember {

    private final String whatsappId;
    private final String displayName;
    private final String phone;

    public WhatsAppGroupMember(String whatsappId, String displayName, String phone) {
        this.whatsappId = whatsappId == null ? "" : whatsappId.trim();
        this.displayName = displayName == null ? "" : displayName.trim();
        this.phone = phone == null ? "" : phone.trim();
    }

    public String getWhatsappId() {
        return whatsappId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPhone() {
        return phone;
    }

    public String getDisplayLabel() {
        String name = displayName.isEmpty() ? getPreferredContactInput() : displayName;
        if (!phone.isEmpty() && !name.contains(phone)) {
            String formattedPhone = phone.startsWith("+") ? phone : "+" + phone;
            return name + " (" + formattedPhone + ")";
        }
        return name;
    }

    public String getPreferredContactInput() {
        return !phone.isEmpty() ? phone : whatsappId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof WhatsAppGroupMember)) {
            return false;
        }
        WhatsAppGroupMember that = (WhatsAppGroupMember) o;
        return Objects.equals(whatsappId, that.whatsappId)
                && Objects.equals(displayName, that.displayName)
                && Objects.equals(phone, that.phone);
    }

    @Override
    public int hashCode() {
        return Objects.hash(whatsappId, displayName, phone);
    }
}
