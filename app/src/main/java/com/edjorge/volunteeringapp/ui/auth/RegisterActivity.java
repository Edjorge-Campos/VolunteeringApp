package com.edjorge.volunteeringapp.ui.auth;

import android.os.Bundle;

import com.edjorge.volunteeringapp.repository.firebase.FirebaseAuthRepository;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;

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
