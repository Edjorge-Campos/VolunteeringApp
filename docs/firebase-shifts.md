# Firebase Setup & Shift Access

This project intentionally excludes `app/google-services.json`, Firebase service-account keys, `.env` files, and any other credentials (enforced via `.gitignore`, `scripts/git-hooks/pre-commit`, and CI secret scanning).

## Volunteer and Admin Access

Any Firebase Authentication account can sign in, view shifts, and create or cancel its own
recurring signup. Public account creation remains disabled; create volunteer accounts in
**Firebase Console > Authentication > Users**. Users can read their own profile and signup.
Only admins can manage shifts, see all real signups, open the full roster, and use the test
lab. Test-lab signups stay in `test_data` and appear in the admin roster with a `(teste)` label;
they are not real volunteer assignments.

In **Firebase Console > Authentication > Settings > User actions**, keep **Enable create
(sign-up)** disabled so external users cannot self-register. Authorize administrator accounts
using **either** method below:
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

Deploy updated Firestore rules after changing access policies:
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
  "displayName": "The volunteer's display name",
  "createdAt": "Firestore server timestamp"
}
```

Each signup is a persistent assignment to the recurring weekday shift; it remains active for
future weeks until the volunteer cancels it. The display name is stored on the signup so the
admin roster can show participants without granting access to full user profiles. Signup
documents created before this field was added remain readable and are shown with a shortened
user ID when no name is available.
