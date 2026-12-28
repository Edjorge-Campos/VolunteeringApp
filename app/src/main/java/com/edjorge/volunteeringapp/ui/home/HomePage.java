package com.edjorge.volunteeringapp.ui.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.UserProfile;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.edjorge.volunteeringapp.notifications.AdminLowAttendanceScheduler;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.ShiftRepository;
import com.edjorge.volunteeringapp.repository.UserRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseShiftRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseUserRepository;
import com.edjorge.volunteeringapp.ui.account.AccountPage;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;
import com.edjorge.volunteeringapp.ui.birthday.BirthdaysPage;
import com.edjorge.volunteeringapp.ui.roster.ShiftRosterActivity;
import com.edjorge.volunteeringapp.ui.schedule.SchedulePage;
import com.edjorge.volunteeringapp.ui.testlab.TestLabActivity;
import com.edjorge.volunteeringapp.util.AppLogger;
import com.edjorge.volunteeringapp.util.DateFormatUtils;

import java.util.Calendar;
import java.util.List;

public class HomePage extends BaseActivity {

    private final UserRepository userRepository = new FirebaseUserRepository();
    private final ShiftRepository shiftRepository = new FirebaseShiftRepository();

    private Button schedulesButton;
    private Button accountButton;
    private Button availabilityButton;
    private Button birthdaysButton;
    private Button openTestLabButton;
    private View homeAdminSection;
    private View homeTesterSection;
    private View homePreviewBanner;
    private TextView txtHomePreviewBanner;
    private TextView homeRoleBadge;
    private TextView homeSubtitleText;

    private TextView greetingText;
    private TextView dateText;
    private TextView avatarInitial;
    private TextView summaryHeadline;
    private TextView summaryDetail;

