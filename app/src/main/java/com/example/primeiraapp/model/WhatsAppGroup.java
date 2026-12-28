package com.example.primeiraapp.model;

import java.util.Objects;

/**
 * Grupo WhatsApp disponível para envio automático de parabéns.
 */
public final class WhatsAppGroup {

    private final String id;
    private final String name;

    public WhatsAppGroup(String id, String name) {
        this.id = id == null ? "" : id.trim();
        this.name = name == null ? "" : name.trim();
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDisplayName() {
        return name.isEmpty() ? id : name;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof WhatsAppGroup)) {
            return false;
        }
        WhatsAppGroup that = (WhatsAppGroup) o;
        return Objects.equals(id, that.id) && Objects.equals(name, that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name);
    }
}
