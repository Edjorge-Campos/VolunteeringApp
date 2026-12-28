package com.edjorge.volunteeringapp.ui.birthday;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.Birthday;
import com.edjorge.volunteeringapp.model.WhatsAppBotStatus;
import com.edjorge.volunteeringapp.model.WhatsAppExecutionLog;
import com.edjorge.volunteeringapp.model.WhatsAppGroupMember;
import com.edjorge.volunteeringapp.model.enums.WhatsAppSessionState;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;
import com.edjorge.volunteeringapp.util.DateFormatUtils;
import com.google.android.material.button.MaterialButton;

import java.util.Calendar;
import java.util.List;

public class BirthdaysPage extends BaseActivity implements BirthdayAdapter.BirthdayActionListener {

    private BirthdaysViewModel viewModel;
    private BirthdayAdapter birthdayAdapter;

    private TextView badgeWhatsappStatus;
    private TextView txtWhatsappSummary;
    private TextView txtWhatsappLastLog;
    private EditText inputName;
    private EditText inputPhone;
    private EditText inputDate;
    private MaterialButton btnAddBirthday;
    private TextView emptyState;
    private RecyclerView recyclerView;

    private ActivityResultLauncher<Intent> contactPickerLauncher;

    @Override
    protected boolean requiresAdminAuthorization() {
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_birthdays_page);
        bindBackButton(R.id.btnBackBirthdays);

        viewModel = new ViewModelProvider(this).get(BirthdaysViewModel.class);
        birthdayAdapter = new BirthdayAdapter(this);

        badgeWhatsappStatus = findViewById(R.id.badgeWhatsappStatus);
        txtWhatsappSummary = findViewById(R.id.txtWhatsappSummary);
        txtWhatsappLastLog = findViewById(R.id.txtWhatsappLastLog);
        MaterialButton btnOpenWhatsappSetup = findViewById(R.id.btnOpenWhatsappSetup);
        MaterialButton btnPickGroupMember = findViewById(R.id.btnPickGroupMember);
        MaterialButton btnPickPhoneContact = findViewById(R.id.btnPickPhoneContact);
        inputName = findViewById(R.id.inputBirthdayName);
        inputPhone = findViewById(R.id.inputBirthdayPhone);
        inputDate = findViewById(R.id.inputBirthdayDate);
        MaterialButton btnPickDate = findViewById(R.id.btnPickDate);
        btnAddBirthday = findViewById(R.id.btnAddBirthday);
        emptyState = findViewById(R.id.birthdayEmptyState);
        recyclerView = findViewById(R.id.birthdayRecyclerView);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setNestedScrollingEnabled(false);
        recyclerView.setAdapter(birthdayAdapter);

        contactPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        fillFromSelectedContact(result.getData().getData());
                    }
                }
        );

        btnOpenWhatsappSetup.setOnClickListener(v ->
                startActivity(new Intent(this, WhatsAppSetupActivity.class))
        );
        btnPickGroupMember.setOnClickListener(v -> openGroupMemberPicker());
        btnPickPhoneContact.setOnClickListener(v -> openPhoneContactPicker());
        btnPickDate.setOnClickListener(v -> openDatePicker());
        btnAddBirthday.setOnClickListener(v -> submitBirthday());

        viewModel.getUiState().observe(this, this::renderBirthdaysState);
        viewModel.getWhatsappStatus().observe(this, status -> renderWhatsappStatusCard());
        viewModel.getLatestExecutionLog().observe(this, log -> renderWhatsappStatusCard());
        viewModel.getToastEvent().observe(this, event -> {
            if (event == null) {
                return;
            }
            if (event.isLongDuration()) {
                showLongToast(event.getMessage());
            } else {
                showShortToast(event.getMessage());
            }
            viewModel.consumeToastEvent();
        });
        viewModel.getClearFormEvent().observe(this, shouldClear -> {
            if (Boolean.TRUE.equals(shouldClear)) {
                inputName.setText("");
                inputPhone.setText("");
                inputDate.setText("");
                viewModel.consumeClearFormEvent();
            }
        });

        viewModel.initialize();
    }

    @Override
    protected void onStart() {
        super.onStart();
        viewModel.startObservingWhatsapp();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) {
            viewModel.stopObservingWhatsapp();
        }
    }

    private void renderBirthdaysState(BirthdaysViewModel.UiState state) {
        btnAddBirthday.setEnabled(!state.isSavingNew());
        btnAddBirthday.setText(state.isSavingNew() ? "A guardar…" : "Adicionar aniversário");

        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        String currentUid = currentUser != null ? currentUser.getUid() : null;
        birthdayAdapter.submitState(state, currentUid);

        if (state.isLoading()) {
            recyclerView.setVisibility(View.GONE);
            emptyState.setText("A carregar aniversários…");
            emptyState.setVisibility(View.VISIBLE);
            return;
        }

        if (state.getErrorMessage() != null) {
            recyclerView.setVisibility(View.GONE);
            emptyState.setText(state.getErrorMessage());
            emptyState.setVisibility(View.VISIBLE);
            return;
        }

        if (state.getBirthdays().isEmpty()) {
            recyclerView.setVisibility(View.GONE);
            emptyState.setText("Ainda não há aniversários registados.");
            emptyState.setVisibility(View.VISIBLE);
            return;
        }

        emptyState.setVisibility(View.GONE);
        recyclerView.setVisibility(View.VISIBLE);
    }

    private void renderWhatsappStatusCard() {
        WhatsAppBotStatus status = viewModel.getWhatsappStatus().getValue();
        if (status == null) {
            status = WhatsAppBotStatus.offline();
        }
        WhatsAppExecutionLog log = viewModel.getLatestExecutionLog().getValue();

        WhatsAppSessionState effectiveState = status.getEffectiveState(System.currentTimeMillis());
        badgeWhatsappStatus.setText(effectiveState.getBadgeLabel());

        if (effectiveState.isConnected()) {
            badgeWhatsappStatus.setBackgroundResource(R.drawable.bg_badge_subscribed);
            badgeWhatsappStatus.setTextColor(getColorCompat(R.color.status_subscribed_text));
            txtWhatsappSummary.setText(status.hasSelectedGroup()
                    ? "Grupo ativo: " + status.getDisplayGroupName()
                    : "WhatsApp ligado! Falta escolher o grupo de voluntários.");
        } else if (effectiveState == WhatsAppSessionState.OFFLINE) {
            badgeWhatsappStatus.setBackgroundResource(R.drawable.bg_badge_closed);
            badgeWhatsappStatus.setTextColor(getColorCompat(R.color.on_error_container));
            txtWhatsappSummary.setText("Servidor local desligado ou ainda não iniciado.");
        } else if (effectiveState == WhatsAppSessionState.SCAN_QR_CODE) {
            badgeWhatsappStatus.setBackgroundResource(R.drawable.bg_badge_warning);
            badgeWhatsappStatus.setTextColor(getColorCompat(R.color.status_warning_text));
            txtWhatsappSummary.setText("Toque em 'Configurar WhatsApp' para ligar a conta.");
        } else {
            badgeWhatsappStatus.setBackgroundResource(R.drawable.bg_badge_neutral);
            badgeWhatsappStatus.setTextColor(getColorCompat(R.color.text_secondary));
            txtWhatsappSummary.setText("A aguardar estado do serviço WhatsApp…");
        }

        if (log != null) {
            txtWhatsappLastLog.setVisibility(View.VISIBLE);
            txtWhatsappLastLog.setText("Último envio: " + log.getFriendlySummary());
        } else {
            txtWhatsappLastLog.setVisibility(View.GONE);
        }
    }

    private void openGroupMemberPicker() {
        WhatsAppBotStatus status = viewModel.getWhatsappStatus().getValue();
        List<WhatsAppGroupMember> members = status != null ? status.getGroupMembers() : null;
        if (members == null || members.isEmpty()) {
            showLongToast("Ligue o WhatsApp e selecione um grupo em 'Configurar WhatsApp' para escolher membros da lista.");
            return;
        }

        CharSequence[] labels = new CharSequence[members.size()];
        for (int i = 0; i < members.size(); i++) {
            labels[i] = members.get(i).getDisplayLabel();
        }

        new AlertDialog.Builder(this)
                .setTitle("Escolher membro do grupo")
                .setItems(labels, (dialog, which) -> {
                    WhatsAppGroupMember selected = members.get(which);
                    inputName.setText(selected.getDisplayName());
                    inputPhone.setText(selected.getPreferredContactInput());
                    promptDateIfEmpty();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void openPhoneContactPicker() {
        try {
            Intent pickIntent = new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
            contactPickerLauncher.launch(pickIntent);
        } catch (RuntimeException exception) {
            showShortToast("Não foi possível abrir a agenda de contactos neste dispositivo.");
        }
    }

    private void fillFromSelectedContact(@Nullable Uri contactUri) {
        if (contactUri == null) {
            return;
        }
        String[] projection = {
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
        };
        try (Cursor cursor = getContentResolver().query(contactUri, projection, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) {
                return;
            }
            int nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME);
            int numberIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);
            String name = nameIdx >= 0 ? cursor.getString(nameIdx) : "";
            String number = numberIdx >= 0 ? cursor.getString(numberIdx) : "";
            if (name != null && !name.trim().isEmpty()) {
                inputName.setText(name.trim());
            }
            if (number != null && !number.trim().isEmpty()) {
                inputPhone.setText(number.trim());
            }
            promptDateIfEmpty();
        } catch (RuntimeException exception) {
            showShortToast("Não foi possível ler o contacto selecionado.");
        }
    }

    private void promptDateIfEmpty() {
        if (inputDate.getText() == null || inputDate.getText().toString().trim().isEmpty()) {
            showShortToast("Escolha agora o dia e mês de aniversário.");
            openDatePicker();
        }
    }

    private void openDatePicker() {
        Calendar calendar = Calendar.getInstance();
        new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> inputDate.setText(
                        DateFormatUtils.formatDayMonth(dayOfMonth, month + 1)
                ),
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    private void submitBirthday() {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            showShortToast("Precisa de iniciar sessão primeiro.");
            navigateToLoginClearingTask();
            return;
        }
        viewModel.addBirthday(
                inputName.getText().toString(),
                inputPhone.getText().toString(),
                inputDate.getText().toString(),
                currentUser.getUid()
        );
    }

    @Override
    public void onToggleStatusRequested(Birthday birthday) {
        viewModel.toggleStatus(birthday);
    }

    @Override
    public void onDeleteRequested(Birthday birthday) {
        new AlertDialog.Builder(this)
                .setTitle("Remover aniversário")
                .setMessage("Remover o aniversário de " + birthday.getNome() + " (" + birthday.getFormattedDate() + ")?")
                .setPositiveButton("Remover", (dialog, which) -> viewModel.deleteBirthday(birthday))
                .setNegativeButton("Cancelar", null)
                .show();
    }
}
