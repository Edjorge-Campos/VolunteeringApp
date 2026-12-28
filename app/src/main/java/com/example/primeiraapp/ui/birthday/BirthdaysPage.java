package com.example.primeiraapp.ui.birthday;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.example.primeiraapp.R;
import com.example.primeiraapp.domain.BirthdayValidator;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.Birthday;
import com.example.primeiraapp.model.WhatsAppBotStatus;
import com.example.primeiraapp.model.WhatsAppExecutionLog;
import com.example.primeiraapp.model.WhatsAppGroupMember;
import com.example.primeiraapp.model.enums.BirthdayStatus;
import com.example.primeiraapp.model.enums.UserRole;
import com.example.primeiraapp.model.enums.WhatsAppSessionState;
import com.example.primeiraapp.repository.BirthdayRepository;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.repository.WhatsAppConfigRepository;
import com.example.primeiraapp.repository.firebase.FirebaseBirthdayRepository;
import com.example.primeiraapp.repository.firebase.FirebaseWhatsAppConfigRepository;
import com.example.primeiraapp.repository.firebase.FirestoreErrorMapper;
import com.example.primeiraapp.ui.base.BaseActivity;
import com.example.primeiraapp.util.DateFormatUtils;
import com.google.android.material.button.MaterialButton;

import java.util.Calendar;
import java.util.List;

public class BirthdaysPage extends BaseActivity implements BirthdayCardBinder.BirthdayActionListener {

    private final BirthdayRepository birthdayRepository = new FirebaseBirthdayRepository();
    private final WhatsAppConfigRepository whatsAppConfigRepository = new FirebaseWhatsAppConfigRepository();

    private BirthdayCardBinder birthdayCardBinder;
    private TextView badgeWhatsappStatus;
    private TextView txtWhatsappSummary;
    private TextView txtWhatsappLastLog;
    private MaterialButton btnOpenWhatsappSetup;
    private MaterialButton btnPickGroupMember;
    private MaterialButton btnPickPhoneContact;
    private EditText inputName;
    private EditText inputPhone;
    private EditText inputDate;
    private MaterialButton btnPickDate;
    private MaterialButton btnAddBirthday;
    private TextView emptyState;
    private LinearLayout listContainer;

    private UserRole currentUserRole = UserRole.VOLUNTEER;
    private WhatsAppConfigRepository.ListenerHandle whatsappStatusListener;
    private WhatsAppBotStatus latestWhatsappStatus = WhatsAppBotStatus.offline();
    private WhatsAppExecutionLog latestExecutionLog;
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

        birthdayCardBinder = new BirthdayCardBinder(this);
        badgeWhatsappStatus = findViewById(R.id.badgeWhatsappStatus);
        txtWhatsappSummary = findViewById(R.id.txtWhatsappSummary);
        txtWhatsappLastLog = findViewById(R.id.txtWhatsappLastLog);
        btnOpenWhatsappSetup = findViewById(R.id.btnOpenWhatsappSetup);
        btnPickGroupMember = findViewById(R.id.btnPickGroupMember);
        btnPickPhoneContact = findViewById(R.id.btnPickPhoneContact);
        inputName = findViewById(R.id.inputBirthdayName);
        inputPhone = findViewById(R.id.inputBirthdayPhone);
        inputDate = findViewById(R.id.inputBirthdayDate);
        btnPickDate = findViewById(R.id.btnPickDate);
        btnAddBirthday = findViewById(R.id.btnAddBirthday);
        emptyState = findViewById(R.id.birthdayEmptyState);
        listContainer = findViewById(R.id.birthdayListContainer);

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

        resolveRoleAndLoadBirthdays();
    }

    @Override
    protected void onStart() {
        super.onStart();
        whatsappStatusListener = whatsAppConfigRepository.observeStatus(new ResultCallback<WhatsAppBotStatus>() {
            @Override
            public void onSuccess(WhatsAppBotStatus status) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                latestWhatsappStatus = status != null ? status : WhatsAppBotStatus.offline();
                renderWhatsappStatusCard();
            }

            @Override
            public void onError(Exception error) {
                // Mantém o ecrã utilizável mesmo se as regras ainda não tiverem sido publicadas.
            }
        });
        whatsAppConfigRepository.getLatestExecutionLog(new ResultCallback<WhatsAppExecutionLog>() {
            @Override
            public void onSuccess(WhatsAppExecutionLog log) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                latestExecutionLog = log;
                renderWhatsappStatusCard();
            }

            @Override
            public void onError(Exception error) {
                // Silencioso.
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (whatsappStatusListener != null) {
            whatsappStatusListener.remove();
            whatsappStatusListener = null;
        }
    }

    private void renderWhatsappStatusCard() {
        WhatsAppSessionState effectiveState = latestWhatsappStatus.getEffectiveState(System.currentTimeMillis());
        badgeWhatsappStatus.setText(effectiveState.getBadgeLabel());

        if (effectiveState.isConnected()) {
            badgeWhatsappStatus.setBackgroundResource(R.drawable.bg_badge_subscribed);
            badgeWhatsappStatus.setTextColor(getColorCompat(R.color.status_subscribed_text));
            if (latestWhatsappStatus.hasSelectedGroup()) {
                txtWhatsappSummary.setText("Grupo ativo: " + latestWhatsappStatus.getDisplayGroupName());
            } else {
                txtWhatsappSummary.setText("WhatsApp ligado! Falta escolher o grupo de voluntários.");
            }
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

        if (latestExecutionLog != null) {
            txtWhatsappLastLog.setVisibility(View.VISIBLE);
            txtWhatsappLastLog.setText("Último envio: " + latestExecutionLog.getFriendlySummary());
        } else {
            txtWhatsappLastLog.setVisibility(View.GONE);
        }
    }

    private void openGroupMemberPicker() {
        List<WhatsAppGroupMember> members = latestWhatsappStatus.getGroupMembers();
        if (members.isEmpty()) {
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
                    if (inputDate.getText() == null || inputDate.getText().toString().trim().isEmpty()) {
                        showShortToast("Escolha agora o dia e mês de aniversário.");
                        openDatePicker();
                    }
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

    private void fillFromSelectedContact(Uri contactUri) {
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
            if (inputDate.getText() == null || inputDate.getText().toString().trim().isEmpty()) {
                showShortToast("Escolha agora o dia e mês de aniversário.");
                openDatePicker();
            }
        } catch (RuntimeException exception) {
            showShortToast("Não foi possível ler o contacto selecionado.");
        }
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
