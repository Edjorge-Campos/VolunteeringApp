package com.example.primeiraapp;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.primeiraapp.data.ShiftCallback;
import com.example.primeiraapp.data.ShiftRepository;
import com.example.primeiraapp.model.Shift;
import com.example.primeiraapp.ui.MonthCalendarView;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class SchedulePage extends AppCompatActivity {

    private static final String TAG = "SchedulePage";
    private static final Locale PT_PT = new Locale("pt", "PT");

    private ShiftRepository shiftRepository;
    private FirebaseAuth firebaseAuth;
    private MonthCalendarView calendarView;
    private LinearLayout shiftListContainer;
    private TextView emptyState;
    private TextView selectedDayHeader;
    private TextView shiftCountBadge;
    private final Set<String> subscribedShiftIds = new HashSet<>();
    private int selectedWeekday = -1;
    private boolean signupInProgress = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule_page);
        com.example.primeiraapp.ui.SystemBarInsetsHelper.apply(this);

        shiftRepository = new ShiftRepository();
        firebaseAuth = FirebaseAuth.getInstance();
        calendarView = findViewById(R.id.scheduleCalendar);
        shiftListContainer = findViewById(R.id.shiftListContainer);
        emptyState = findViewById(R.id.emptyState);
        selectedDayHeader = findViewById(R.id.selectedDayHeader);
        shiftCountBadge = findViewById(R.id.shiftCountBadge);

        View backBtn = findViewById(R.id.btnBackSchedule);
        if (backBtn != null) {
            backBtn.setOnClickListener(v -> finish());
        }

        calendarView.setOnDateChangeListener((view, year, month, dayOfMonth) -> {
            updateSelectedDateHeader(year, month, dayOfMonth);
            int diaDaSemana = toWeekday(year, month, dayOfMonth);
            selectedWeekday = diaDaSemana;
            loadShiftsForWeekday(diaDaSemana);
        });

        Calendar today = Calendar.getInstance();
        updateSelectedDateHeader(
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH)
        );
        selectedWeekday = toWeekday(
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH)
        );
        loadShiftsForWeekday(selectedWeekday);
        refreshCalendarIndicators();
    }

    private void updateSelectedDateHeader(int year, int month, int dayOfMonth) {
        if (selectedDayHeader == null) {
            return;
        }
        Calendar selected = Calendar.getInstance();
        selected.set(year, month, dayOfMonth);
        SimpleDateFormat fmt = new SimpleDateFormat("EEEE, d 'de' MMM", PT_PT);
        selectedDayHeader.setText("Turnos · " + fmt.format(selected.getTime()));
    }

    private void refreshCalendarIndicators() {
        if (calendarView == null) {
            return;
        }
        FirebaseFirestore.getInstance()
                .collection("turnos")
                .whereEqualTo("Status", "open")
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Shift> allOpenShifts = shiftRepository.DocsParaTurnos(snapshot);
                    Set<Integer> openWeekdays = new HashSet<>();
                    for (Shift s : allOpenShifts) {
                        if (s.getDiaDaSemana() >= 1 && s.getDiaDaSemana() <= 7) {
                            openWeekdays.add(s.getDiaDaSemana());
                        }
                    }

                    FirebaseUser currentUser = firebaseAuth.getCurrentUser();
                    if (currentUser == null || allOpenShifts.isEmpty()) {
                        calendarView.setShiftIndicators(openWeekdays, Collections.emptySet());
                        return;
                    }

                    Set<Integer> userSubscribedDays = new HashSet<>();
                    final int[] remaining = {allOpenShifts.size()};
                    for (Shift shift : allOpenShifts) {
                        shiftRepository.verificarInscricao(shift.getId(), currentUser.getUid())
                                .addOnSuccessListener(doc -> {
                                    if (doc.exists()) {
                                        userSubscribedDays.add(shift.getDiaDaSemana());
                                    }
                                    remaining[0]--;
                                    if (remaining[0] == 0) {
                                        calendarView.setShiftIndicators(openWeekdays, userSubscribedDays);
                                    }
                                })
                                .addOnFailureListener(err -> {
                                    remaining[0]--;
                                    if (remaining[0] == 0) {
                                        calendarView.setShiftIndicators(openWeekdays, userSubscribedDays);
                                    }
                                });
                    }
                })
                .addOnFailureListener(error ->
                        Log.w(TAG, "Não foi possível carregar indicadores mensais", error)
                );
    }

    private int toWeekday(int year, int month, int dayOfMonth) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(year, month, dayOfMonth);
        int day = calendar.get(Calendar.DAY_OF_WEEK);
        return day == Calendar.SUNDAY ? 7 : day - 1;
    }

    private void loadShiftsForWeekday(int diaDaSemana) {
        Log.d(TAG, "A carregar turnos para DiaDaSemana=" + diaDaSemana);
        selectedWeekday = diaDaSemana;
        shiftListContainer.removeAllViews();
        if (shiftCountBadge != null) {
            shiftCountBadge.setVisibility(View.GONE);
        }
        emptyState.setText("A carregar turnos…");
        emptyState.setVisibility(View.VISIBLE);
        subscribedShiftIds.clear();

        shiftRepository.carregarTurno(diaDaSemana, new ShiftCallback() {
            @Override
            public void onSuccess(List<Shift> shifts) {
                if (shifts.isEmpty()) {
                    emptyState.setText("Não existem turnos abertos para este dia.");
                    return;
                }

                FirebaseUser currentUser = firebaseAuth.getCurrentUser();
                if (currentUser == null) {
                    renderShifts(shifts, null, subscribedShiftIds);
                    return;
                }

                final int[] remaining = {shifts.size()};
                for (Shift shift : shifts) {
                    shiftRepository.verificarInscricao(shift.getId(), currentUser.getUid())
                            .addOnSuccessListener(documentSnapshot -> {
                                if (documentSnapshot.exists()) {
                                    subscribedShiftIds.add(shift.getId());
                                }
                                remaining[0]--;
                                if (remaining[0] == 0) {
                                    renderShifts(shifts, currentUser.getUid(), subscribedShiftIds);
                                }
                            })
                            .addOnFailureListener(error -> {
                                Log.e(TAG, "Erro ao verificar inscrição do turno " + shift.getId(), error);
                                remaining[0]--;
                                if (remaining[0] == 0) {
                                    renderShifts(shifts, currentUser.getUid(), subscribedShiftIds);
                                }
                            });
                }
            }

            @Override
            public void onError(Exception error) {
                Log.e(TAG, "Erro ao carregar turnos", error);
                emptyState.setText("Não foi possível carregar os turnos.");
                Toast.makeText(SchedulePage.this,
                        "Erro ao consultar os turnos: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void renderShifts(List<Shift> shifts, String currentUserId, Set<String> subscribedSet) {
        shiftListContainer.removeAllViews();

        if (shifts == null || shifts.isEmpty()) {
            if (shiftCountBadge != null) {
                shiftCountBadge.setVisibility(View.GONE);
            }
            emptyState.setText("Não existem turnos abertos para este dia.");
            emptyState.setVisibility(View.VISIBLE);
            return;
        }

        emptyState.setVisibility(View.GONE);

        List<Shift> orderedShifts = new ArrayList<>(shifts);
        Collections.sort(orderedShifts, (a, b) -> {
            String startA = a.getInicio() == null ? "" : a.getInicio();
            String startB = b.getInicio() == null ? "" : b.getInicio();
            return startA.compareTo(startB);
        });

        if (shiftCountBadge != null) {
            int total = orderedShifts.size();
            shiftCountBadge.setText(total == 1 ? "1 turno" : total + " turnos");
            shiftCountBadge.setVisibility(View.VISIBLE);
        }

        LayoutInflater inflater = LayoutInflater.from(this);

        for (Shift shift : orderedShifts) {
            View cardView = inflater.inflate(R.layout.item_shift_card, shiftListContainer, false);
            MaterialCardView cardRoot = cardView.findViewById(R.id.shiftCardRoot);
            FrameLayout iconContainer = cardView.findViewById(R.id.shiftIconContainer);
            ImageView shiftIcon = cardView.findViewById(R.id.shiftIcon);
            TextView tvShiftTime = cardView.findViewById(R.id.tvShiftTime);
            TextView tvShiftSubtitle = cardView.findViewById(R.id.tvShiftSubtitle);
            TextView tvStatusBadge = cardView.findViewById(R.id.tvShiftStatusBadge);
            Button primaryButton = cardView.findViewById(R.id.btnShiftPrimary);
            Button cancelButton = cardView.findViewById(R.id.btnShiftCancel);

            String startHour = (shift.getInicio() == null || shift.getInicio().trim().isEmpty())
                    ? "--:--"
                    : shift.getInicio().trim();
            tvShiftTime.setText("Início às " + startHour);
            tvShiftSubtitle.setText("Turno semanal · " + formatWeekdayName(shift.getDiaDaSemana()));

            boolean alreadySubscribed = currentUserId != null && subscribedSet.contains(shift.getId());
            boolean isOpen = shift.isOpen();

            if (alreadySubscribed) {
                tvStatusBadge.setText("✓ Inscrito");
                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_subscribed);
                tvStatusBadge.setTextColor(getResources().getColor(R.color.status_subscribed_text));
                cardRoot.setStrokeColor(getResources().getColor(R.color.status_subscribed_stroke));
                iconContainer.setBackgroundResource(R.drawable.bg_icon_badge_emerald);
                shiftIcon.setImageTintList(ColorStateList.valueOf(getResources().getColor(R.color.primary)));

                primaryButton.setVisibility(View.GONE);
                cancelButton.setText("Cancelar inscrição");
                cancelButton.setVisibility(View.VISIBLE);
            } else if (!isOpen) {
                tvStatusBadge.setText("Encerrado");
                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_closed);
                tvStatusBadge.setTextColor(getResources().getColor(R.color.on_error_container));
                iconContainer.setBackgroundResource(R.drawable.bg_icon_badge_neutral);
                shiftIcon.setImageTintList(ColorStateList.valueOf(getResources().getColor(R.color.text_secondary)));

                primaryButton.setText("Turno encerrado");
                primaryButton.setEnabled(false);
                primaryButton.setVisibility(View.VISIBLE);
                cancelButton.setVisibility(View.GONE);
            } else if (currentUserId == null) {
                tvStatusBadge.setText("Disponível");
                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_available);
                tvStatusBadge.setTextColor(getResources().getColor(R.color.status_available_text));

                primaryButton.setText("Inicia sessão para te inscreveres");
                primaryButton.setEnabled(false);
                primaryButton.setVisibility(View.VISIBLE);
                cancelButton.setVisibility(View.GONE);
            } else {
                tvStatusBadge.setText("Disponível");
                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_available);
                tvStatusBadge.setTextColor(getResources().getColor(R.color.status_available_text));

                primaryButton.setText("Inscrever-me");
                primaryButton.setEnabled(true);
                primaryButton.setVisibility(View.VISIBLE);
                cancelButton.setVisibility(View.GONE);
            }

            final String shiftId = shift.getId();
            final String uid = currentUserId;
            primaryButton.setOnClickListener(v -> {
                if (uid == null || uid.trim().isEmpty()) {
                    Toast.makeText(this, "Precisa de iniciar sessão para se inscrever.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (subscribedSet.contains(shiftId)) {
                    Toast.makeText(this, "Já está inscrito neste turno.", Toast.LENGTH_SHORT).show();
                    return;
                }
                createSignup(shiftId, uid, primaryButton);
            });

            cancelButton.setOnClickListener(v -> {
                if (uid == null || uid.trim().isEmpty()) {
                    Toast.makeText(this, "Precisa de iniciar sessão para cancelar a inscrição.", Toast.LENGTH_SHORT).show();
                    return;
                }
                cancelSignup(shiftId, uid, cancelButton);
            });

            shiftListContainer.addView(cardView);
        }
    }

    private String formatWeekdayName(int weekday) {
        switch (weekday) {
            case 1: return "Segunda-feira";
            case 2: return "Terça-feira";
            case 3: return "Quarta-feira";
            case 4: return "Quinta-feira";
            case 5: return "Sexta-feira";
            case 6: return "Sábado";
            case 7: return "Domingo";
            default: return "Horário regular";
        }
    }

    private void createSignup(String shiftId, String userId, Button actionButton) {
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null || !currentUser.getUid().equals(userId)) {
            Toast.makeText(this, "Sessão inválida. Faça login novamente.", Toast.LENGTH_LONG).show();
            return;
        }

        if (subscribedShiftIds.contains(shiftId)) {
            Toast.makeText(this, "Já está inscrito neste turno.", Toast.LENGTH_SHORT).show();
            return;
        }

        actionButton.setEnabled(false);
        actionButton.setText("A confirmar inscrição…");

        shiftRepository.inscreverUtilizador(shiftId, userId)
                .addOnSuccessListener(unused -> {
                    subscribedShiftIds.add(shiftId);
                    Toast.makeText(this, "Inscrição efetuada com sucesso.", Toast.LENGTH_SHORT).show();
                    loadShiftsForWeekday(selectedWeekday);
                    refreshCalendarIndicators();
                })
                .addOnFailureListener(error -> {
                    actionButton.setEnabled(true);
                    actionButton.setText("Inscrever-me");
                    Toast.makeText(this,
                            "Não foi possível concluir a inscrição: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    Log.e(TAG, "Erro ao criar inscrição no turno " + shiftId, error);
                });
    }

    private void cancelSignup(String shiftId, String userId, Button actionButton) {
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null || !currentUser.getUid().equals(userId)) {
            Toast.makeText(this, "Sessão inválida. Faça login novamente.", Toast.LENGTH_LONG).show();
            return;
        }

        actionButton.setEnabled(false);
        actionButton.setText("A cancelar…");

        shiftRepository.cancelarInscricao(shiftId, userId)
                .addOnSuccessListener(unused -> {
                    subscribedShiftIds.remove(shiftId);
                    Toast.makeText(this, "Inscrição cancelada com sucesso.", Toast.LENGTH_SHORT).show();
                    loadShiftsForWeekday(selectedWeekday);
                    refreshCalendarIndicators();
                })
                .addOnFailureListener(error -> {
                    actionButton.setEnabled(true);
                    actionButton.setText("Cancelar inscrição");
                    Toast.makeText(this,
                            "Não foi possível cancelar a inscrição: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    Log.e(TAG, "Erro ao cancelar inscrição no turno " + shiftId, error);
                });
    }

    private int toWeekdayFromCalendar() {
        return selectedWeekday;
    }
}
