package com.example.primeiraapp.ui.auth;

import android.os.Bundle;

import com.example.primeiraapp.repository.firebase.FirebaseAuthRepository;
import com.example.primeiraapp.ui.base.BaseActivity;

/**
 * Ecrã de auto-registo desativado em produção; as contas são criadas por um administrador
 * na Firebase e os respetivos acessos são determinados pelo papel da conta.
 */
public class RegisterActivity extends BaseActivity {

    @Override
    protected boolean requiresAuthentication() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        showLongToast(FirebaseAuthRepository.REGISTRATION_DISABLED_MESSAGE);
        finish();
    }
}
