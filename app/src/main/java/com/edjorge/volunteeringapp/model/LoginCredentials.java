package com.edjorge.volunteeringapp.model;

import java.util.Objects;

public final class LoginCredentials {
    private final String email;
    private final String password;

    public LoginCredentials(String email, String password) {
        this.email = email == null ? "" : email.trim();
        this.password = password == null ? "" : password;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LoginCredentials)) return false;
        LoginCredentials that = (LoginCredentials) o;
        return Objects.equals(email, that.email)
                && Objects.equals(password, that.password);
    }

    @Override
    public int hashCode() {
        return Objects.hash(email, password);
    }

    @Override
    public String toString() {
        return "LoginCredentials{email='" + email + "', password='[PROTECTED]'}";
    }
}
