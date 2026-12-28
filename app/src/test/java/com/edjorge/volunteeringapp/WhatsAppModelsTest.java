package com.edjorge.volunteeringapp;

import com.edjorge.volunteeringapp.model.WhatsAppBotStatus;
import com.edjorge.volunteeringapp.model.WhatsAppExecutionLog;
import com.edjorge.volunteeringapp.model.WhatsAppGroup;
import com.edjorge.volunteeringapp.model.WhatsAppGroupMember;
import com.edjorge.volunteeringapp.model.enums.WhatsAppSessionState;

import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WhatsAppModelsTest {

    @Test
    public void sessionStateMapsRawValuesSafely() {
        assertEquals(WhatsAppSessionState.WORKING, WhatsAppSessionState.fromRaw("working"));
        assertEquals(WhatsAppSessionState.SCAN_QR_CODE, WhatsAppSessionState.fromRaw(" SCAN_QR_CODE "));
        assertEquals(WhatsAppSessionState.STOPPED, WhatsAppSessionState.fromRaw("STOPPED"));
        assertEquals(WhatsAppSessionState.UNKNOWN, WhatsAppSessionState.fromRaw("invalid"));
        assertEquals(WhatsAppSessionState.UNKNOWN, WhatsAppSessionState.fromRaw(null));
        assertTrue(WhatsAppSessionState.WORKING.isConnected());
        assertFalse(WhatsAppSessionState.OFFLINE.isConnected());
    }

    @Test
    public void botStatusDetectsStaleHeartbeatAsOffline() {
        long now = 1_000_000L;
        WhatsAppBotStatus fresh = new WhatsAppBotStatus(
                true,
                WhatsAppSessionState.WORKING,
                "Admin (+351912345678)",
                "",
                "",
                "",
                "",
                "120363000@g.us",
                "Voluntários",
                Collections.singletonList(new WhatsAppGroup("120363000@g.us", "Voluntários")),
                Collections.emptyList(),
                "cmd-1",
                "OK",
                "Pronto",
                now - 10_000L
        );
        assertTrue(fresh.isServerReachable(now));
        assertEquals(WhatsAppSessionState.WORKING, fresh.getEffectiveState(now));
        assertTrue(fresh.hasSelectedGroup());

        WhatsAppBotStatus stale = new WhatsAppBotStatus(
                true,
                WhatsAppSessionState.WORKING,
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                Collections.emptyList(),
                Collections.emptyList(),
                "",
                "",
                "",
                now - WhatsAppBotStatus.OFFLINE_THRESHOLD_MS - 1L
        );
        assertFalse(stale.isServerReachable(now));
        assertEquals(WhatsAppSessionState.OFFLINE, stale.getEffectiveState(now));
    }

    @Test
    public void executionLogFormatsFriendlySummaries() {
        assertEquals(
                "2026-12-20 · Enviado (1 parabéns)",
                new WhatsAppExecutionLog("2026-12-20", "ENVIADO", 1, "").getFriendlySummary()
        );
        assertEquals(
                "2026-12-20 · Enviado (3 parabéns)",
                new WhatsAppExecutionLog("2026-12-20", "ENVIADO", 3, "").getFriendlySummary()
        );
        assertEquals(
                "2026-12-20 · Sem aniversariantes",
                new WhatsAppExecutionLog("2026-12-20", "SEM_ANIVERSARIOS", 0, "").getFriendlySummary()
        );
        assertEquals(
                "2026-12-20 · Falhou",
                new WhatsAppExecutionLog("2026-12-20", "FALHOU", 0, "erro").getFriendlySummary()
        );
    }

    @Test
    public void groupMemberFormatsDisplayLabelAndPreferredContact() {
        WhatsAppGroupMember withPhone = new WhatsAppGroupMember("351912345678@c.us", "Ana Silva", "351912345678");
        assertEquals("Ana Silva (+351912345678)", withPhone.getDisplayLabel());
        assertEquals("351912345678", withPhone.getPreferredContactInput());

        WhatsAppGroupMember withLidOnly = new WhatsAppGroupMember("987654321012345@lid", "João Costa", "");
        assertEquals("João Costa", withLidOnly.getDisplayLabel());
        assertEquals("987654321012345@lid", withLidOnly.getPreferredContactInput());
    }
}
