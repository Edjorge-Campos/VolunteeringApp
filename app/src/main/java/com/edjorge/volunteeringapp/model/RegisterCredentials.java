package com.edjorge.volunteeringapp.model;

import java.util.Objects;

public final class RegisterCredentials {
    private final String name;
    private final String email;
    private final String password;
    private final String passwordConfirmation;

    public RegisterCredentials(
            String name,
            String email,
            String password,
            String passwordConfirmation
    ) {
        this.name = name == null ? "" : name.trim();
        this.email = email == null ? "" : email.trim();
        this.password = password == null ? "" : password;
        this.passwordConfirmation = passwordConfirmation == null ? "" : passwordConfirmation;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    public String getPasswordConfirmation() {
        return passwordConfirmation;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RegisterCredentials)) return false;
        RegisterCredentials that = (RegisterCredentials) o;
        return Objects.equals(name, that.name)
                && Objects.equals(email, that.email)
                && Objects.equals(password, that.password)
                && Objects.equals(passwordConfirmation, that.passwordConfirmation);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, email, password, passwordConfirmation);
    }

    @Override
    public String toString() {
        return "RegisterCredentials{name='" + name + "', email='" + email + "', password='[PROTECTED]'}";
    }
}
