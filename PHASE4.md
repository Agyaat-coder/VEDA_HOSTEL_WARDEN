# Phase 4: Firebase capacity and attendance data access

Goal: accommodate 2,000 monthly active users on Spark, with 1,000 expected regular users. Daily active users and server reconnects drive the daily quota. No production usage figures were available for this change.

## Changes

- Student dashboard subscribes to the two newest attendance documents by deterministic document ID. Full history uses 20-document cursor pages, starts on demand, and keeps refresh/error controls.
- Successful student attendance creation uses the deterministic ID with the existing create-only student rule, avoiding a preflight server transaction read. A duplicate update must be denied by the deployed rules. Only confirmed documents are displayed as marked. A lost connection can queue a write in the SDK; the interface reports uncertain sync if acknowledgement times out. The server still checks the attendance time window.
- Hostels and contacts are loaded on demand (cached hostel identity is available for the dashboard). The ordinary dashboard loads today's canonical mess menu, with the weekly menu fetched when opened. Published notices remain real-time and unbounded to avoid losing notices.
- Notification tokens and preferences are acknowledged locally per account/membership after the two server updates commit atomically. Unchanged values avoid repeated startup writes; failed updates retry on later startup.
- Warden live queries cover one IST day and use Room for local state. Later snapshots apply changed documents. Old attendance is loaded by date; monthly exports query the requested month and fail if the server query fails. Room retains old records and pending changes. The UI observes only today's and the selected historical day's records.
- No attendance data is deleted from Firestore. Current document structure, tenant boundaries, server timestamp validation and existing rules remain intact.

## Index storage

`firestore.phase4.indexes.json` proposes single-field index exemptions for attendance fields that neither app queries. Keep both existing query fields (`studentId`, `sessionId`) indexed in both directions. Before rollout compare the actual deployed index list and any other consumers, then merge the exemptions into that configuration. The separate `firebase.phase4.json` is intentional: normal security-rule deployments must not unexpectedly change indexes. Do not use a forced deployment or delete unrelated indexes. Apply once to the shared Firebase project, after review. The sample model predicts a reduction from 3,708 to 1,206 bytes per illustrative attendance document plus indexes (67.5%); actual sizes depend on identifiers, fields and existing indexes. Firestore data is unchanged.

## Capacity model

Run `python tools/phase4_capacity.py --daily-students 1000 --opens 2` or change the daily student count, reconnects, notice count, dependent security-rule reads and extra reads. Defaults assume two daily marks, five initial queries, two active notices, two estimated rule-dependent reads per query, three per submission, one Warden listener receipt per mark, and 5,000 extra reads. These are planning assumptions, not measured usage. The scenario yields 47,000 reads/day at 1,000 daily students and 89,000 at 2,000 daily students. Thus 2,000 simultaneous daily students are **not certified** on Spark. Even 1,000 daily is close to 50,000 and needs headroom verification. Large historical exports and reconnects can consume significant additional reads. The free storage pool is finite; the 2,000-daily illustrative scenario produces 0.135 GiB per 30 days after the proposed index exemptions, excluding other collections. Long-term retention requires a separately planned, lossless archive design or more storage.

## Rollout gates

1. Confirm deployed rules enforce student create-only attendance, deterministic ID/scope, an authorized roster entry and server-side schedule. Validate direct creation, duplicate rejection, warden correction, cross-hostel isolation, rejected late writes and reconnect behavior on a test project.
2. Build both Android apps with the real dependencies. Check both attendance sessions, cached/current data, date rollover, older pages, past-date history and monthly PDF on a freshly installed Warden app, including error states.
3. Verify index configuration against existing Firebase indexes, then apply exemptions carefully and wait for the indexes to settle. No production index or security-rule changes were performed in this phase.
4. Measure Firestore reads/writes/storage on a representative test workload, record cold launch vs warm resume, daily notice count, typical calendar/history access, reconnects and exports. Use a small sample and extrapolate, accounting for dependent rule reads and listener queries. Target daily reads below 40,000 to leave margin below Spark's 50,000. Never run a production quota-exhaustion load test.
5. If two daily starts per student remain too expensive, build a shared compact hostel dashboard document (schedule, current meal, recent notices), atomic publisher updates and compatible security rules, and validate with both old/new clients. Develop a lossless historical archive with explicit retention policy before the storage limit approaches.

The worktree environment could compile the changed repository logic with Firebase SDK jars and stand-ins for unavailable Android/Room integrations; complete Gradle builds could not run because the toolchain/dependencies were unavailable. Before release, do the rollout checks above.
