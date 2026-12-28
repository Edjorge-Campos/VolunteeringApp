package com.example.primeiraapp.ui.auth;

import android.os.Bundle;

import com.example.primeiraapp.repository.firebase.FirebaseAuthRepository;
import com.example.primeiraapp.ui.base.BaseActivity;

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
