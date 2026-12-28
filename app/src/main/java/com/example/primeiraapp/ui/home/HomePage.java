package com.example.primeiraapp.ui.home;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.example.primeiraapp.R;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.Shift;
import com.example.primeiraapp.model.UserProfile;
import com.example.primeiraapp.model.enums.Weekday;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.repository.ShiftRepository;
import com.example.primeiraapp.repository.UserRepository;
import com.example.primeiraapp.repository.firebase.FirebaseShiftRepository;
import com.example.primeiraapp.repository.firebase.FirebaseUserRepository;
import com.example.primeiraapp.ui.account.AccountPage;
import com.example.primeiraapp.ui.availability.Disponibility;
import com.example.primeiraapp.ui.base.BaseActivity;
import com.example.primeiraapp.ui.birthday.BirthdaysPage;
import com.example.primeiraapp.ui.schedule.SchedulePage;
import com.example.primeiraapp.ui.testlab.TestLabActivity;
import com.example.primeiraapp.util.DateFormatUtils;

import java.util.Calendar;
import java.util.List;

public class HomePage extends BaseActivity {

    private static final String UNDEFINED_AVAILABILITY_LABEL = "Disponibilidade por definir";

    private final UserRepository userRepository = new FirebaseUserRepository();
    private final ShiftRepository shiftRepository = new FirebaseShiftRepository();

    private Button schedulesButton;
    private Button accountButton;
    private Button availabilityButton;
    private Button birthdaysButton;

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

        schedulesButton = findViewById(R.id.SchButton);
        accountButton = findViewById(R.id.AccButton);
        availabilityButton = findViewById(R.id.dispButton);
        birthdaysButton = findViewById(R.id.BdayButton);

        View testLabCard = findViewById(R.id.cardTestLab);
        if (testLabCard != null) {
            boolean isDebuggable = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
            testLabCard.setVisibility(isDebuggable ? View.VISIBLE : View.GONE);
            testLabCard.setOnClickListener(view -> startActivity(new Intent(this, TestLabActivity.class)));
        }

        greetingText = findViewById(R.id.homeGreetingText);
        dateText = findViewById(R.id.homeDateText);
        avatarInitial = findViewById(R.id.homeAvatarInitial);
        summaryHeadline = findViewById(R.id.homeSummaryHeadline);
        summaryDetail = findViewById(R.id.homeSummaryDetail);
        availabilityBadge = findViewById(R.id.homeAvailabilityBadge);

        schedulesButton.setOnClickListener(view ->
                startActivity(new Intent(this, SchedulePage.class)));
        accountButton.setOnClickListener(view ->
                startActivity(new Intent(this, AccountPage.class)));
        availabilityButton.setOnClickListener(view ->
                startActivity(new Intent(this, Disponibility.class)));
        birthdaysButton.setOnClickListener(view ->
                startActivity(new Intent(this, BirthdaysPage.class)));

        bindCardDelegates();
        renderTodayDate();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadDashboardSummary();
    }

    private void bindCardDelegates() {
        delegateClick(R.id.cardSchedules, schedulesButton);
        delegateClick(R.id.cardAvailability, availabilityButton);
        delegateClick(R.id.cardBirthdays, birthdaysButton);
        delegateClick(R.id.cardAccount, accountButton);
        delegateClick(R.id.homeSummaryCard, schedulesButton);
        delegateClick(R.id.homeProfileAvatar, accountButton);
    }

    private void delegateClick(int viewId, Button targetButton) {
        View view = findViewById(viewId);
        if (view != null && targetButton != null) {
            view.setOnClickListener(v -> targetButton.performClick());
        }
    }

    private void renderTodayDate() {
        if (dateText != null) {
            dateText.setText(DateFormatUtils.formatFullDate(Calendar.getInstance()));
        }
    }

    private void loadDashboardSummary() {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser != null) {
            applyGreeting(UserProfile.extractFallbackName(
                    currentUser.getDisplayName(),
                    currentUser.getEmail()
            ));
            loadUserProfileSummary(currentUser);
        }
        loadTodayShiftsSummary();
    }

    private void loadUserProfileSummary(AuthenticatedUser currentUser) {
        userRepository.getProfile(
                currentUser.getUid(),
                currentUser.getEmail(),
                new ResultCallback<UserProfile>() {
                    @Override
                    public void onSuccess(@Nullable UserProfile profile) {
                        if (profile == null) {
                            return;
                        }
                        if (profile.hasDisplayName()) {
                            applyGreeting(profile.getDisplayName());
                        }
                        renderAvailabilityBadge(
                                availabilityBadge,
                                profile.getWeeklyAvailability(),
                                UNDEFINED_AVAILABILITY_LABEL
                        );
                    }

                    @Override
                    public void onError(Exception error) {
                        // Mantém saudação de fallback caso a leitura do perfil falhe offline.
                    }
                }
        );
    }

    private void loadTodayShiftsSummary() {
        shiftRepository.getOpenShiftsByWeekday(Weekday.today(), new ResultCallback<List<Shift>>() {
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
                    String hour = shifts.get(0).getInicio() != null ? shifts.get(0).getInicio().trim() : "";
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
        String firstName = fullName.trim().split("\\s+")[0];
        if (greetingText != null) {
            greetingText.setText("Olá, " + firstName);
        }
        if (avatarInitial != null && !firstName.isEmpty()) {
            avatarInitial.setText(firstName.substring(0, 1).toUpperCase(DateFormatUtils.PT_PT));
        }
    }
}
