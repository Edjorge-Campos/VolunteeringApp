package com.example.primeiraapp.ui.auth;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;

import com.example.primeiraapp.R;
import com.example.primeiraapp.domain.RegisterUserUseCase;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.repository.firebase.FirebaseUserRepository;
import com.example.primeiraapp.repository.firebase.FirestoreErrorMapper;
import com.example.primeiraapp.ui.base.BaseActivity;
import com.example.primeiraapp.util.AppLogger;

public class RegisterMenu extends BaseActivity {

    private static final String TAG = "RegisterMenu";

    private EditText nameInput;
    private Spinner spinner;
    private Button saveButton;
    private RegisterUserUseCase registerUserUseCase;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        registerUserUseCase = new RegisterUserUseCase(authRepository, new FirebaseUserRepository());

        setContentView(R.layout.activity_register_menu);

        nameInput = findViewById(R.id.name);
        spinner = findViewById(R.id.spinner);
        saveButton = findViewById(R.id.btnSaveRegistration);

        String[] options = getResources().getStringArray(R.array.opcoes_spinner);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.item_spinner_selected, options);
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        spinner.setAdapter(adapter);

        saveButton.setOnClickListener(view -> saveProfile());
    }

    private void saveProfile() {
        saveButton.setEnabled(false);
        saveButton.setText(R.string.register_saving);

        String name = nameInput.getText().toString();
        String availability = spinner.getSelectedItem() == null
                ? ""
                : spinner.getSelectedItem().toString();

        registerUserUseCase.saveProfile(name, availability, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                showShortToast(R.string.register_success);
                navigateToHomeClearingTask();
            }

            @Override
            public void onError(Exception error) {
                saveButton.setEnabled(true);
                saveButton.setText(R.string.register_continue);
                AppLogger.e(TAG, "Erro ao guardar perfil", error);
                showLongToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        getString(R.string.register_error)
                ));
            }
        });
    }
}
