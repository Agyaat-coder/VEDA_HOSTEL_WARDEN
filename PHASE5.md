# Phase 5 — Local check reminders and mess committee delegation

## Reminders
- Once per signed-in app inactivity period, Android WorkManager schedules a local check reminder four hours after the activity stops. Returning cancels the pending and displayed reminder; the worker checks the local account and schedule token before notifying.
- No Firestore reads, polling, FCM send or Cloud Function is required by this reminder. It is not evidence that new messages exist. Android can delay background work, and force-stop or denied notifications can prevent delivery. Existing attendance reminders and notification paths are unchanged.

## Mess menu
- Warden: Mess menu → Mess committee → Assign student / Replace / Revoke. Only an active student belonging to the hostel is selectable. The existing Room roster is used; no separate roster query.
- Student: Hostel → Mess menu → Manage weekly menu (only for assigned editor). Select a day, enter meals/note, save draft or publish, or delete. Assignment and edits require online server authorization.
- One assignment document per hostel. Server rules independently enforce identity, active membership, canonical weekday, restricted menu fields, and warden override. Replacing/revoking the assignment prevents subsequent writes by the former editor. Ordinary students still read only published menus. Existing menu documents and warden sync are reused.
- Concurrent edits follow existing last successful write behavior. Assignment does not automatically expire; warden replaces/revokes it monthly.

## Verification
Run `npm test` from `tools/rules-phase4` after installing its dependencies. The emulator test covers Phase 4 attendance, assignment, editing, publication, draft privacy, replacement, revocation, invalid data, tenant isolation and inactive students. Build and test both Android apps on a device, including permission denied, returning before four hours, and delayed background execution.