    private UserRole actualRole = UserRole.VOLUNTEER;
    @Nullable
    private UserRole previewRole = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home_page);

        schedulesButton = findViewById(R.id.SchButton);
        accountButton = findViewById(R.id.AccButton);
        availabilityButton = findViewById(R.id.dispButton);
        birthdaysButton = findViewById(R.id.BdayButton);
        openTestLabButton = findViewById(R.id.btnOpenTestLab);

        homeAdminSection = findViewById(R.id.homeAdminSection);
        homeTesterSection = findViewById(R.id.homeTesterSection);
        homePreviewBanner = findViewById(R.id.homePreviewBanner);
        txtHomePreviewBanner = findViewById(R.id.txtHomePreviewBanner);
        homeRoleBadge = findViewById(R.id.homeRoleBadge);
        homeSubtitleText = findViewById(R.id.homeSubtitleText);

        greetingText = findViewById(R.id.homeGreetingText);
        dateText = findViewById(R.id.homeDateText);
        avatarInitial = findViewById(R.id.homeAvatarInitial);
        summaryHeadline = findViewById(R.id.homeSummaryHeadline);
        summaryDetail = findViewById(R.id.homeSummaryDetail);

        schedulesButton.setOnClickListener(view ->
                startActivity(new Intent(this, SchedulePage.class)));
        accountButton.setOnClickListener(view ->
                startActivity(new Intent(this, AccountPage.class)));
        availabilityButton.setOnClickListener(view -> {
            if (!actualRole.isAdmin()) {
                return;
            }
            startActivity(new Intent(this, ShiftRosterActivity.class));
        });
        birthdaysButton.setOnClickListener(view -> {
            if (!actualRole.isAdmin()) {
                return;
            }
            startActivity(new Intent(this, BirthdaysPage.class));
        });
        if (openTestLabButton != null) {
            openTestLabButton.setOnClickListener(view -> openTesterHub());
        }

        View btnExitPreview = findViewById(R.id.btnExitPreview);
        if (btnExitPreview != null) {
            btnExitPreview.setOnClickListener(v -> setPreviewRole(UserRole.TESTER));
        }
        View btnPreviewVolunteer = findViewById(R.id.btnPreviewVolunteer);
        if (btnPreviewVolunteer != null) {
            btnPreviewVolunteer.setOnClickListener(v -> setPreviewRole(UserRole.VOLUNTEER));
        }
        View btnPreviewAdmin = findViewById(R.id.btnPreviewAdmin);
        if (btnPreviewAdmin != null) {
            btnPreviewAdmin.setOnClickListener(v -> setPreviewRole(UserRole.ADMIN));
        }
        View btnPreviewTester = findViewById(R.id.btnPreviewTester);
        if (btnPreviewTester != null) {
            btnPreviewTester.setOnClickListener(v -> setPreviewRole(UserRole.TESTER));
        }

        bindCardDelegates();
        renderTodayDate();

        AuthenticatedUser cached = getCurrentAuthenticatedUser();
        actualRole = cached != null ? cached.getRole() : UserRole.VOLUNTEER;
        applyRoleUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadDashboardSummary();
        resolveRoleForAdminFeatures();
    }

    private void openTesterHub() {
        if (!actualRole.isTester()) {
            return;
        }
        startActivity(new Intent(this, TestLabActivity.class));
    }

    private void setPreviewRole(UserRole role) {
        if (!actualRole.isTester()) {
            return;
        }
        previewRole = role == UserRole.TESTER ? null : role;
        applyRoleUi();
    }

    private UserRole getEffectiveRole() {
        if (actualRole.isTester() && previewRole != null) {
            return previewRole;
        }
        return actualRole;
    }

    private void applyRoleUi() {
        UserRole effective = getEffectiveRole();

        if (homeAdminSection != null) {
            homeAdminSection.setVisibility(effective.isAdmin() ? View.VISIBLE : View.GONE);
        }
        if (homeTesterSection != null) {
            homeTesterSection.setVisibility(effective.isTester() ? View.VISIBLE : View.GONE);
        }
        if (homePreviewBanner != null && txtHomePreviewBanner != null) {
            boolean showingPreview = actualRole.isTester() && previewRole != null && previewRole != UserRole.TESTER;
            homePreviewBanner.setVisibility(showingPreview ? View.VISIBLE : View.GONE);
            if (showingPreview) {
                String label = getString(
                        previewRole == UserRole.ADMIN ? R.string.home_role_admin : R.string.home_role_volunteer
                );
                txtHomePreviewBanner.setText(getString(R.string.home_preview_banner, label));
            }
        }
        if (homeRoleBadge != null) {
            if (effective.isTester()) {
                homeRoleBadge.setText(R.string.home_role_tester);
                homeRoleBadge.setBackgroundResource(R.drawable.bg_badge_subscribed);
                homeRoleBadge.setTextColor(getColorCompat(R.color.status_subscribed_text));
            } else if (effective.isAdmin()) {
                homeRoleBadge.setText(R.string.home_role_admin);
                homeRoleBadge.setBackgroundResource(R.drawable.bg_badge_warning);
                homeRoleBadge.setTextColor(getColorCompat(R.color.status_warning_text));
            } else {
                homeRoleBadge.setText(R.string.home_role_volunteer);
                homeRoleBadge.setBackgroundResource(R.drawable.bg_badge_neutral);
                homeRoleBadge.setTextColor(getColorCompat(R.color.text_secondary));
            }
        }
        if (homeSubtitleText != null) {
            if (effective.isTester()) {
                homeSubtitleText.setText(R.string.home_subtitle_tester);
            } else if (effective.isAdmin()) {
                homeSubtitleText.setText(R.string.home_subtitle_admin);
            } else {
                homeSubtitleText.setText(R.string.home_subtitle_volunteer);
            }
        }
    }

    private void resolveRoleForAdminFeatures() {
        authRepository.resolveCurrentUserRole(new ResultCallback<UserRole>() {
            @Override
            public void onSuccess(UserRole role) {
                actualRole = role != null ? role : UserRole.VOLUNTEER;
                if (!actualRole.isTester()) {
                    previewRole = null;
                }
                applyRoleUi();
                AdminLowAttendanceScheduler.syncAdminAlertSchedule(HomePage.this, actualRole.isAdmin());
            }

            @Override
            public void onError(Exception error) {
                AppLogger.w("HomePage", "Não foi possível determinar o nível de acesso", error);
                actualRole = UserRole.VOLUNTEER;
                previewRole = null;
                applyRoleUi();
            }
        });
    }

    private void bindCardDelegates() {
        delegateClick(R.id.cardSchedules, schedulesButton);
        delegateClick(R.id.cardAvailability, availabilityButton);
        delegateClick(R.id.cardBirthdays, birthdaysButton);
        delegateClick(R.id.cardAccount, accountButton);
        delegateClick(R.id.cardTestLab, openTestLabButton);
        delegateClick(R.id.homeSummaryCard, schedulesButton);
        delegateClick(R.id.homeProfileAvatar, accountButton);
    }

    private void delegateClick(int viewId, @Nullable Button targetButton) {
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
