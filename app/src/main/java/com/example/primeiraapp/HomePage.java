package com.example.primeiraapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.primeiraapp.data.ShiftCallback;
import com.example.primeiraapp.data.ShiftRepository;
import com.example.primeiraapp.model.Shift;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class HomePage extends AppCompatActivity {

    private static final Locale PT_PT = new Locale("pt", "PT");

    Button schedules, account, availability, birthdays;

    private TextView greetingText;
    private TextView dateText;
    private TextView avatarInitial;
    private TextView summaryHeadline;
    private TextView summaryDetail;
    private TextView availabilityBadge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home_page);
        com.example.primeiraapp.ui.SystemBarInsetsHelper.apply(this);

        schedules = findViewById(R.id.SchButton);
        account = findViewById(R.id.AccButton);
        availability = findViewById(R.id.dispButton);
        birthdays = findViewById(R.id.BdayButton);

        greetingText = findViewById(R.id.homeGreetingText);
        dateText = findViewById(R.id.homeDateText);
        avatarInitial = findViewById(R.id.homeAvatarInitial);
        summaryHeadline = findViewById(R.id.homeSummaryHeadline);
        summaryDetail = findViewById(R.id.homeSummaryDetail);
        availabilityBadge = findViewById(R.id.homeAvailabilityBadge);

        schedules.setOnClickListener(view -> {
            Intent goToSchedules = new Intent(HomePage.this, SchedulePage.class);
            startActivity(goToSchedules);
        });

        account.setOnClickListener(view -> {
            Intent goToAccount = new Intent(HomePage.this, AccountPage.class);
            startActivity(goToAccount);
        });

        availability.setOnClickListener(view -> {
            Intent goToDisponibility = new Intent(HomePage.this, Disponibility.class);
            startActivity(goToDisponibility);
        });

        birthdays.setOnClickListener(view -> {
            Intent goToBirthdays = new Intent(HomePage.this, BirthdaysPage.class);
            startActivity(goToBirthdays);
        });

        bindCardDelegates();
        renderTodayDate();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadDashboardSummary();
    }

    private void bindCardDelegates() {
        delegateClick(R.id.cardSchedules, schedules);
        delegateClick(R.id.cardAvailability, availability);
        delegateClick(R.id.cardBirthdays, birthdays);
        delegateClick(R.id.cardAccount, account);
        delegateClick(R.id.homeSummaryCard, schedules);
        delegateClick(R.id.homeProfileAvatar, account);
    }

    private void delegateClick(int viewId, Button targetButton) {
        View view = findViewById(viewId);
        if (view != null && targetButton != null) {
            view.setOnClickListener(v -> targetButton.performClick());
        }
    }

    private void renderTodayDate() {
        if (dateText == null) {
            return;
        }
        Calendar today = Calendar.getInstance();
        SimpleDateFormat formatter = new SimpleDateFormat("EEEE, d 'de' MMMM", PT_PT);
        dateText.setText(formatter.format(today.getTime()));
    }

    private void loadDashboardSummary() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            applyGreeting(extractFallbackName(user));
            FirebaseFirestore.getInstance()
                    .collection("Users")
                    .document(user.getUid())
                    .get()
                    .addOnSuccessListener(snapshot -> {
                        if (snapshot.exists()) {
                            String savedName = snapshot.getString("displayName");
                            if (savedName != null && !savedName.trim().isEmpty()) {
                                applyGreeting(savedName.trim());
                            }
                            updateAvailabilityBadge(snapshot.getString("availability"));
                        }
                    });
        }

        Calendar today = Calendar.getInstance();
        int day = today.get(Calendar.DAY_OF_WEEK);
        int todayWeekday = day == Calendar.SUNDAY ? 7 : day - 1;

        new ShiftRepository().carregarTurno(todayWeekday, new ShiftCallback() {
            @Override
            public void onSuccess(List<Shift> shifts) {
                if (summaryHeadline == null || summaryDetail == null) {
                    return;
                }
                int count = shifts == null ? 0 : shifts.size();
                if (count == 0) {
                    summaryHeadline.setText("Sem turnos abertos para hoje");
                    summaryDetail.setText("Consulta o calendário mensal para veres os próximos dias disponíveis.");
                } else if (count == 1) {
                    String hour = shifts.get(0).getInicio() != null ? shifts.get(0).getInicio() : "";
                    summaryHeadline.setText("1 turno aberto hoje" + (hour.isEmpty() ? "" : " às " + hour));
                    summaryDetail.setText("Toca para consultar detalhes ou gerir a tua inscrição.");
                } else {
                    summaryHeadline.setText(count + " turnos abertos para hoje");
                    summaryDetail.setText("Toca para consultar horários e gerir as tuas inscrições.");
                }
            }

            @Override
            public void onError(Exception error) {
                if (summaryHeadline != null) {
                    summaryHeadline.setText("Consultar escala de turnos");
                }
            }
        });
    }

    private void applyGreeting(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return;
        }
        String trimmed = fullName.trim();
        String firstName = trimmed.split("\\s+")[0];
        if (greetingText != null) {
            greetingText.setText("Olá, " + firstName);
        }
        if (avatarInitial != null && !firstName.isEmpty()) {
            avatarInitial.setText(firstName.substring(0, 1).toUpperCase(PT_PT));
        }
    }

    private void updateAvailabilityBadge(String rawAvailability) {
        if (availabilityBadge == null) {
            return;
        }
        if (rawAvailability == null || rawAvailability.trim().isEmpty()) {
            availabilityBadge.setText("Disponibilidade por definir");
            availabilityBadge.setBackgroundResource(R.drawable.bg_badge_neutral);
            availabilityBadge.setTextColor(getResources().getColor(R.color.text_secondary));
            return;
        }
        Set<String> slots = Disponibility.parseAvailabilityString(rawAvailability);
        if (!slots.isEmpty()) {
            String label = slots.size() == 1 ? "1 bloco semanal" : slots.size() + " blocos semanais";
            availabilityBadge.setText(label);
        } else {
            availabilityBadge.setText(rawAvailability.trim());
        }
        availabilityBadge.setBackgroundResource(R.drawable.bg_badge_subscribed);
        availabilityBadge.setTextColor(getResources().getColor(R.color.status_subscribed_text));
    }

    private String extractFallbackName(FirebaseUser user) {
        if (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty()) {
            return user.getDisplayName().trim();
        }
        String email = user.getEmail();
        if (email != null && email.contains("@")) {
            String local = email.substring(0, email.indexOf('@')).replace('.', ' ').replace('_', ' ').trim();
            if (!local.isEmpty()) {
                return Character.toUpperCase(local.charAt(0)) + local.substring(1);
            }
        }
        return "";
    }
}
