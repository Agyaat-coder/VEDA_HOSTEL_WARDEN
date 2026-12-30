# Phase 4: Firebase capacity and attendance data access

Goal: accommodate 2,000 monthly active users on Spark, with 1,000 expected regular users. Daily active users and server reconnects drive the daily quota. The target is monthly active users, not 2,000 simultaneous daily students. The live project currently has only test-scale traffic.

## Changes

- Student dashboard uses only the deterministic current-session document while attendance is active. Outside attendance windows it does not start a history query. Activity subscribes to three candidate records on demand (to correctly select the newest two across a day boundary); older history uses 20-document cursor pages. Current-session read failures fall back to the scoped journal. The current session and journal state are cleared when the membership detaches.
- Successful student attendance creation uses the deterministic ID with the existing create-only student rule, avoiding a preflight server transaction read. A duplicate update must be denied by the deployed rules. Only confirmed documents are displayed as marked. A lost connection can queue a write in the SDK; the interface reports uncertain sync if acknowledgement times out. The server still checks the attendance time window.
- Returning students use the authoritative self-student listener for startup session verification rather than additionally reading the mapping, roster and hostel documents. Explicit sign-in and missing-cache recovery still use full server validation. Transient connection failures retain a same-account cached session, with server rules still enforced.
- Hostels and contacts are loaded on demand (cached hostel identity is available for the dashboard). The ordinary dashboard loads today's canonical mess menu, with the weekly menu fetched when opened. Published notices remain real-time and unbounded to avoid losing notices.
- Notification tokens and preferences are acknowledged locally per account/membership after the two server updates commit atomically. Unchanged values avoid repeated startup writes; failed updates retry on later startup.
- Warden live queries cover one IST day and use Room for local state. Later snapshots apply changed documents. Roster and record enrichment use tenant-scoped, batched primary-key lookups instead of scanning the entire roster for every changed document. Old attendance is loaded by date; monthly exports query the requested month and fail if the server query fails. Room retains old records and pending changes. The UI observes only today's and the selected historical day's records.
- No attendance data is deleted from Firestore. Current document structure, tenant boundaries, server timestamp validation and existing rules remain intact.

## Index storage — applied 2026-12-30 (IST)

The ten intended attendance-record exemptions were applied directly in the Firebase console for project `veda-hostel-33268`, database `(default)` on Spark. The console listed all ten exemptions, with collection-scope ascending, descending and array indexes disabled; no unrelated exemption was removed. The original `activationKeys.keyHash` exemption (collection-group ascending enabled) was preserved. Automatic indexes for `studentId` and `sessionId` remain enabled. No production security rules, data, billing, or composite index changes were made. Firebase may need time to reclaim underlying index storage; the illustrative storage savings below are not a measurement.

`firestore.phase4.indexes.json` records the applied single-field index exemptions for attendance fields that neither app queries. Keep both existing query fields (`studentId`, `sessionId`) indexed in both directions. For future deployments, compare the actual deployed index list and any other consumers, then merge these exemptions into that configuration. The separate `firebase.phase4.json` is intentional: normal security-rule deployments must not unexpectedly change indexes. Do not use a forced deployment or delete unrelated indexes. The exemptions are already configured on the shared Firebase project; do not re-deploy just to repeat this operation. The sample model predicts a reduction from 3,892 to 1,278 bytes per illustrative attendance document plus indexes (67.2%, using the 28-character self-registration UID as student ID); actual sizes depend on identifiers, fields and existing indexes. Firestore data is unchanged.

## Capacity model — updated after final optimizations

Run `python tools/phase4_capacity.py --daily-students 1000 --opens 2`. The model now distinguishes shared startup requests, active-session checks, on-demand journal access, student writes, and both student/Warden listener updates (including estimated rule-dependent reads for listener updates). It allows additional history export rows and a configurable 40,000-read planning threshold. These estimates are deliberately conservative and not measured per user.

| Illustrative daily active students | Server reconnects per day | Modeled daily reads |
| --- | --- | --- |
| 600 | 2 | 34,100 |
| 1,000 | 1 | 40,500 |
| 1,000 | 2 | 53,500 |
| 2,000 | 2 | 102,000 |

For the two-reconnect workload with two marks per daily student and the default additional traffic, about 721 daily students fit the 40,000-read planning budget. The estimate includes 5,000 additional reads/day, 0.1 journal starts per student/day, and two active-session checks. Actual listener billing and rule lookups differ by workload. The updated storage model includes realistic UID lengths: 1,000 daily students with two marks produce an illustrative 0.071 GiB attendance storage per 30 days; 2,000 daily students produce 0.143 GiB. Other collections are excluded. Storage accumulates over time; no attendance history was removed. A large monthly register can independently consume tens of thousands of reads when loaded from the server. For example, 1,000 students in one hostel marking twice daily for 30 days generate 60,000 attendance records, more than the entire daily Spark read quota if fetched all at once. Stagger exports across hostels/days; a quota-aware incremental archival/report design remains a future capacity task. Do not run a production quota-exhaustion test.

## Verification completed (2026-12-30 IST)

- Live Firebase project `veda-hostel-33268`, Spark, (default) database: console usage showed approximately 2.2k reads and 199 writes over Dec 23–30; 77 reads and 6 writes in the current quota period when inspected. These are test-scale totals including console usage, not a capacity test.
- Reviewed the currently published rules: student attendance create is scoped by active mapping/roster, deterministic ID, server timestamp and server-side time window; update/delete are Warden-only. Self-student profile read checks both mapping and roster. No live rules changed.
- Both repository rule sets passed the isolated Firebase emulator integration suite: direct missing-record get, valid create, denial of duplicate and malformed submissions, cross-hostel denial, scoped history/day queries, Warden correction, and student revocation. Denied requests sometimes report expression evaluation errors in the emulator; permitted paths passed. Reproduce with `cd tools/rules-phase4 && npm install && npm test`. This uses the demo project only.
- 117 selected Student JUnit tests and 20 selected Warden JUnit tests passed through the JVM-only harness with real model/repository sources, Firebase SDK classes, and stand-ins for unavailable Android/Room integrations. They do not exercise live Android UI, actual Room generated DAO code, or Android SDK networking. The Warden DAO SQL scope also passed a synthetic SQLite test (python tools/phase4_sql_checks.py in the Warden repository).
- Full Android Gradle builds were attempted with the repositories' pinned Gradle versions. A Java 21 JDK was obtained after the initial toolchain download failure, but Gradle could not resolve the Foojay plugin from its repositories even with the available proxy. A clean Android Studio build and physical-device smoke test remain release gates.

## Phase 4 status

Engineering optimization and the Firestore index deployment are complete for this iteration. Capacity acceptance (2,000 monthly active students, with realistic daily activity and reports) is **not certified** by the available test-scale usage. No paid service, new cloud function, data deletion, or security-rule relaxation was introduced.

Release checks: clean build both apps, verify active/inactive attendance transitions, login/account switch, activity/history, date rollover and monthly exports on Android. Monitor real reads/writes/storage during a small launch and extrapolate measured workload. If daily usage approaches 40,000 reads, prioritize a versioned shared dashboard projection with atomic publishers and a lossless archive/incremental report strategy, rather than disabling real-time notices or weakening security. Keep long-term storage under the 1 GiB free quota and verify actual consumption in the Firebase Usage dashboard.
