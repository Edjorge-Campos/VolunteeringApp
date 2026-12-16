package com.example.primeiraapp.ui.birthday;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.primeiraapp.R;
import com.example.primeiraapp.domain.BirthdayValidator;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.Birthday;
import com.example.primeiraapp.model.enums.BirthdayStatus;
import com.example.primeiraapp.model.enums.UserRole;
import com.example.primeiraapp.repository.BirthdayRepository;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.repository.firebase.FirebaseBirthdayRepository;
import com.example.primeiraapp.repository.firebase.FirestoreErrorMapper;
import com.example.primeiraapp.ui.base.BaseActivity;
import com.example.primeiraapp.util.DateFormatUtils;
import com.google.android.material.button.MaterialButton;

import java.util.Calendar;
import java.util.List;

public class BirthdaysPage extends BaseActivity implements BirthdayCardBinder.BirthdayActionListener {

    private final BirthdayRepository birthdayRepository = new FirebaseBirthdayRepository();

    private BirthdayCardBinder birthdayCardBinder;
    private EditText inputName;
    private EditText inputPhone;
    private EditText inputDate;
    private MaterialButton btnPickDate;
    private MaterialButton btnAddBirthday;
    private TextView emptyState;
    private LinearLayout listContainer;

    private UserRole currentUserRole = UserRole.VOLUNTEER;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_birthdays_page);
        bindBackButton(R.id.btnBackBirthdays);

        birthdayCardBinder = new BirthdayCardBinder(this);
        inputName = findViewById(R.id.inputBirthdayName);
        inputPhone = findViewById(R.id.inputBirthdayPhone);
        inputDate = findViewById(R.id.inputBirthdayDate);
        btnPickDate = findViewById(R.id.btnPickDate);
        btnAddBirthday = findViewById(R.id.btnAddBirthday);
        emptyState = findViewById(R.id.birthdayEmptyState);
        listContainer = findViewById(R.id.birthdayListContainer);

        btnPickDate.setOnClickListener(v -> openDatePicker());
        btnAddBirthday.setOnClickListener(v -> submitBirthday());

        resolveRoleAndLoadBirthdays();
    }

    private void resolveRoleAndLoadBirthdays() {
        authRepository.resolveCurrentUserRole(new ResultCallback<UserRole>() {
            @Override
            public void onSuccess(UserRole role) {
                currentUserRole = role != null ? role : UserRole.VOLUNTEER;
                loadBirthdays();
            }

            @Override
            public void onError(Exception error) {
                currentUserRole = UserRole.VOLUNTEER;
                loadBirthdays();
            }
        });
    }

    private void openDatePicker() {
        Calendar calendar = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> inputDate.setText(
                        DateFormatUtils.formatDayMonth(dayOfMonth, month + 1)
                ),
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }

    private void submitBirthday() {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            showShortToast("Precisa de iniciar sessão primeiro.");
            navigateToLoginClearingTask();
            return;
        }

        BirthdayValidator.ParsedBirthdayInput parsed;
        try {
            parsed = BirthdayValidator.validate(
                    inputName.getText().toString(),
                    inputPhone.getText().toString(),
                    inputDate.getText().toString()
            );
        } catch (IllegalArgumentException validationError) {
            showLongToast(validationError.getMessage());
            return;
        }

        btnAddBirthday.setEnabled(false);
        btnAddBirthday.setText("A guardar…");

        birthdayRepository.addBirthday(parsed, currentUser.getUid(), new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                btnAddBirthday.setEnabled(true);
                btnAddBirthday.setText("Adicionar aniversário");
                inputName.setText("");
                inputPhone.setText("");
                inputDate.setText("");
                showShortToast("Aniversário guardado! O bot enviará parabéns no dia.");
                loadBirthdays();
            }

            @Override
            public void onError(Exception error) {
                btnAddBirthday.setEnabled(true);
                btnAddBirthday.setText("Adicionar aniversário");
                showLongToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível guardar o aniversário."
                ));
            }
        });
    }

    private void loadBirthdays() {
        listContainer.removeAllViews();
        emptyState.setText("A carregar aniversários…");
        emptyState.setVisibility(View.VISIBLE);

        birthdayRepository.getAllBirthdays(new ResultCallback<List<Birthday>>() {
            @Override
            public void onSuccess(List<Birthday> birthdays) {
                renderBirthdays(birthdays);
            }

            @Override
            public void onError(Exception error) {
                emptyState.setText("Não foi possível carregar os aniversários.");
                emptyState.setVisibility(View.VISIBLE);
                showLongToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível carregar os aniversários."
                ));
            }
        });
    }

    private void renderBirthdays(List<Birthday> birthdays) {
        listContainer.removeAllViews();
        if (birthdays == null || birthdays.isEmpty()) {
            emptyState.setText("Ainda não há aniversários registados.");
            emptyState.setVisibility(View.VISIBLE);
            return;
        }

        emptyState.setVisibility(View.GONE);
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        String currentUid = currentUser != null ? currentUser.getUid() : null;

        for (Birthday birthday : birthdays) {
            boolean canManage = birthday.canBeManagedBy(currentUid, currentUserRole);
            listContainer.addView(birthdayCardBinder.createCard(birthday, canManage, this));
        }
    }

    @Override
    public void onToggleStatusRequested(Birthday birthday, Button actionButton) {
        actionButton.setEnabled(false);
        BirthdayStatus nextStatus = birthday.getStatus().toggle();

        birthdayRepository.updateActiveStatus(birthday, nextStatus.isActive(), new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                showShortToast(nextStatus.getFeedbackMessage());
                loadBirthdays();
            }

            @Override
            public void onError(Exception error) {
                actionButton.setEnabled(true);
                showLongToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível atualizar o estado do aniversário."
                ));
            }
        });
    }

    @Override
    public void onDeleteRequested(Birthday birthday) {
        new AlertDialog.Builder(this)
                .setTitle("Remover aniversário")
                .setMessage("Remover o aniversário de " + birthday.getNome() + " (" + birthday.getFormattedDate() + ")?")
                .setPositiveButton("Remover", (dialog, which) -> deleteBirthday(birthday))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void deleteBirthday(Birthday birthday) {
        birthdayRepository.deleteBirthday(birthday.getId(), new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                showShortToast("Aniversário removido.");
                loadBirthdays();
            }

            @Override
            public void onError(Exception error) {
                showLongToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível remover o aniversário."
                ));
            }
        });
    }
}
