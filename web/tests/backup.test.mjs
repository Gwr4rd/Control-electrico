import test from 'node:test';
import assert from 'node:assert/strict';
import {parseBackupText, buildBackupPayload, downloadCsv} from '../src/backup.js';
import {createInitialData} from '../src/domain.js';

for(const raw of [{unexpected:true},{users:'not a list'}, {users:[],settings:[]}, {users:[null]}]) {
 test(`reject malformed backup ${JSON.stringify(raw)}`, async()=>{
  await assert.rejects(()=>parseBackupText(JSON.stringify(raw)), /respaldo|válid/i);
 });
}
test('reject unrelated or malformed CSV instead of an empty replacement', async()=>{
 await assert.rejects(()=>parseBackupText('name,value\nother,1'), /CSV|respaldo/i);
 await assert.rejects(()=>parseBackupText('seccion,campo_1\nusuario,"unterminated'), /CSV|respaldo/i);
});
test('JSON round trip preserves every collection and settings',async()=>{
 const data=createInitialData();data.settings.igvRate=0;data.auditEvents=[{id:'audit',action:'edit'}];
 data.users=[{userId:'u',name:'María',periodStates:[{period:'2026-01',isActive:true,isResidual:false}]}];
 assert.deepEqual(await parseBackupText(JSON.stringify(buildBackupPayload(data))),data);
});
test('CSV round trip preserves zero readings, settings, and audit history',async()=>{
 const data=createInitialData();data.settings.igvRate=0;data.settings.supplyAlias='Casa, segundo piso';
 data.readings=[{id:'r',period:'2026-01',userId:'u',isResidual:false,internalReadingDate:'2026-01-01',previousReading:0,currentReading:0,notes:'cero'}];
 data.auditEvents=[{id:'a',action:'edit'}];
 let blob;
 const oldDocument=globalThis.document; const oldCreate=URL.createObjectURL; const oldRevoke=URL.revokeObjectURL;
 try{
  globalThis.document={createElement:()=>({click(){}})};
  URL.createObjectURL=(value)=>{blob=value;return 'blob:unit-test';};URL.revokeObjectURL=()=>{};
  downloadCsv(data);
  const restored=await parseBackupText(await blob.text());
  assert.deepEqual(restored,data);
 }finally{globalThis.document=oldDocument;URL.createObjectURL=oldCreate;URL.revokeObjectURL=oldRevoke;}
});

test('decrypts both legacy Android and web backups and rejects a wrong password',async()=>{
 const {readFile}=await import('node:fs/promises');
 for(const iterations of [120000,180000]){
  const raw=await readFile(new URL(`../../app/src/test/resources/protected-${iterations}.json`,import.meta.url),'utf8');
  assert.equal((await parseBackupText(raw,'prueba-123')).users[0].userId,'U01');
  await assert.rejects(()=>parseBackupText(raw,'incorrecta'),/descifrar/);
 }
});
