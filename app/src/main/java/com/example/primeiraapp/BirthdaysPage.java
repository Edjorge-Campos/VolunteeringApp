package com.example.primeiraapp;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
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
        com.example.primeiraapp.ui.SystemBarInsetsHelper.apply(this);

        birthdayRepository = new BirthdayRepository();
        firebaseAuth = FirebaseAuth.getInstance();

        inputName = findViewById(R.id.inputBirthdayName);
        inputPhone = findViewById(R.id.inputBirthdayPhone);
        inputDate = findViewById(R.id.inputBirthdayDate);
        btnPickDate = findViewById(R.id.btnPickDate);
        btnAddBirthday = findViewById(R.id.btnAddBirthday);
        emptyState = findViewById(R.id.birthdayEmptyState);
        listContainer = findViewById(R.id.birthdayListContainer);

        View backBtn = findViewById(R.id.btnBackBirthdays);
        if (backBtn != null) {
            backBtn.setOnClickListener(v -> finish());
        }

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
        btnAddBirthday.setText("A guardar…");

        birthdayRepository.adicionarAniversario(parsed, currentUser.getUid())
                .addOnSuccessListener(docRef -> {
                    btnAddBirthday.setEnabled(true);
                    btnAddBirthday.setText("Adicionar aniversário");
                    inputName.setText("");
                    inputPhone.setText("");
                    inputDate.setText("");
                    Toast.makeText(this, "Aniversário guardado! O bot enviará parabéns no dia.", Toast.LENGTH_SHORT).show();
                    loadBirthdays();
                })
                .addOnFailureListener(error -> {
                    btnAddBirthday.setEnabled(true);
                    btnAddBirthday.setText("Adicionar aniversário");
                    Toast.makeText(this, "Erro ao guardar: " + error.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void loadBirthdays() {
        listContainer.removeAllViews();
        emptyState.setText("A carregar aniversários…");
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
            card.setRadius(dpToPx(16));
            card.setCardElevation(0f);
            card.setCardBackgroundColor(getResources().getColor(R.color.surface));
            card.setStrokeWidth(dpToPx(1));
            card.setStrokeColor(getResources().getColor(R.color.card_stroke));

            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            int pad = dpToPx(16);
            content.setPadding(pad, pad, pad, pad);

            // Linha superior: Ícone + Nome e Contacto + Badge de estado
            LinearLayout headerRow = new LinearLayout(this);
            headerRow.setOrientation(LinearLayout.HORIZONTAL);
            headerRow.setGravity(Gravity.CENTER_VERTICAL);

            FrameLayout iconBox = new FrameLayout(this);
            LinearLayout.LayoutParams iconBoxParams = new LinearLayout.LayoutParams(dpToPx(44), dpToPx(44));
            iconBox.setLayoutParams(iconBoxParams);
            iconBox.setBackgroundResource(R.drawable.bg_icon_badge_amber);

            ImageView icon = new ImageView(this);
            FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(dpToPx(20), dpToPx(20), Gravity.CENTER);
            icon.setLayoutParams(iconParams);
            icon.setImageResource(R.drawable.ic_cake);
            icon.setImageTintList(ColorStateList.valueOf(getResources().getColor(R.color.secondary)));
            iconBox.addView(icon);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams textColParams = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            );
            textColParams.setMargins(dpToPx(14), 0, dpToPx(10), 0);
            textCol.setLayoutParams(textColParams);

            TextView title = new TextView(this);
            title.setText(birthday.getNome());
            title.setTextColor(getResources().getColor(R.color.text_primary));
            title.setTextSize(16f);
            title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            textCol.addView(title);

            String phoneLabel = (birthday.getTelefone() != null && !birthday.getTelefone().isEmpty())
                    ? birthday.getTelefone()
                    : birthday.getWhatsappId();
            TextView details = new TextView(this);
            details.setText(birthday.getFormattedDate() + " · " + phoneLabel);
            details.setTextColor(getResources().getColor(R.color.text_secondary));
            details.setTextSize(13f);
            details.setPadding(0, dpToPx(2), 0, 0);
            textCol.addView(details);

            TextView statusBadge = new TextView(this);
            statusBadge.setText(birthday.isAtivo() ? "Ativo" : "Pausado");
            statusBadge.setTextSize(11f);
            statusBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            statusBadge.setPadding(dpToPx(10), dpToPx(5), dpToPx(10), dpToPx(5));
            if (birthday.isAtivo()) {
                statusBadge.setBackgroundResource(R.drawable.bg_badge_subscribed);
                statusBadge.setTextColor(getResources().getColor(R.color.status_subscribed_text));
            } else {
                statusBadge.setBackgroundResource(R.drawable.bg_badge_warning);
                statusBadge.setTextColor(getResources().getColor(R.color.status_warning_text));
            }

            headerRow.addView(iconBox);
            headerRow.addView(textCol);
            headerRow.addView(statusBadge);
            content.addView(headerRow);

            boolean canManage = isAdmin || (currentUid != null && currentUid.equals(birthday.getCreatedBy()));
            if (canManage) {
                View divider = new View(this);
                LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(1)
                );
                divParams.setMargins(0, dpToPx(14), 0, dpToPx(12));
                divider.setLayoutParams(divParams);
                divider.setBackgroundColor(getResources().getColor(R.color.divider));
                content.addView(divider);

                LinearLayout actions = new LinearLayout(this);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                actions.setGravity(Gravity.END);

                MaterialButton toggleButton = new MaterialButton(
                        this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
                );
                LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(
                        0, dpToPx(42), 1f
                );
                toggleParams.setMargins(0, 0, dpToPx(8), 0);
                toggleButton.setLayoutParams(toggleParams);
                toggleButton.setText(birthday.isAtivo() ? "Pausar envio" : "Ativar envio");
                toggleButton.setAllCaps(false);
                toggleButton.setTextSize(13f);
                toggleButton.setInsetTop(0);
                toggleButton.setInsetBottom(0);
                toggleButton.setCornerRadius(dpToPx(10));
                toggleButton.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.surface_subtle)));
                toggleButton.setStrokeColor(ColorStateList.valueOf(getResources().getColor(R.color.input_stroke)));
                toggleButton.setStrokeWidth(dpToPx(1));
                toggleButton.setTextColor(getResources().getColor(R.color.text_primary));
                toggleButton.setOnClickListener(v -> toggleBirthdayStatus(birthday, toggleButton));

                MaterialButton deleteButton = new MaterialButton(
                        this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
                );
                LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, dpToPx(42)
                );
                deleteButton.setLayoutParams(deleteParams);
                deleteButton.setText("Remover");
                deleteButton.setAllCaps(false);
                deleteButton.setTextSize(13f);
                deleteButton.setInsetTop(0);
                deleteButton.setInsetBottom(0);
                deleteButton.setCornerRadius(dpToPx(10));
                deleteButton.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.error_container)));
                deleteButton.setStrokeColor(ColorStateList.valueOf(getResources().getColor(R.color.error_stroke)));
                deleteButton.setStrokeWidth(dpToPx(1));
                deleteButton.setTextColor(getResources().getColor(R.color.on_error_container));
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
