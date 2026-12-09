import test from 'node:test';
import assert from 'node:assert/strict';
import React, {useState} from 'react';
import {create, act} from 'react-test-renderer';
import {useSupabaseSync} from '../src/useSupabaseSync.js';
import {createInitialData} from '../src/domain.js';
import {snapshotFingerprint} from '../src/supabaseSync.js';

globalThis.IS_REACT_ACT_ENVIRONMENT=true;
const initial=()=>({...createInitialData(),users:[{userId:'u',name:'Antes',isActive:true}]});
async function harness(run) {
 const originals={localStorage:globalThis.localStorage,window:globalThis.window,fetch:globalThis.fetch};
 const values=new Map();
 globalThis.localStorage={getItem:k=>values.get(k)??null,setItem:(k,v)=>values.set(k,String(v)),removeItem:k=>values.delete(k)};
 globalThis.window={setTimeout:()=>1,clearTimeout(){},setInterval:()=>1,clearInterval(){}};
 localStorage.setItem('control-electrico-supabase-config-v1',JSON.stringify({url:'https://example.supabase.co',anonKey:'public-test-key-1234567890'}));
 localStorage.setItem('control-electrico-supabase-session-v1',JSON.stringify({accessToken:'test',refreshToken:'test',expiresAt:Date.now()+3600000,user:{id:'user-1'}}));
 localStorage.setItem('control-electrico-supabase-meta-v1',JSON.stringify({revision:1,syncedFingerprint:snapshotFingerprint(initial())}));
 let sync,edit,current,renderer;
 function Harness(){const [data,setData]=useState(initial);current=data;edit=setData;sync=useSupabaseSync(data,setData);return null;}
 try{await act(()=>{renderer=create(React.createElement(Harness));});await run({sync:()=>sync,edit:async data=>act(()=>edit(data)),data:()=>current});}
 finally{await act(()=>renderer.unmount());Object.assign(globalThis,originals);}
}
const reply=value=>new Response(JSON.stringify(value),{status:200,headers:{'Content-Type':'application/json'}});
const edited=name=>({...initial(),users:[{userId:'u',name,isActive:true}]});

test('keeping this device uses edits made after conflict detection',async()=>harness(async h=>{
 await h.edit(edited('Edición local'));
 let uploaded;
 globalThis.fetch=async(_url,options)=>{
  if(options.method==='PATCH'){uploaded=JSON.parse(options.body).payload;return reply([{payload:uploaded,revision:3}]);}
  return reply([{payload:edited('Nube'),revision:2}]);
 };
 await act(()=>h.sync().syncNow());assert.equal(h.sync().state.phase,'conflict');
 await h.edit(edited('Última edición'));
 await act(()=>h.sync().resolveConflict('local'));
 assert.equal(uploaded.users[0].name,'Última edición');
 assert.equal(h.data().users[0].name,'Última edición');
}));

test('edits during a conflict upload stay local and pending',async()=>harness(async h=>{
 await h.edit(edited('Edición local'));
 let complete;
 globalThis.fetch=async(_url,options)=>{
  if(options.method==='PATCH')return new Promise(resolve=>{complete=()=>resolve(reply([{payload:JSON.parse(options.body).payload,revision:3}]));});
  return reply([{payload:edited('Nube'),revision:2}]);
 };
 await act(()=>h.sync().syncNow());
 let pending;
 await act(async()=>{pending=h.sync().resolveConflict('merge');await Promise.resolve();});
 await h.edit(edited('Cambio durante subida'));
 await act(async()=>{complete();await pending;});
 assert.equal(h.data().users[0].name,'Cambio durante subida');
 assert.equal(h.sync().dirty,true);
}));

test('offline upload preserves local data and can retry',async()=>harness(async h=>{
 await h.edit(edited('Pendiente'));
 globalThis.fetch=async()=>{throw new TypeError('offline');};
 await act(()=>h.sync().syncNow());
 assert.equal(h.sync().state.phase,'error');assert.equal(h.sync().dirty,true);
 assert.equal(h.data().users[0].name,'Pendiente');
 globalThis.fetch=async(_url,o)=>reply(o.method==='PATCH'?[{payload:JSON.parse(o.body).payload,revision:2}]:[{payload:initial(),revision:1}]);
 await act(()=>h.sync().syncNow());
 assert.equal(h.sync().state.phase,'synced');assert.equal(h.sync().dirty,false);
}));
