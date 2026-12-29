# VolunteeringApp

[![Secret Scan](https://github.com/Edjorge-Campos/VolunteeringApp/actions/workflows/secret-scan.yml/badge.svg)](https://github.com/Edjorge-Campos/VolunteeringApp/actions/workflows/secret-scan.yml)
![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-11%20%2F%2021-ED8B00?logo=openjdk&logoColor=white)
![Firebase](https://img.shields.io/badge/Backend-Firebase%20%26%20Firestore-FFCA28?logo=firebase&logoColor=black)
![Spring Boot](https://img.shields.io/badge/Bot-Spring%20Boot%20%2B%20WAHA-6DB33F?logo=springboot&logoColor=white)

An Android app I'm building for my volunteer group. It helps us plan shifts, sign up, share availability, and remember birthdays.

---

## Motivation

I volunteer most Sundays, and keeping track of who is on each shift was getting messy currently we use a whatsapp group, but it can be annoying to organize everything and i have heard complaints from the people who run the whole thing that they wish there was a more automated and simpler way so i set out to make just that. Currently the app is able to organize the schedule, sign-ups, availability, and birthday reminders for my group. It's still a work in progress, and I'd like to get it into regular use.

---


## Screenshots & Interface

<div align="center">

| Dashboard | Shift Calendar & Sign-Up | Team Birthdays | Authentication |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/home.jpeg" width="210" alt="Dashboard" /> | <img src="docs/screenshots/schedule.jpeg" width="210" alt="Shift Calendar and Sign-Up" /> | <img src="docs/screenshots/birthdays.jpeg" width="210" alt="Team Birthdays" /> | <img src="docs/screenshots/login.jpeg" width="210" alt="Authentication" /> |

</div>

---

## Key Features

- Plan shifts with a monthly calendar and sign-ups.
- Sign-ups and cancellations.
- Set weekly availability, saved on your profile.
- Manage birthdays and send reminders with the Spring Boot + WAHA bot.
- Admin access is checked by the app and Firestore rules.
- A Tester role so i can test the features

---

## How it's put together

The Android app keeps screens, app logic, and Firebase access in separate packages:

```mermaid
flowchart LR
    UI["Android UI\n(Activities, ViewModels, RecyclerViews)"] --> Domain["Domain\n(UseCases & Validators)"]
    Domain --> Repo["Repositories\n(Interfaces)"]
    Repo --> FB["Firebase\n(Auth & Firestore)"]    FB --> Cloud[("Firebase Auth & Firestore\n(firestore.rules)")]
    Bot["whatsapp-bot\n(Spring Boot + WAHA)"] --> Cloud
```

### A few things I added along the way
- Admin access is checked in the app and in [firestore.rules](firestore.rules).
- Shift sign-ups use Firestore transactions so two people can't take the same spot at once.
- Firestore cache stays in memory, and Android backups are turned off.
- There's a local check for secrets before commits, plus a GitHub Actions scan.

---

## Tech Stack

- **Android App:** Java 11, Material 3, AndroidX, JUnit 4
- **Backend & Cloud Services:** Firebase Authentication, Cloud Firestore (`firestore.rules`)
- **Automation Service (`whatsapp-bot/`):** Java 21, Spring Boot, Firebase Admin SDK, H2, WAHA (Docker)

---

## Running it

1. Place your local Firebase configuration at `app/google-services.json` (git-ignored) and follow [docs/firebase-shifts.md](docs/firebase-shifts.md) to configure admin accounts and deploy `firestore.rules`.
2. Activate the local security Git hook:
   ```bash
   ./scripts/install-git-hooks.sh
   ```
3. Run unit tests:
   ```bash
   # Firestore security rules (Firebase Emulator)
   # Requires Node.js 24.12+ and Java 21+
   npm ci
   npm run test:firestore

   # Android unit tests
   ./gradlew testDebugUnitTest

   # WhatsApp bot tests
   cd whatsapp-bot && ./mvnw test
   ```

For WhatsApp birthday bot setup, see [docs/whatsapp-birthdays.md](docs/whatsapp-birthdays.md).
