package com.edjorge.volunteeringapp.ui.auth;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.domain.RegisterUserUseCase;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseUserRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirestoreErrorMapper;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;
import com.edjorge.volunteeringapp.util.AppLogger;

public class RegisterMenu extends BaseActivity {

    public static final String EXTRA_INITIAL_NAME = "com.edjorge.volunteeringapp.EXTRA_INITIAL_NAME";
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

        String initialName = getIntent().getStringExtra(EXTRA_INITIAL_NAME);
        if (initialName == null || initialName.trim().isEmpty()) {
            AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
            if (currentUser != null) {
                initialName = currentUser.getDisplayName();
            }
        }
        if (initialName != null && !initialName.trim().isEmpty()) {
            nameInput.setText(initialName.trim());
        }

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
