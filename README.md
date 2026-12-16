# VolunteeringApp

[![Secret & Credential Guard](https://github.com/Edjorge-Campos/VolunteeringApp/actions/workflows/secret-scan.yml/badge.svg)](https://github.com/Edjorge-Campos/VolunteeringApp/actions/workflows/secret-scan.yml)
![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-11%20%2F%2021-ED8B00?logo=openjdk&logoColor=white)
![Firebase](https://img.shields.io/badge/Backend-Firebase%20%26%20Firestore-FFCA28?logo=firebase&logoColor=black)
![Spring Boot](https://img.shields.io/badge/Bot-Spring%20Boot%20%2B%20WAHA-6DB33F?logo=springboot&logoColor=white)

A native Android application developed to optimize and streamline volunteer management, work schedule organization, real-time attendance tracking for shifts, weekly availability, and automated team birthday reminders.

---

## Motivation

As an active volunteer every Sunday, I regularly encountered a challenge: coordinating which volunteers would participate in specific shifts.

To solve this real-world issue within my community, I developed **VolunteeringApp** to organize shift scheduling, automate sign-ups, and deploy a practical solution intended for real-world usage within my organization. I intend on continuing the app to eventually get it to be used by my volunteering group.

---

## Demonstração em Vídeo

<div align="center">




https://github.com/user-attachments/assets/73a2814f-771c-448e-8b54-291f33982792




</div>

## Screenshots & Interface

<div align="center">

| Dashboard | Shift Calendar & Sign-Up | Team Birthdays | Authentication |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/home.jpeg" width="210" alt="Dashboard" /> | <img src="docs/screenshots/schedule.jpeg" width="210" alt="Shift Calendar and Sign-Up" /> | <img src="docs/screenshots/birthdays.jpeg" width="210" alt="Team Birthdays" /> | <img src="docs/screenshots/login.jpeg" width="210" alt="Authentication" /> |

</div>

---

## Key Features

- **Shift & Schedule Management:** Interactive monthly calendar displaying open shifts, active sign-ups, and shift details.
- **Atomic Real-Time Attendance:** Transactional shift sign-up and cancellation backed by Cloud Firestore.
- **Weekly Availability Grid:** Interactive hourly availability table synchronized with each user profile.
- **Automated Team Birthdays (`whatsapp-bot`):** Manages team birthdays in Firestore integrated with a Spring Boot + WAHA service that sends scheduled WhatsApp greetings.
- **Admin-Only Access & Security Hardening:** Strict role-based authorization enforced both in the Android client and in Cloud Firestore Security Rules.

---

## Architecture & Engineering Highlights

The Android client follows **OOP & SOLID principles** with clear separation of concerns (`ui` -> `domain` -> `repository` -> `Firebase`), keeping the `domain` layer 100% decoupled from Firebase SDK types:

```mermaid
flowchart LR
    UI["Android UI\n(BaseActivity, Pages, Binders)"] --> Domain["Domain Layer\n(UseCases, Validators, Pure Java)"]
    Domain --> Repo["Repository Contracts\n(Interfaces + Generic ResultCallback)"]
    Repo --> FB["Firebase Layer\n(BaseFirestoreRepository, Auth and Firestore)"]
    FB --> Cloud[("Firebase Auth and Cloud Firestore\n(Admin-only firestore.rules)")]
    Bot["whatsapp-bot\n(Spring Boot + WAHA)"] --> Cloud
```

### Security & Quality Controls (OWASP MASVS)
- **Defense-in-Depth Access Control:** Admin-only login validated against Firebase (`admins/{uid}` / admin role / JWT custom claim) with session guard in `BaseActivity` and least-privilege [firestore.rules](firestore.rules).
- **Transactional Integrity:** Atomic `runTransaction` operations for shift sign-ups/cancellations and birthday status updates to prevent race conditions and lost updates.
- **Data & Binary Protection:** Memory-only Firestore cache (no unencrypted PII persisted on disk), `allowBackup="false"`, `cleartextTrafficPermitted="false"`, and R8/ProGuard optimization enabled for release builds.
- **Secret Prevention:** Hardened `.gitignore`, local Git `pre-commit` hook (`scripts/git-hooks/pre-commit`), and GitHub Actions secret scanning (`.github/workflows/secret-scan.yml`).

---

## Tech Stack

- **Android App:** Java 11, Material 3, AndroidX, JUnit 4
- **Backend & Cloud Services:** Firebase Authentication, Cloud Firestore (`firestore.rules`)
- **Automation Service (`whatsapp-bot/`):** Java 21, Spring Boot, Firebase Admin SDK, H2, WAHA (Docker)

---

## Getting Started & Tests

1. Place your local Firebase configuration at `app/google-services.json` (git-ignored) and follow [docs/firebase-shifts.md](docs/firebase-shifts.md) to configure admin accounts and deploy `firestore.rules`.
2. Activate the local security Git hook:
   ```bash
   ./scripts/install-git-hooks.sh
   ```
3. Run unit tests:
   ```bash
   # Android unit tests
   ./gradlew testDebugUnitTest

   # WhatsApp bot tests
   cd whatsapp-bot && ./mvnw test
   ```

For WhatsApp birthday bot setup, see [docs/whatsapp-birthdays.md](docs/whatsapp-birthdays.md).
