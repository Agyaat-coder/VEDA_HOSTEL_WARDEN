import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, setDoc, getDoc, getDocs, collection, writeBatch, runTransaction, serverTimestamp } from 'firebase/firestore';
import { readFileSync } from 'node:fs';
import assert from 'node:assert/strict';
const env = await initializeTestEnvironment({ projectId:'demo-veda-review', firestore:{rules:readFileSync('firestore.rules','utf8')}});
const auth=(uid,provider='password')=>env.authenticatedContext(uid,{firebase:{sign_in_provider:provider}}).firestore();
try {
 await env.clearFirestore();
 await env.withSecurityRulesDisabled(async c=>{
  let db=c.firestore();
  for (const [w,h,code] of [['wa','ha','A123'],['wb','hb','B123']]) {
   await setDoc(doc(db,'wardens',w),{role:'warden',hostelId:h});
   await setDoc(doc(db,'hostels',h),{createdBy:w});
   await setDoc(doc(db,'hostelCodes',code),{code,hostelId:h,createdBy:w,isActive:true,hostelName:h});
  }
 });
 const a=auth('wa'), b=auth('wb'), student=auth('student','anonymous'), outsider=auth('other','anonymous');
 await assertFails(getDoc(doc(b,'hostels','ha')));
 console.log('PASS other warden cannot directly read hostel');
 await assertFails(getDocs(collection(student,'hostelCodes')));
 console.log('PASS students cannot list codes');
 const batch=writeBatch(student);
 batch.set(doc(student,'studentUsers','student'),{studentUid:'student',studentId:'student',hostelId:'ha',hostelCode:'A123',isActivated:true,isActive:true});
 batch.set(doc(student,'hostels','ha','students','student'),{studentUid:'student',studentId:'student',hostelId:'ha',hostelCode:'A123',activated:true,isActivated:true,isActive:true,deactivated:false,activationStatus:'ACTIVATED',joinedVia:'HOSTEL_CODE',fullName:'Test Student',fatherName:'Test Parent',branch:'CS',roomNumber:'G01',phone:'0000000000'});
 await assertSucceeds(batch.commit());
 console.log('PASS atomic student self-registration');
 const parts=Object.fromEntries(new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Kolkata',year:'numeric',month:'2-digit',day:'2-digit',hour:'2-digit',minute:'2-digit',hourCycle:'h23'}).formatToParts(new Date()).map(p=>[p.type,p.value]));
 const mins=Number(parts.hour)*60+Number(parts.minute);
 const fmt=n=>String(Math.floor(n/60)).padStart(2,'0')+':'+String(n%60).padStart(2,'0');
 const schedule={isConfigured:true,morningStart:fmt(Math.max(0,mins-1)),morningEnd:fmt(Math.min(1439,mins+2)),eveningStart:'23:58',eveningEnd:'23:59',timezone:'Asia/Kolkata'};
 await env.withSecurityRulesDisabled(async c=>setDoc(doc(c.firestore(),'hostels','ha','attendanceSchedule','config'),schedule));
 const day=parts.year+'-'+parts.month+'-'+parts.day, sid=day+'_MORNING', id=sid+'_student';
 const ref=doc(student,'hostels','ha','attendanceRecords',id);
 const mark=()=>runTransaction(student,async tx=>{
   const snap=await tx.get(ref);
   if(snap.exists()) throw new Error('duplicate');
   tx.set(ref,{recordId:id,sessionId:sid,studentId:'student',studentUid:'student',hostelId:'ha',sessionType:'MORNING',status:'PRESENT',markedAt:serverTimestamp()});
 });
 if (mins === 1439) {
   console.log('SKIP attendance test in the final minute of the day');
 } else {
   await assertSucceeds(mark());
   console.log('PASS first attendance recorded');
   await assert.rejects(mark(), /duplicate/);
   console.log('PASS second attendance rejected by transaction');
 }
 await assertFails(getDoc(doc(outsider,'hostels','ha','students','student')));
 console.log('PASS other student cannot read private record');
 const takeover={code:'A123',hostelId:'hb',createdBy:'wb',isActive:true,hostelName:'hb'};
 await assertFails(setDoc(doc(b,'hostelCodes','A123'),takeover));
 console.log('PASS other warden cannot reassign existing hostel code');
 await assertSucceeds(setDoc(doc(a,'hostelCodes','A123'),{code:'A123',hostelId:'ha',createdBy:'wa',isActive:false,hostelName:'ha'}));
 console.log('PASS owner can disable own code');
 await assertFails(setDoc(doc(b,'hostelCodes','A123'),{...takeover,isActive:false}));
 console.log('PASS disabled code remains protected');

} finally { await env.cleanup() }
