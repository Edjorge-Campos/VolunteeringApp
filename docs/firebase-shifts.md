# Firebase Setup & Admin Access Control

This project intentionally excludes `app/google-services.json`, Firebase service-account keys, `.env` files, and any other credentials (enforced via `.gitignore`, `scripts/git-hooks/pre-commit`, and CI secret scanning).

## Admin-Only Access Model

The Android application enforces **admin-only login** both in the client (`FirebaseAuthRepository` + `BaseActivity`) and in backend `firestore.rules`:

1. In **Firebase Console > Authentication > Settings > User actions**, disable **Enable create (sign-up)** so external users cannot self-register via REST API.
2. In **Firebase Console > Authentication > Users**, create the administrator account (Email/Password) and copy its **User UID**.
3. Authorize that UID as an administrator using **either** method below:
   - **Recommended (No CLI script required — Cloud Firestore Database):**
     Create a document in the `admins` collection with Document ID equal to the **User UID**:
     ```json
     {
       "email": "admin@example.org",
       "ativo": true
     }
     ```
     *(Clients can only read their own `admins/{uid}` document; `allow write: if false` ensures only the Firebase Console or Admin SDK can manage admins.)*
   - **Alternative (Firebase Admin SDK Custom Claim):**
     Assign custom claim `{ "admin": true }` to the target UID from a trusted server environment.

4. Deploy the hardened Firestore rules from the repository root:
   ```bash
   firebase deploy --only firestore:rules
   ```

## Shift Document Schema

Documents in `turnos/{shiftId}`:

```json
{
  "DiaDaSemana": 1,
  "Inicio": "08:00",
  "Status": "open"
}
```

- `DiaDaSemana`: integer `1` (Monday) to `7` (Sunday).
- `Inicio`: `HH:mm`.
- `Status`: `"open"`, `"closed"`, or `"cancelled"`.

Signup documents at `turnos/{shiftId}/signups/{authUid}` are written atomically via Firestore transactions:

```json
{
  "userId": "the-auth-uid",
  "shiftId": "the-shift-document-id",
  "createdAt": "Firestore server timestamp"
}
```
