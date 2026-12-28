package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.config.LowAttendanceScheduler;
import org.example.bday_bot_whatsapp.service.FirestoreShiftAttendanceService.ShiftAttendanceSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LowAttendanceSchedulerTest {

    private FirestoreShiftAttendanceService attendanceService;
    private ExecucaoAlertaTurnosService execucaoService;
    private WahaService wahaService;
    private LowAttendanceScheduler scheduler;

    @BeforeEach
    void setUp() {
        attendanceService = mock(FirestoreShiftAttendanceService.class);
        execucaoService = mock(ExecucaoAlertaTurnosService.class);
        wahaService = mock(WahaService.class);
        scheduler = new LowAttendanceScheduler(
                attendanceService,
                execucaoService,
                wahaService,
                "Europe/Lisbon",
                "16:00",
                3
        );
    }

    @Test
    void enviaAlertaQuandoTurnoTemMenosDeTresConfirmados() {
        LocalDate today = LocalDate.of(2026, 12, 28);
        when(execucaoService.tentarReclamarData(today)).thenReturn(true);
        when(attendanceService.encontrarTurnosAbertosComInscritos(today)).thenReturn(List.of(
                new ShiftAttendanceSummary("s1", 1, "18:00", 2),
                new ShiftAttendanceSummary("s2", 1, "20:00", 4)
        ));

        scheduler.executarVerificacao(today);

        verify(execucaoService).marcarEnvioIniciado(today);
        verify(wahaService).enviarMensagem(contains("18:00 — 2 confirmados"), eq(List.of()));
        verify(execucaoService).concluir(today, "ENVIADO", null);
        verify(attendanceService).registarLogAlerta(today, "ENVIADO", 1, null);
    }

    @Test
    void naoEnviaQuandoTodosOsTurnosEstaoCompletos() {
        LocalDate today = LocalDate.of(2026, 12, 28);
        when(execucaoService.tentarReclamarData(today)).thenReturn(true);
        when(attendanceService.encontrarTurnosAbertosComInscritos(today)).thenReturn(List.of(
                new ShiftAttendanceSummary("s1", 1, "18:00", 3)
        ));

        scheduler.executarVerificacao(today);

        verify(wahaService, never()).enviarMensagem(anyString(), anyList());
        verify(execucaoService).concluir(today, "TODOS_COMPLETOS", null);
    }

    @Test
    void ignoraQuandoDataJaFoiReclamada() {
        LocalDate today = LocalDate.of(2026, 12, 28);
        when(execucaoService.tentarReclamarData(today)).thenReturn(false);

        scheduler.executarVerificacao(today);

        verify(attendanceService, never()).encontrarTurnosAbertosComInscritos(today);
        verify(wahaService, never()).enviarMensagem(anyString(), anyList());
    }

    @Test
    void calculaConfirmadosDescontandoAusencias() {
        assertEquals(2, FirestoreShiftAttendanceService.calcularConfirmados(
                Set.of("u1", "u2", "u3"),
                Set.of("u2")
        ));
        assertEquals(0, FirestoreShiftAttendanceService.calcularConfirmados(Set.of(), Set.of("u1")));
        String msg = LowAttendanceScheduler.formatarMensagemAlerta(
                LocalDate.of(2026, 12, 28),
                List.of(new ShiftAttendanceSummary("s1", 1, "18:00", 1)),
                3
        );
        assertTrue(msg.contains("28/12/2026"));
        assertTrue(msg.contains("18:00 — 1 confirmado"));
    }
}
