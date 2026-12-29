import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { after, before, beforeEach, describe, it } from "node:test";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  collectionGroup,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  query,
  serverTimestamp,
  setLogLevel,
  setDoc,
  updateDoc,
  where,
} from "firebase/firestore";

const userA = "volunteer-a";
const userB = "volunteer-b";
const shiftId = "sunday-morning";
let testEnv;

setLogLevel("silent");

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: "demo-volunteering-app",
    firestore: {
      rules: await readFile(new URL("../firestore.rules", import.meta.url), "utf8"),
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, "Users", userA), { displayName: "Volunteer A" });
    await setDoc(doc(db, "Users", userB), { displayName: "Volunteer B" });
    await setDoc(doc(db, "turnos", shiftId), {
      DiaDaSemana: 7,
      Inicio: "09:00",
      Status: "open",
    });
    await setDoc(doc(db, "turnos", shiftId, "signups", userA), {
      userId: userA,
      shiftId,
      displayName: "Volunteer A",
      createdAt: new Date(),
    });
    await setDoc(doc(db, "turnos", shiftId, "signups", userB), {
      userId: userB,
      shiftId,
      displayName: "Volunteer B",
      createdAt: new Date(),
    });
    await setDoc(doc(db, "turnos", shiftId, "absences", `2026-12-27_${userA}`), {
      userId: userA,
      shiftId,
      date: "2026-12-27",
      createdAt: new Date(),
    });
    await setDoc(doc(db, "turnos", shiftId, "absences", `2026-12-27_${userB}`), {
      userId: userB,
      shiftId,
      date: "2026-12-27",
      createdAt: new Date(),
    });
    await setDoc(doc(db, "admins", userB), { ativo: true });
    await setDoc(doc(db, "testers", userB), { ativo: true });
    await setDoc(doc(db, "aniversarios", "birthday-1"), { nome: "Team member" });
    await setDoc(doc(db, "whatsapp_logs", "log-1"), { status: "sent" });
    await setDoc(doc(db, "whatsapp_shift_alerts", "alert-1"), { status: "sent" });
    await setDoc(doc(db, "whatsapp_config", "status"), { botOnline: true });
    await setDoc(doc(db, "test_data", "record-b"), { ownerUid: userB });
  });
});

after(async () => {
  await testEnv.cleanup();
});

function databaseFor(uid) {
  return testEnv.authenticatedContext(uid).firestore();
}

describe("Firestore authorization for ordinary users", () => {
  it("allows profile access only to its owner and rejects privilege escalation", async () => {
    const db = databaseFor(userA);

    await assertSucceeds(getDoc(doc(db, "Users", userA)));
    await assertFails(getDoc(doc(db, "Users", userB)));
    await assertSucceeds(updateDoc(doc(db, "Users", userA), { displayName: "A new name" }));
    await assertFails(updateDoc(doc(db, "Users", userB), { displayName: "Changed by A" }));

    for (const privilege of [
      { role: "admin" },
      { admin: true },
      { isAdmin: true },
      { role: "tester" },
      { tester: true },
      { isTester: true },
    ]) {
      await assertFails(updateDoc(doc(db, "Users", userA), privilege));
    }

    await assertFails(setDoc(doc(db, "admins", userA), { ativo: true }));
    await assertFails(setDoc(doc(db, "testers", userA), { ativo: true }));
  });

  it("allows reading shifts but protects another user's signup and absence", async () => {
    const db = databaseFor(userA);

    await assertSucceeds(getDoc(doc(db, "turnos", shiftId)));
    await assertSucceeds(getDoc(doc(db, "turnos", shiftId, "signups", userA)));
    await assertFails(getDoc(doc(db, "turnos", shiftId, "signups", userB)));
    await assertFails(
      getDocs(query(collectionGroup(db, "signups"), where("userId", "==", userB))),
    );
    await assertSucceeds(
      getDocs(query(collectionGroup(db, "signups"), where("userId", "==", userA))),
    );
    await assertFails(deleteDoc(doc(db, "turnos", shiftId, "signups", userB)));
    await assertFails(
      setDoc(doc(db, "turnos", shiftId, "signups", userB), {
        userId: userB,
        shiftId,
        displayName: "Impersonated volunteer",
        createdAt: new Date(),
      }),
    );

    const ownAbsenceId = `2026-12-27_${userA}`;
    const otherAbsenceId = `2026-12-27_${userB}`;
    await assertSucceeds(getDoc(doc(db, "turnos", shiftId, "absences", ownAbsenceId)));
    await assertFails(getDoc(doc(db, "turnos", shiftId, "absences", otherAbsenceId)));
    await assertFails(
      getDocs(query(collectionGroup(db, "absences"), where("userId", "==", userB))),
    );
    await assertSucceeds(
      getDocs(query(collectionGroup(db, "absences"), where("userId", "==", userA))),
    );
    await assertFails(deleteDoc(doc(db, "turnos", shiftId, "absences", otherAbsenceId)));
  });

  it("denies admin-only reads, writes, and actions", async () => {
    const db = databaseFor(userA);

    await assertFails(getDoc(doc(db, "admins", userB)));
    await assertFails(getDoc(doc(db, "testers", userB)));
    await assertFails(getDoc(doc(db, "aniversarios", "birthday-1")));
    await assertFails(
      setDoc(doc(db, "aniversarios", "new-birthday"), {
        nome: "New team member",
        telefone: "",
        whatsappId: "123456789@c.us",
        dia: 12,
        mes: 5,
        ativo: true,
        createdBy: userA,
        updatedAt: serverTimestamp(),
      }),
    );
    await assertFails(updateDoc(doc(db, "turnos", shiftId), { Status: "closed" }));
    await assertFails(deleteDoc(doc(db, "turnos", shiftId)));
    await assertFails(getDoc(doc(db, "whatsapp_logs", "log-1")));
    await assertFails(getDoc(doc(db, "whatsapp_shift_alerts", "alert-1")));
    await assertFails(getDoc(doc(db, "whatsapp_config", "status")));
    await assertFails(
      setDoc(doc(db, "whatsapp_config", "command"), {
        requestId: "ordinary-user-command",
        action: "START_QR",
        phoneNumber: "",
        requestedBy: userA,
        requestedAt: serverTimestamp(),
      }),
    );
    await assertFails(
      setDoc(doc(db, "whatsapp_config", "command"), {
        requestId: "ordinary-user-test-message",
        action: "SEND_TEST_DIRECT_MESSAGE",
        phoneNumber: "123456789",
        message: "Emulator-only test",
        requestedBy: userA,
        requestedAt: serverTimestamp(),
      }),
    );
    await assertFails(getDoc(doc(db, "test_data", "record-b")));
    await assertFails(deleteDoc(doc(db, "test_data", "record-b")));
  });
});
