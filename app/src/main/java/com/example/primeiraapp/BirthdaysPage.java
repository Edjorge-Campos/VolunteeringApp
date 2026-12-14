package com.example.primeiraapp;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.primeiraapp.data.BirthdayCallback;
import com.example.primeiraapp.data.BirthdayRepository;
import com.example.primeiraapp.domain.BirthdayValidator;
import com.example.primeiraapp.model.Birthday;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class BirthdaysPage extends AppCompatActivity {

    private BirthdayRepository birthdayRepository;
    private FirebaseAuth firebaseAuth;

    private EditText inputName;
    private EditText inputPhone;
    private EditText inputDate;
    private MaterialButton btnPickDate;
    private MaterialButton btnAddBirthday;
    private TextView emptyState;
    private LinearLayout listContainer;

    private boolean isAdmin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_birthdays_page);

        birthdayRepository = new BirthdayRepository();
        firebaseAuth = FirebaseAuth.getInstance();

        inputName = findViewById(R.id.inputBirthdayName);
        inputPhone = findViewById(R.id.inputBirthdayPhone);
        inputDate = findViewById(R.id.inputBirthdayDate);
        btnPickDate = findViewById(R.id.btnPickDate);
        btnAddBirthday = findViewById(R.id.btnAddBirthday);
        emptyState = findViewById(R.id.birthdayEmptyState);
        listContainer = findViewById(R.id.birthdayListContainer);

        btnPickDate.setOnClickListener(v -> openDatePicker());
        btnAddBirthday.setOnClickListener(v -> submitBirthday());

        checkAdminClaimAndLoad();
    }

    private void checkAdminClaimAndLoad() {
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            loadBirthdays();
            return;
        }

        currentUser.getIdToken(false)
                .addOnSuccessListener(result -> {
                    Object adminClaim = result.getClaims().get("admin");
                    isAdmin = Boolean.TRUE.equals(adminClaim);
                    loadBirthdays();
                })
                .addOnFailureListener(error -> loadBirthdays());
    }

    private void openDatePicker() {
        Calendar calendar = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> inputDate.setText(
                        String.format(Locale.getDefault(), "%02d/%02d", dayOfMonth, month + 1)
                ),
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }

    private void submitBirthday() {
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Precisa de iniciar sessão primeiro.", Toast.LENGTH_SHORT).show();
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
            Toast.makeText(this, validationError.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }

        btnAddBirthday.setEnabled(false);
        btnAddBirthday.setText("A guardar...");

        birthdayRepository.adicionarAniversario(parsed, currentUser.getUid())
                .addOnSuccessListener(docRef -> {
                    btnAddBirthday.setEnabled(true);
                    btnAddBirthday.setText("Adicionar Aniversário");
                    inputName.setText("");
                    inputPhone.setText("");
                    inputDate.setText("");
                    Toast.makeText(this, "Aniversário guardado! O bot enviará parabéns no dia.", Toast.LENGTH_SHORT).show();
                    loadBirthdays();
                })
                .addOnFailureListener(error -> {
                    btnAddBirthday.setEnabled(true);
                    btnAddBirthday.setText("Adicionar Aniversário");
                    Toast.makeText(this, "Erro ao guardar: " + error.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void loadBirthdays() {
        listContainer.removeAllViews();
        emptyState.setText("A carregar aniversários...");
        emptyState.setVisibility(View.VISIBLE);

        birthdayRepository.carregarAniversarios(new BirthdayCallback() {
            @Override
            public void onSuccess(List<Birthday> birthdays) {
                renderBirthdays(birthdays);
            }

            @Override
            public void onError(Exception error) {
                emptyState.setText("Não foi possível carregar os aniversários.");
                emptyState.setVisibility(View.VISIBLE);
                Toast.makeText(BirthdaysPage.this,
                        "Erro ao carregar aniversários: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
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
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        String currentUid = currentUser != null ? currentUser.getUid() : null;

        for (Birthday birthday : birthdays) {
            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            cardParams.setMargins(0, 0, 0, dpToPx(12));
            card.setLayoutParams(cardParams);
            card.setRadius(dpToPx(12));
            card.setCardElevation(0f);
            card.setStrokeWidth(dpToPx(1));
            card.setStrokeColor(getResources().getColor(R.color.card_stroke));

            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            int pad = dpToPx(16);
            content.setPadding(pad, pad, pad, pad);

            TextView title = new TextView(this);
            title.setText("🎂 " + birthday.getNome() + " — " + birthday.getFormattedDate());
            title.setTextColor(getResources().getColor(R.color.text_primary));
            title.setTextSize(16f);
            content.addView(title);

            TextView details = new TextView(this);
            String phoneLabel = (birthday.getTelefone() != null && !birthday.getTelefone().isEmpty())
                    ? birthday.getTelefone()
                    : birthday.getWhatsappId();
            String statusLabel = birthday.isAtivo() ? "Envio automático ativo" : "Envio pausado";
            details.setText("WhatsApp: " + phoneLabel + "\nEstado: " + statusLabel);
            details.setTextColor(getResources().getColor(R.color.text_secondary));
            details.setTextSize(13f);
            details.setPadding(0, dpToPx(6), 0, 0);
            content.addView(details);

            boolean canManage = isAdmin || (currentUid != null && currentUid.equals(birthday.getCreatedBy()));
            if (canManage) {
                LinearLayout actions = new LinearLayout(this);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                actions.setPadding(0, dpToPx(10), 0, 0);

                Button toggleButton = new Button(this);
                toggleButton.setText(birthday.isAtivo() ? "Pausar" : "Ativar");
                toggleButton.setAllCaps(false);
                toggleButton.setOnClickListener(v -> toggleBirthdayStatus(birthday, toggleButton));

                Button deleteButton = new Button(this);
                deleteButton.setText("Remover");
                deleteButton.setAllCaps(false);
                deleteButton.setTextColor(getResources().getColor(R.color.error));
                deleteButton.setOnClickListener(v -> confirmDelete(birthday));

                actions.addView(toggleButton);
                actions.addView(deleteButton);
                content.addView(actions);
            }

            card.addView(content);
            listContainer.addView(card);
        }
    }

    private void toggleBirthdayStatus(Birthday birthday, Button button) {
        button.setEnabled(false);
        boolean nextState = !birthday.isAtivo();
        birthdayRepository.atualizarEstado(birthday, nextState)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this,
                            nextState ? "Envio automático ativado." : "Envio automático pausado.",
                            Toast.LENGTH_SHORT).show();
                    loadBirthdays();
                })
                .addOnFailureListener(error -> {
                    button.setEnabled(true);
                    Toast.makeText(this, "Erro ao atualizar: " + error.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void confirmDelete(Birthday birthday) {
        new AlertDialog.Builder(this)
                .setTitle("Remover aniversário")
                .setMessage("Remover o aniversário de " + birthday.getNome() + " (" + birthday.getFormattedDate() + ")?")
                .setPositiveButton("Remover", (dialog, which) -> deleteBirthday(birthday))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void deleteBirthday(Birthday birthday) {
        birthdayRepository.removerAniversario(birthday.getId())
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Aniversário removido.", Toast.LENGTH_SHORT).show();
                    loadBirthdays();
                })
                .addOnFailureListener(error ->
                        Toast.makeText(this, "Erro ao remover: " + error.getMessage(), Toast.LENGTH_LONG).show()
                );
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
