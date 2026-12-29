import {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} from '@firebase/rules-unit-testing';
import { readFileSync } from 'fs';
import { test, describe, before, after, beforeEach } from 'node:test';
import assert from 'node:assert/strict';

const PROJECT_ID = 'demo-no-project';
let testEnv;

function getIstDateAndMinutesNow() {
  const istMs = Date.now() + 19800000;
  const d = new Date(istMs);
  const yyyy = d.getUTCFullYear();
  const mm = String(d.getUTCMonth() + 1).padStart(2, '0');
  const dd = String(d.getUTCDate()).padStart(2, '0');
  const mins = d.getUTCHours() * 60 + d.getUTCMinutes();
  return { dateStr: `${yyyy}-${mm}-${dd}`, mins };
}

function fmtMinutes(totalMins) {
  const m = ((totalMins % 1440) + 1440) % 1440;
  const hh = String(Math.floor(m / 60)).padStart(2, '0');
  const mm = String(m % 60).padStart(2, '0');
  return `${hh}:${mm}`;
}

before(async () => {
  const rules = readFileSync('../firestore.rules', 'utf8');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: '127.0.0.1',
      port: 8080
    }
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

describe('VEDA Canonical Firestore Security Rules', () => {

  test('1. Unauthenticated and anonymous users cannot access private data or escalate to Warden', async () => {
    const unauthDb = testEnv.unauthenticatedContext().firestore();
    const anonDb = testEnv.authenticatedContext('anon_1', {
      firebase: { sign_in_provider: 'anonymous' }
    }).firestore();

    await assertFails(unauthDb.collection('hostels').doc('H1').get());
    await assertFails(unauthDb.collection('hostels').doc('H1').set({ name: 'Fake Hostel' }));
    await assertFails(unauthDb.collection('wardens').doc('W1').get());
    await assertFails(unauthDb.collection('users').doc('U1').get());

    await assertFails(anonDb.collection('hostels').doc('H1').get());
    await assertFails(anonDb.collection('wardens').doc('anon_1').set({
      uid: 'anon_1',
      name: 'Anon Attacker',
      role: 'warden',
      hostelId: null
    }));
    await assertFails(anonDb.collection('hostels').doc('H_ANON').set({
      hostelId: 'H_ANON',
      createdBy: 'anon_1'
    }));
  });

  test('2. Warden registration, role/uid immutability, and self-assignment restrictions', async () => {
    const userDb = testEnv.authenticatedContext('user_123', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();

    // Valid registration: role="warden", hostelId=null
    await assertSucceeds(userDb.collection('wardens').doc('user_123').set({
      uid: 'user_123',
      name: 'Test Warden',
      role: 'warden',
      hostelId: null
    }));

    // Cannot mutate role or uid after creation
    await assertFails(userDb.collection('wardens').doc('user_123').update({ role: 'admin' }));
    await assertFails(userDb.collection('wardens').doc('user_123').update({ uid: 'other_uid' }));

    // Forged registration: claiming hostelId on creation -> DENIED
    await assertFails(userDb.collection('wardens').doc('user_456').set({
      uid: 'user_456',
      name: 'Attacker Warden',
      role: 'warden',
      hostelId: 'HOSTEL_VICTIM'
    }));

    // Forged registration: claiming admin role -> DENIED
    await assertFails(userDb.collection('wardens').doc('user_789').set({
      uid: 'user_789',
      name: 'Admin Attacker',
      role: 'admin',
      hostelId: null
    }));
  });

  test('3. Hostel ownership immutability and cross-warden hostel link denial', async () => {
    await testEnv.withSecurityRulesDisabled(async (adminContext) => {
      const db = adminContext.firestore();
      await db.collection('wardens').doc('warden_1').set({ uid: 'warden_1', role: 'warden', hostelId: null });
      await db.collection('wardens').doc('warden_2').set({ uid: 'warden_2', role: 'warden', hostelId: null });
      await db.collection('hostels').doc('H1').set({
        hostelId: 'H1',
        name: 'Hostel One',
        createdBy: 'warden_1',
        wardenId: 'warden_1',
        createdAt: 1700000000000
      });
    });

    const w1Db = testEnv.authenticatedContext('warden_1', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();
    const w2Db = testEnv.authenticatedContext('warden_2', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();

    // Warden 1 linking H1 (created by warden_1) -> SUCCEEDS
    await assertSucceeds(w1Db.collection('wardens').doc('warden_1').update({ hostelId: 'H1' }));

    // Warden 1 cannot overwrite immutable ownership fields
    await assertFails(w1Db.collection('hostels').doc('H1').update({ createdBy: 'warden_2' }));
    await assertFails(w1Db.collection('hostels').doc('H1').update({ wardenId: 'warden_2' }));
    await assertFails(w1Db.collection('hostels').doc('H1').update({ hostelId: 'H_OTHER' }));
    await assertFails(w1Db.collection('hostels').doc('H1').update({ createdAt: 999 }));

    // Warden 2 attempting to link H1 (created by warden_1) -> DENIED
    await assertFails(w2Db.collection('wardens').doc('warden_2').update({ hostelId: 'H1' }));
  });

  test('4. Cross-hostel isolation for wardens and unused collections denied', async () => {
    await testEnv.withSecurityRulesDisabled(async (adminContext) => {
      const db = adminContext.firestore();
      await db.collection('wardens').doc('warden_A').set({ uid: 'warden_A', role: 'warden', hostelId: 'H_A' });
      await db.collection('wardens').doc('warden_B').set({ uid: 'warden_B', role: 'warden', hostelId: 'H_B' });
      await db.collection('hostels').doc('H_A').set({ hostelId: 'H_A', createdBy: 'warden_A', wardenId: 'warden_A' });
      await db.collection('hostels').doc('H_B').set({ hostelId: 'H_B', createdBy: 'warden_B', wardenId: 'warden_B' });
      await db.collection('hostels').doc('H_B').collection('students').doc('S_B').set({
        studentId: 'S_B', hostelId: 'H_B', name: 'Student B'
      });
      await db.collection('hostels').doc('H_B').collection('activationKeys').doc('K_B').set({
        keyId: 'K_B', hostelId: 'H_B', studentId: 'S_B', keyHash: 'b'.repeat(64), used: false
      });
    });

    const w1Db = testEnv.authenticatedContext('warden_A', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();

    await assertFails(w1Db.collection('hostels').doc('H_B').get());
    await assertFails(w1Db.collection('hostels').doc('H_B').update({ name: 'Hacked Hostel' }));
    await assertFails(w1Db.collection('hostels').doc('H_B').collection('students').doc('S_B').get());
    await assertFails(w1Db.collection('hostels').doc('H_B').collection('activationKeys').doc('K_B').get());
    // Explicit default-deny on unused collections
    await assertFails(w1Db.collection('hostels').doc('H_A').collection('attendanceSessions').doc('S1').get());
    await assertFails(w1Db.collection('users').doc('warden_A').get());
  });

  test('5. Collection-group queries are blocked for all clients (students and activationKeys)', async () => {
    await testEnv.withSecurityRulesDisabled(async (adminContext) => {
      const db = adminContext.firestore();
      await db.collection('wardens').doc('warden_A').set({ uid: 'warden_A', role: 'warden', hostelId: 'H_A' });
      await db.collection('hostels').doc('H_A').set({ hostelId: 'H_A', createdBy: 'warden_A', wardenId: 'warden_A' });
      await db.collection('hostels').doc('H_B').set({ hostelId: 'H_B', createdBy: 'warden_B', wardenId: 'warden_B' });
      await db.collection('hostels').doc('H_A').collection('students').doc('S_A').set({
        studentId: 'S_A', hostelId: 'H_A', name: 'Student A'
      });
      await db.collection('hostels').doc('H_B').collection('students').doc('S_B').set({
        studentId: 'S_B', hostelId: 'H_B', name: 'Student B'
      });
    });

    const w1Db = testEnv.authenticatedContext('warden_A', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();

    await assertFails(w1Db.collectionGroup('students').where('hostelId', '==', 'H_A').get());
    await assertFails(w1Db.collectionGroup('students').where('hostelId', '==', 'H_B').get());
    await assertFails(w1Db.collectionGroup('activationKeys').get());
  });

  test('6. Activation keys: privacy, no plaintext code, and consumed keys cannot be reopened or deleted', async () => {
    await testEnv.withSecurityRulesDisabled(async (adminContext) => {
      const db = adminContext.firestore();
      await db.collection('wardens').doc('warden_1').set({ uid: 'warden_1', role: 'warden', hostelId: 'H1' });
      await db.collection('hostels').doc('H1').set({ hostelId: 'H1', createdBy: 'warden_1', wardenId: 'warden_1' });
      await db.collection('studentUsers').doc('uid_s1').set({
        studentUid: 'uid_s1', studentId: 'S1', hostelId: 'H1', isActivated: true, isActive: true
      });
      await db.collection('hostels').doc('H1').collection('students').doc('S1').set({
        studentId: 'S1', hostelId: 'H1', name: 'Student One', activated: true, isActivated: true, isActive: true, studentUid: 'uid_s1'
      });
      await db.collection('hostels').doc('H1').collection('activationKeys').doc('K_USED').set({
        keyId: 'K_USED', studentId: 'S1', hostelId: 'H1', keyHash: 'a'.repeat(64), used: true, isUsed: true, usedAt: 1700000000000
      });
    });

    const w1Db = testEnv.authenticatedContext('warden_1', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();
    const s1Db = testEnv.authenticatedContext('uid_s1').firestore();

    // Student cannot read activation key
    await assertFails(s1Db.collection('hostels').doc('H1').collection('activationKeys').doc('K_USED').get());

    // Warden cannot create key with plaintext activationCode
    await assertFails(w1Db.collection('hostels').doc('H1').collection('activationKeys').doc('K_PLAIN').set({
      keyId: 'K_PLAIN', studentId: 'S1', hostelId: 'H1', keyHash: 'c'.repeat(64), activationCode: 'VEDA123456', used: false
    }));

    // Warden cannot create key with short hash or mismatched hostelId
    await assertFails(w1Db.collection('hostels').doc('H1').collection('activationKeys').doc('K_SHORT').set({
      keyId: 'K_SHORT', studentId: 'S1', hostelId: 'H1', keyHash: 'short', used: false
    }));
    await assertFails(w1Db.collection('hostels').doc('H1').collection('activationKeys').doc('K_WRONG_H').set({
      keyId: 'K_WRONG_H', studentId: 'S1', hostelId: 'H2', keyHash: 'd'.repeat(64), used: false
    }));

    // Warden cannot reopen or delete a consumed key
    await assertFails(w1Db.collection('hostels').doc('H1').collection('activationKeys').doc('K_USED').update({
      used: false, isUsed: false, usedAt: null
    }));
    await assertFails(w1Db.collection('hostels').doc('H1').collection('activationKeys').doc('K_USED').delete());

    // Valid hashed unconsumed key creation succeeds
    await assertSucceeds(w1Db.collection('hostels').doc('H1').collection('activationKeys').doc('K_VALID').set({
      keyId: 'K_VALID', studentId: 'S2', hostelId: 'H1', keyHash: 'e'.repeat(64), used: false, isUsed: false, usedAt: null
    }));
  });

  test('7. Warden student writes cannot forge activation or overwrite studentUid; deactivate/reactivate work', async () => {
    await testEnv.withSecurityRulesDisabled(async (adminContext) => {
      const db = adminContext.firestore();
      await db.collection('wardens').doc('warden_1').set({ uid: 'warden_1', role: 'warden', hostelId: 'H1' });
      await db.collection('hostels').doc('H1').set({ hostelId: 'H1', createdBy: 'warden_1', wardenId: 'warden_1' });
      await db.collection('hostels').doc('H1').collection('students').doc('S_ACT').set({
        studentId: 'S_ACT',
        hostelId: 'H1',
        name: 'Activated Student',
        roomNumber: '101',
        activated: true,
        isActivated: true,
        isActive: true,
        deactivated: false,
        activationStatus: 'ACTIVATED',
        studentUid: 'uid_real'
      });
    });

    const w1Db = testEnv.authenticatedContext('warden_1', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();

    // Forged activation on create -> DENIED
    await assertFails(w1Db.collection('hostels').doc('H1').collection('students').doc('S_FORGED').set({
      studentId: 'S_FORGED', hostelId: 'H1', name: 'Fake', activated: true, studentUid: 'uid_fake'
    }));

    // Plaintext activationCode on create -> DENIED
    await assertFails(w1Db.collection('hostels').doc('H1').collection('students').doc('S_PLAIN').set({
      studentId: 'S_PLAIN', hostelId: 'H1', name: 'Fake', activationCode: 'VEDA123456'
    }));

    // Stale roster/room update trying to overwrite activation state -> DENIED
    await assertFails(w1Db.collection('hostels').doc('H1').collection('students').doc('S_ACT').update({
      roomNumber: '102', activated: false, studentUid: null
    }));

    // Legitimate roster/room update leaving server-managed fields untouched -> SUCCEEDS
    await assertSucceeds(w1Db.collection('hostels').doc('H1').collection('students').doc('S_ACT').update({
      roomNumber: '102', floor: '1'
    }));

    // Legitimate deactivate -> SUCCEEDS
    await assertSucceeds(w1Db.collection('hostels').doc('H1').collection('students').doc('S_ACT').update({
      isActive: false, deactivated: true, activationStatus: 'DEACTIVATED'
    }));

    // Legitimate reactivate preserving existing studentUid -> SUCCEEDS
    await assertSucceeds(w1Db.collection('hostels').doc('H1').collection('students').doc('S_ACT').update({
      isActive: true, deactivated: false, activated: true, isActivated: true, activationStatus: 'ACTIVATED'
    }));
  });

  test('8. Attendance integrity for Warden and Students (no NOT_MARKED, NIGHT, or non-deterministic IDs)', async () => {
    const { dateStr, mins } = getIstDateAndMinutesNow();
    await testEnv.withSecurityRulesDisabled(async (adminContext) => {
      const db = adminContext.firestore();
      await db.collection('wardens').doc('warden_1').set({ uid: 'warden_1', role: 'warden', hostelId: 'H1' });
      await db.collection('hostels').doc('H1').set({ hostelId: 'H1', createdBy: 'warden_1', wardenId: 'warden_1' });
      await db.collection('studentUsers').doc('uid_s1').set({
        studentUid: 'uid_s1', studentId: 'S1', hostelId: 'H1', isActivated: true, isActive: true
      });
      await db.collection('hostels').doc('H1').collection('students').doc('S1').set({
        studentId: 'S1', hostelId: 'H1', name: 'S1', activated: true, isActivated: true, isActive: true, studentUid: 'uid_s1'
      });
      await db.collection('hostels').doc('H1').collection('attendanceSchedule').doc('config').set({
        isConfigured: true,
        morningStart: fmtMinutes(mins - 30),
        morningEnd: fmtMinutes(mins + 30),
        eveningStart: fmtMinutes(mins + 120),
        eveningEnd: fmtMinutes(mins + 180),
        timezone: 'Asia/Kolkata'
      });
    });

    const w1Db = testEnv.authenticatedContext('warden_1', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();

    // Warden valid MORNING PRESENT mark & manual correction to ABSENT -> SUCCEEDS
    const recId = `${dateStr}_MORNING_S1`;
    await assertSucceeds(w1Db.collection('hostels').doc('H1').collection('attendanceRecords').doc(recId).set({
      recordId: recId, sessionId: `${dateStr}_MORNING`, studentId: 'S1', hostelId: 'H1', sessionType: 'MORNING', status: 'PRESENT'
    }));
    await assertSucceeds(w1Db.collection('hostels').doc('H1').collection('attendanceRecords').doc(recId).update({
      status: 'ABSENT'
    }));

    // Warden invalid NOT_MARKED, NIGHT session, or mismatched deterministic doc ID -> DENIED
    await assertFails(w1Db.collection('hostels').doc('H1').collection('attendanceRecords').doc(`${dateStr}_EVENING_S1`).set({
      recordId: `${dateStr}_EVENING_S1`, sessionId: `${dateStr}_EVENING`, studentId: 'S1', hostelId: 'H1', sessionType: 'EVENING', status: 'NOT_MARKED'
    }));
    await assertFails(w1Db.collection('hostels').doc('H1').collection('attendanceRecords').doc(`${dateStr}_NIGHT_S1`).set({
      recordId: `${dateStr}_NIGHT_S1`, sessionId: `${dateStr}_NIGHT`, studentId: 'S1', hostelId: 'H1', sessionType: 'NIGHT', status: 'PRESENT'
    }));
    await assertFails(w1Db.collection('hostels').doc('H1').collection('attendanceRecords').doc('RANDOM_ID').set({
      recordId: 'RANDOM_ID', sessionId: `${dateStr}_MORNING`, studentId: 'S1', hostelId: 'H1', sessionType: 'MORNING', status: 'PRESENT'
    }));
  });

  test('9. Notices, contacts, mess menus enforce publication consistency and student visibility', async () => {
    await testEnv.withSecurityRulesDisabled(async (adminContext) => {
      const db = adminContext.firestore();
      await db.collection('wardens').doc('warden_1').set({ uid: 'warden_1', role: 'warden', hostelId: 'H1' });
      await db.collection('hostels').doc('H1').set({ hostelId: 'H1', createdBy: 'warden_1', wardenId: 'warden_1' });
      await db.collection('studentUsers').doc('uid_s1').set({
        studentUid: 'uid_s1', studentId: 'S1', hostelId: 'H1', isActivated: true, isActive: true
      });
      await db.collection('hostels').doc('H1').collection('students').doc('S1').set({
        studentId: 'S1', hostelId: 'H1', name: 'S1', activated: true, isActivated: true, isActive: true, studentUid: 'uid_s1'
      });
    });

    const w1Db = testEnv.authenticatedContext('warden_1', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();
    const s1Db = testEnv.authenticatedContext('uid_s1').firestore();

    // Inconsistent notice write (isActive != isPublished or DRAFT with isPublished=true) -> DENIED
    await assertFails(w1Db.collection('hostels').doc('H1').collection('notices').doc('N_BAD1').set({
      noticeId: 'N_BAD1', hostelId: 'H1', title: 'Bad', isActive: true, isPublished: false, status: 'PUBLISHED'
    }));
    await assertFails(w1Db.collection('hostels').doc('H1').collection('notices').doc('N_BAD2').set({
      noticeId: 'N_BAD2', hostelId: 'H1', title: 'Bad', isActive: true, isPublished: true, status: 'DRAFT'
    }));

    // Valid published notice, draft notice, active contact, published menu
    await assertSucceeds(w1Db.collection('hostels').doc('H1').collection('notices').doc('N_PUB').set({
      noticeId: 'N_PUB', hostelId: 'H1', title: 'Published', isActive: true, isPublished: true, status: 'PUBLISHED'
    }));
    await assertSucceeds(w1Db.collection('hostels').doc('H1').collection('notices').doc('N_DRAFT').set({
      noticeId: 'N_DRAFT', hostelId: 'H1', title: 'Draft', isActive: false, isPublished: false, status: 'DRAFT'
    }));
    await assertSucceeds(w1Db.collection('hostels').doc('H1').collection('contacts').doc('C1').set({
      contactId: 'C1', hostelId: 'H1', name: 'Warden Office', phone: '99999', isActive: true
    }));
    await assertSucceeds(w1Db.collection('hostels').doc('H1').collection('messMenus').doc('MONDAY').set({
      menuId: 'MONDAY', hostelId: 'H1', dayOfWeek: 'MONDAY', breakfast: 'Poha', isPublished: true
    }));

    // Student visibility
    const pubNotice = await assertSucceeds(s1Db.collection('hostels').doc('H1').collection('notices').doc('N_PUB').get());
    assert.equal(pubNotice.exists, true);
    await assertFails(s1Db.collection('hostels').doc('H1').collection('notices').doc('N_DRAFT').get());
    await assertSucceeds(s1Db.collection('hostels').doc('H1').collection('contacts').doc('C1').get());
    await assertSucceeds(s1Db.collection('hostels').doc('H1').collection('messMenus').doc('MONDAY').get());
  });

  test('10. Forged studentUsers mappings blocked and support reports are hostel-scoped', async () => {
    await testEnv.withSecurityRulesDisabled(async (adminContext) => {
      const db = adminContext.firestore();
      await db.collection('wardens').doc('warden_1').set({ uid: 'warden_1', role: 'warden', hostelId: 'H1' });
      await db.collection('wardens').doc('warden_2').set({ uid: 'warden_2', role: 'warden', hostelId: 'H2' });
      await db.collection('hostels').doc('H1').set({ hostelId: 'H1', createdBy: 'warden_1' });
      await db.collection('hostels').doc('H2').set({ hostelId: 'H2', createdBy: 'warden_2' });
      await db.collection('hostels').doc('H1').collection('supportReports').doc('R1').set({
        reportId: 'R1', studentId: 'S1', hostelId: 'H1', description: 'Broken Light'
      });
    });

    const newStudentDb = testEnv.authenticatedContext('new_student_999').firestore();
    await assertFails(newStudentDb.collection('studentUsers').doc('new_student_999').set({
      studentUid: 'new_student_999', studentId: 'NON_EXISTENT_STUDENT', hostelId: 'H1', isActivated: true
    }));

    const w1Db = testEnv.authenticatedContext('warden_1', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();
    const w2Db = testEnv.authenticatedContext('warden_2', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();

    await assertSucceeds(w1Db.collection('hostels').doc('H1').collection('supportReports').doc('R1').get());
    await assertFails(w2Db.collection('hostels').doc('H1').collection('supportReports').doc('R1').get());
  });

  test('11. Fresh registration, interrupted registration recovery, and owned-hostel list query', async () => {
    // Fresh email/password registration flow
    const freshDb = testEnv.authenticatedContext('w_fresh', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();

    const studentMapSnap = await assertSucceeds(freshDb.collection('studentUsers').doc('w_fresh').get());
    assert.equal(studentMapSnap.exists, false);

    await assertSucceeds(freshDb.collection('wardens').doc('w_fresh').set({
      uid: 'w_fresh',
      name: 'Fresh Warden',
      email: 'fresh@veda.edu.in',
      phone: '9876543210',
      role: 'warden',
      hostelId: null,
      createdAt: new Date(),
      updatedAt: new Date()
    }));

    const profileSnap = await assertSucceeds(freshDb.collection('wardens').doc('w_fresh').get());
    assert.equal(profileSnap.exists, true);
    assert.equal(profileSnap.data().role, 'warden');
    assert.equal(profileSnap.data().hostelId, null);

    // Confirm no hostel assigned via authoritative createdBy list query
    const freshOwned = await assertSucceeds(
      freshDb.collection('hostels').where('createdBy', '==', 'w_fresh').limit(1).get()
    );
    assert.equal(freshOwned.empty, true);

    // Interrupted registration recovery: Auth exists, wardens/{uid} missing
    const recoveredDb = testEnv.authenticatedContext('w_partial', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();

    const partialStudentMap = await assertSucceeds(recoveredDb.collection('studentUsers').doc('w_partial').get());
    assert.equal(partialStudentMap.exists, false);

    const missingProfile = await assertSucceeds(recoveredDb.collection('wardens').doc('w_partial').get());
    assert.equal(missingProfile.exists, false);

    await assertSucceeds(recoveredDb.collection('wardens').doc('w_partial').set({
      uid: 'w_partial',
      name: 'Recovered Warden',
      email: 'partial@veda.edu.in',
      phone: '9123456780',
      role: 'warden',
      hostelId: null
    }));

    const partialOwned = await assertSucceeds(
      recoveredDb.collection('hostels').where('createdBy', '==', 'w_partial').limit(1).get()
    );
    assert.equal(partialOwned.empty, true);

    // Atomic hostel creation + warden profile linking
    const batch = recoveredDb.batch();
    batch.set(recoveredDb.collection('hostels').doc('H_PARTIAL'), {
      hostelId: 'H_PARTIAL',
      name: 'Recovered Hostel',
      createdBy: 'w_partial',
      wardenId: 'w_partial',
      createdAt: 1700000000000
    });
    batch.update(recoveredDb.collection('wardens').doc('w_partial'), {
      hostelId: 'H_PARTIAL',
      hostelName: 'Recovered Hostel'
    });
    await assertSucceeds(batch.commit());

    const linkedProfile = await assertSucceeds(recoveredDb.collection('wardens').doc('w_partial').get());
    assert.equal(linkedProfile.data().hostelId, 'H_PARTIAL');
  });

  test('12. Existing-account login, session restoration, legacy missing-role denial, and stale hostel unlink', async () => {
    await testEnv.withSecurityRulesDisabled(async (adminContext) => {
      const db = adminContext.firestore();
      await db.collection('wardens').doc('w_existing').set({
        uid: 'w_existing', name: 'Existing Warden', role: 'warden', hostelId: 'H_EX'
      });
      await db.collection('wardens').doc('w_other').set({
        uid: 'w_other', name: 'Other Warden', role: 'warden', hostelId: 'H_OTHER'
      });
      await db.collection('wardens').doc('w_deleted_hostel').set({
        uid: 'w_deleted_hostel', name: 'Deleted Hostel Warden', role: 'warden', hostelId: 'H_GONE'
      });
      await db.collection('wardens').doc('w_legacy_norole').set({
        uid: 'w_legacy_norole', name: 'Legacy No Role', hostelId: null
      });
      await db.collection('hostels').doc('H_EX').set({
        hostelId: 'H_EX', name: 'Existing Hostel', createdBy: 'w_existing', wardenId: 'w_existing'
      });
      await db.collection('hostels').doc('H_OTHER').set({
        hostelId: 'H_OTHER', name: 'Other Hostel', createdBy: 'w_other', wardenId: 'w_other'
      });
    });

    const exDb = testEnv.authenticatedContext('w_existing', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();
    const deletedHostelDb = testEnv.authenticatedContext('w_deleted_hostel', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();
    const legacyDb = testEnv.authenticatedContext('w_legacy_norole', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();

    // Existing-account login + session restore reads
    const exProfile = await assertSucceeds(exDb.collection('wardens').doc('w_existing').get());
    assert.equal(exProfile.data().hostelId, 'H_EX');
    const exHostel = await assertSucceeds(exDb.collection('hostels').doc('H_EX').get());
    assert.equal(exHostel.data().createdBy, 'w_existing');

    // Owned-hostel list query returns only owned hostel; foreign query fails
    const ownList = await assertSucceeds(
      exDb.collection('hostels').where('createdBy', '==', 'w_existing').limit(1).get()
    );
    assert.equal(ownList.size, 1);
    assert.equal(ownList.docs[0].id, 'H_EX');
    await assertFails(exDb.collection('hostels').where('createdBy', '==', 'w_other').limit(1).get());
    await assertFails(exDb.collection('hostels').get());

    // Valid warden cannot unlink their own existing hostel to null
    await assertFails(exDb.collection('wardens').doc('w_existing').update({ hostelId: null }));

    // Warden whose assigned hostel was deleted CAN unlink stale hostelId to null
    await assertSucceeds(
      deletedHostelDb.collection('wardens').doc('w_deleted_hostel').update({ hostelId: null, hostelName: '' })
    );

    // Legacy doc missing role cannot bypass role validation via update
    await assertFails(legacyDb.collection('wardens').doc('w_legacy_norole').update({ role: 'warden' }));

    // Student account cannot read or create wardens/{uid}
    await testEnv.withSecurityRulesDisabled(async (adminContext) => {
      await adminContext.firestore().collection('studentUsers').doc('s_only').set({
        studentUid: 's_only', studentId: 'S1', hostelId: 'H_EX', isActivated: true, isActive: true
      });
    });
    const studentDb = testEnv.authenticatedContext('s_only', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();
    await assertFails(studentDb.collection('wardens').doc('s_only').set({
      uid: 's_only', name: 'Student Escalation', role: 'warden', hostelId: null
    }));
    await assertFails(studentDb.collection('hostels').where('createdBy', '==', 's_only').get());
  });

  test('13. studentUsers direct GET works when nonexistent, denies cross-user GET/LIST, and wardens nonexistent GET works', async () => {
    await testEnv.withSecurityRulesDisabled(async (adminContext) => {
      const db = adminContext.firestore();
      await db.collection('studentUsers').doc('uid_student_a').set({
        studentUid: 'uid_student_a', studentId: 'S1', hostelId: 'H1', isActivated: true, isActive: true
      });
      await db.collection('wardens').doc('w_other').set({
        uid: 'w_other', name: 'Other Warden', role: 'warden', hostelId: 'H1'
      });
    });

    const newUserDb = testEnv.authenticatedContext('uid_brand_new', {
      firebase: { sign_in_provider: 'password' }
    }).firestore();
    const anonDb = testEnv.authenticatedContext('uid_anon_new', {
      firebase: { sign_in_provider: 'anonymous' }
    }).firestore();
    const unauthDb = testEnv.unauthenticatedContext().firestore();

    // Direct GET of own nonexistent studentUsers doc succeeds
    const ownMissingStudent = await assertSucceeds(newUserDb.collection('studentUsers').doc('uid_brand_new').get());
    assert.equal(ownMissingStudent.exists, false);
    const anonMissingStudent = await assertSucceeds(anonDb.collection('studentUsers').doc('uid_anon_new').get());
    assert.equal(anonMissingStudent.exists, false);

    // Unauthenticated, cross-user GET, and LIST on studentUsers all fail
    await assertFails(unauthDb.collection('studentUsers').doc('uid_brand_new').get());
    await assertFails(newUserDb.collection('studentUsers').doc('uid_student_a').get());
    await assertFails(newUserDb.collection('studentUsers').get());
    await assertFails(anonDb.collection('studentUsers').doc('uid_student_a').get());

    // Direct GET of own nonexistent wardens doc succeeds for email/password user; cross-user GET fails
    const ownMissingWarden = await assertSucceeds(newUserDb.collection('wardens').doc('uid_brand_new').get());
    assert.equal(ownMissingWarden.exists, false);
    await assertFails(newUserDb.collection('wardens').doc('w_other').get());
    await assertFails(anonDb.collection('wardens').doc('uid_anon_new').get());
  });

});
