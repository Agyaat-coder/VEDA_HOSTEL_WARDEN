import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, doc, documentId, getDocFromServer, getDocsFromServer, limit, orderBy, query,
  serverTimestamp, setDoc, updateDoc, where } from 'firebase/firestore';
import { readFileSync } from 'node:fs';
import assert from 'node:assert/strict';

// Never run fixture mutations against production Firebase.
const host = process.env.FIRESTORE_EMULATOR_HOST;
assert.match(host ?? '', /^(127\.0\.0\.1|localhost):8080$/);
const env = await initializeTestEnvironment({
  projectId: 'demo-veda-phase4',
  firestore: { rules: readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8') }
});
const user = uid => env.authenticatedContext(uid, { firebase: { sign_in_provider: 'password' } }).firestore();
const h = 'test-hostel-a', other = 'test-hostel-b', sid = 'test-student-a';
const wd = 'test-warden-a', outsider = 'test-student-b';
const dateParts = Object.fromEntries(new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit', day: '2-digit',
  hour: '2-digit', minute: '2-digit', hourCycle: 'h23'
}).formatToParts().map(p => [p.type, p.value]));
const date = [dateParts.year, dateParts.month, dateParts.day].join('-');
const minute = Number(dateParts.hour)*60 + Number(dateParts.minute);
const fmt = total => String(Math.floor(total/60)).padStart(2,'0') + ':' + String(total%60).padStart(2,'0');
const from = fmt((minute + 1438)%1440), to = fmt((minute + 3)%1440);
const session = date + '_MORNING', recordId = session + '_' + sid;
const att = db => collection(db, 'hostels', h, 'attendanceRecords');
const record = db => doc(att(db), recordId);
const data = () => ({ recordId, sessionId:session, studentId:sid, studentUid:sid,
  hostelId:h, sessionType:'MORNING', status:'PRESENT', markedAt:serverTimestamp() });
try {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async c => {
    const db=c.firestore();
    await setDoc(doc(db,'wardens',wd),{role:'warden',hostelId:h});
    await setDoc(doc(db,'hostels',h),{createdBy:wd});
    await setDoc(doc(db,'hostels',other),{createdBy:'test-warden-b'});
    for (const [uid, hostelId] of [[sid,h],[outsider,other]]) {
      await setDoc(doc(db,'studentUsers',uid),{studentUid:uid,studentId:uid,hostelId,isActivated:true,isActive:true});
      await setDoc(doc(db,'hostels',hostelId,'students',uid),{studentId:uid,studentUid:uid,hostelId,
        activated:true,isActivated:true,isActive:true,deactivated:false,activationStatus:'ACTIVATED'});
    }
    await setDoc(doc(db,'hostels',h,'attendanceSchedule','config'),{hostelId:h,isConfigured:true,
      morningStart:from,morningEnd:to,eveningStart:from,eveningEnd:to,timezone:'Asia/Kolkata'});
  });
  const s=user(sid), w=user(wd), x=user(outsider);
  // The scoped direct listener uses the same get permission for an as-yet missing record.
  const missing = await assertSucceeds(getDocFromServer(record(s)));
  assert.equal(missing.exists(),false);
  await assertSucceeds(getDocFromServer(doc(s,'hostels',h,'students',sid)));
  await assertFails(getDocFromServer(record(x)));
  await assertSucceeds(setDoc(record(s),data()));
  await assertFails(setDoc(record(s),{...data(),status:'ABSENT'}));
  await assertFails(setDoc(doc(att(s),recordId+'-fake'),data()));
  await assertFails(setDoc(doc(x,'hostels',h,'attendanceRecords',recordId+'-other'),data()));
  await assertFails(setDoc(doc(att(s),session.replace('MORNING','EVENING')+'_'+sid),
    {...data(),recordId:session.replace('MORNING','EVENING')+'_'+sid,sessionId:session.replace('MORNING','EVENING'),
      sessionType:'EVENING',markedAt:new Date(0)}));
  const q = await assertSucceeds(getDocsFromServer(query(att(s),where('studentId','==',sid),
    orderBy(documentId(),'desc'),limit(3))));
  assert.equal(q.size,1);
  await assertFails(getDocsFromServer(query(att(x),where('studentId','==',sid),limit(3))));
  const day = await assertSucceeds(getDocsFromServer(query(att(w),where('sessionId','>=',date),
    where('sessionId','<',date+'\uf8ff'),orderBy('sessionId'),limit(500))));
  assert.equal(day.size,1);
  await assertSucceeds(updateDoc(record(w),{status:'ABSENT'}));
  await env.withSecurityRulesDisabled(async c => {
    await updateDoc(doc(c.firestore(),'hostels',h,'students',sid),{isActive:false,deactivated:true,activationStatus:'DEACTIVATED'});
  });
  await assertFails(getDocFromServer(record(s)));
  await assertFails(getDocFromServer(doc(s,'hostels',h,'students',sid)));
  console.log('PASS direct read/create, first-write-wins, invalid IDs/timestamps, tenant isolation, bounded queries, warden correction, revocation');
} finally {
  await env.cleanup();
}
