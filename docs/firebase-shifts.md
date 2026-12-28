# Firebase Setup & Shifts

`app/google-services.json`, service-account keys, and `.env` files are kept out of Git (`.gitignore`, the pre-commit hook, and the CI check).

## Accounts and admin access

Any signed-in Firebase Auth user can view shifts and sign up or cancel their own recurring spot. Public sign-up is turned off in Firebase (**Authentication > Settings > User actions**), so volunteer accounts are created in **Authentication > Users**.

Admins can manage shifts, see everyone signed up on a shift, and manage birthdays/WhatsApp.
Testers have all admin capabilities plus the in-app **Painel de Tester** (instant notification tests,
diagnostics, role preview on the Home screen, and `test_data` management). To mark an account as
admin or tester:

1. Create a document in `admins/{uid}` (or `testers/{uid}` for a developer tester account) in Firestore:
   ```json
   {
     "email": "user@example.org",
     "ativo": true
   }
   ```
2. Or set the `{ "admin": true }` / `{ "tester": true }` custom claim with the Firebase Admin SDK.
   (You can also set `"role": "admin"` or `"role": "tester"` directly on `Users/{uid}` from the Firebase Console.)

After editing rules, deploy them with:
```bash
firebase deploy --only firestore:rules
```

## Firestore format

Shift documents in `turnos/{shiftId}`:
```json
{
  "DiaDaSemana": 1,
  "Inicio": "08:00",
  "Status": "open"
}
```
`DiaDaSemana` goes from `1` (Monday) to `7` (Sunday), `Inicio` is `HH:mm`, and `Status` is `"open"`, `"closed"`, or `"cancelled"`.

Sign-ups live under `turnos/{shiftId}/signups/{authUid}` and are created/removed inside a transaction:
```json
{
  "userId": "the-auth-uid",
  "shiftId": "the-shift-document-id",
  "displayName": "Volunteer name",
  "createdAt": "server timestamp"
}
```
Sign-ups repeat weekly until cancelled. `displayName` is copied onto the sign-up document so the roster doesn't need read access to other users' `Users/{uid}` profiles.
