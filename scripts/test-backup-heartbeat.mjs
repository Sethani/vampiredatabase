import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {createHash} from 'node:crypto';
import {EventEmitter} from 'node:events';
import {validatePingUrl,readCheckPair,sendHeartbeat,copyHeartbeat,postHeartbeat,recordHeartbeat} from './backup-heartbeat.mjs';
import {syncLatest} from './offsite-backup-lib.mjs';

const url='https://hc-ping.com/00000000-0000-0000-0000-000000000001';
async function fixture(work) {
  const directory=await fs.mkdtemp(path.join(os.tmpdir(),'synthetic-heartbeat-'));
  try {
    const urlFile=path.join(directory,'ping.url');await fs.writeFile(urlFile,url+'\n');
    const data=Buffer.from('PGDMP-synthetic-only');
    const archive=path.join(directory,'latest.dump');await fs.writeFile(archive,data);
    const now=Date.now();
    const manifest={name:'vampiredatabase-prod-20261210-031500-abcdef.dump',size:data.length,sha256:createHash('sha256').update(data).digest('hex'),createdAt:new Date(now-1000).toISOString()};
    await work({directory,urlFile,data,archive,manifest,now});
  } finally {await fs.rm(directory,{recursive:true,force:true});}
}
test('only canonical HTTPS UUID endpoints are accepted',()=>{
  assert.equal(validatePingUrl(url+'\r\n'),url);
  for(const value of ['http://hc-ping.com/00000000-0000-0000-0000-000000000001',url+'/start',url+'?x=1',url+'\nurl="https://evil.invalid"',url.replace('hc-ping.com','hc-ping.com.evil.invalid'),url.replace('hc-ping.com','user:password@hc-ping.com'),'https://127.0.0.1/private']) {
    assert.throws(()=>validatePingUrl(value),/Invalid private heartbeat URL/);
  }
});
test('independent VPS and laptop checks cannot share a credential',async()=>fixture(async f=>{
  await fs.writeFile(path.join(f.directory,'vps.url'),url);
  await fs.writeFile(path.join(f.directory,'laptop.url'),url);
  await assert.rejects(readCheckPair(f.directory),/distinct checks/);
  await fs.writeFile(path.join(f.directory,'laptop.url'),url.replace(/1$/,'2'));
  assert.notEqual((await readCheckPair(f.directory)).vps,(await readCheckPair(f.directory)).laptop);
}));
test('a fresh verified archive sends one heartbeat; monitoring errors stay generic',async()=>fixture(async f=>{
  let calls=0;
  const request=async(value,options)=>{assert.equal(value,url);assert.equal(options.timeoutMs,10000);calls++;return true;};
  assert.deepEqual(await copyHeartbeat({...f,request}),{status:'delivered'});assert.equal(calls,1);
  const outcome=await copyHeartbeat({...f,request:async()=>{throw new Error(url);}});
  assert.deepEqual(outcome,{status:'failed'});assert(!JSON.stringify(outcome).includes(url));
}));
test('stale, invalid-time, corrupt, wrong-size and non-archive copies never ping',async()=>fixture(async f=>{
  const request=()=>{throw new Error('unexpected network request');};
  for(const createdAt of ['invalid',new Date(f.now-36*3600000-1).toISOString(),new Date(f.now+60000).toISOString()]) {
    assert.equal((await copyHeartbeat({...f,manifest:{...f.manifest,createdAt},request})).status,'ineligible');
  }
  assert.equal((await copyHeartbeat({...f,manifest:{...f.manifest,size:1},request})).status,'ineligible');
  await fs.writeFile(f.archive,Buffer.alloc(f.manifest.size,1));
  assert.equal((await copyHeartbeat({...f,request})).status,'ineligible');
  const data=Buffer.from('NOTPG-synthetic-only');await fs.writeFile(f.archive,data);
  const manifest={...f.manifest,size:data.length,sha256:createHash('sha256').update(data).digest('hex')};
  assert.equal((await copyHeartbeat({...f,manifest,request})).status,'ineligible');
}));
test('unchanged verified copy pings; failed transfer preserves old copy without success',async()=>fixture(async f=>{
  const destination=path.join(f.directory,'copy'),stateDirectory=path.join(f.directory,'state');let downloads=0,pings=0;
  const args={destination,stateDirectory,getManifest:async()=>f.manifest,download:async(_,file)=>{downloads++;await fs.writeFile(file,f.data);}};
  for(let n=0;n<2;n++) {
    const manifest=await syncLatest(args);
    assert.equal((await copyHeartbeat({urlFile:f.urlFile,archive:path.join(destination,'latest.dump'),manifest,now:f.now,request:async()=>{pings++;return true;}})).status,'delivered');
  }
  assert.equal(downloads,1);assert.equal(pings,2);
  const bad={...f.manifest,sha256:'f'.repeat(64)};
  await assert.rejects(syncLatest({...args,getManifest:async()=>bad,download:async()=>{throw new Error('synthetic transfer failure');}}));
  assert.equal(pings,2);assert.deepEqual(await fs.readFile(path.join(destination,'latest.dump')),f.data);
}));
test('missing or malformed credentials cannot leak or break the caller',async()=>fixture(async f=>{
  assert.deepEqual(await sendHeartbeat({}),{status:'disabled'});
  assert.deepEqual(await sendHeartbeat({urlFile:path.join(f.directory,'missing')}),{status:'failed'});
  await fs.writeFile(f.urlFile,url+'\nextra');
  assert.deepEqual(await sendHeartbeat({urlFile:f.urlFile}),{status:'failed'});
}));
test('HTTP transport sends empty POST, rejects redirects/errors and bounds a stalled request',async()=>{
  for(const statusCode of [200,301,401,500]) {
    let calls=0,destroyed=false;
    const transport=(_,options,callback)=>{
      calls++;assert.equal(options.method,'POST');assert.equal(options.headers['Content-Length'],'0');assert.equal(options.rejectUnauthorized,true);
      const request=new EventEmitter();request.end=()=>queueMicrotask(()=>callback({statusCode,destroy(){destroyed=true;}}));request.destroy=()=>{};return request;
    };
    assert.equal(await postHeartbeat(url,{transport}),statusCode===200);assert.equal(calls,1);assert(destroyed);
  }
  let destroyed=false;
  const transport=()=>{const r=new EventEmitter();r.end=()=>{};r.destroy=()=>{destroyed=true;};return r;};
  assert.equal(await postHeartbeat(url,{timeoutMs:20,transport}),false);assert(destroyed);
});
test('monitoring state preserves last delivery without storing URL or diagnostics',async()=>fixture(async f=>{
  await recordHeartbeat(f.directory,{status:'delivered'});
  const success=JSON.parse(await fs.readFile(path.join(f.directory,'heartbeat.json'),'utf8'));
  await recordHeartbeat(f.directory,{status:'failed'});
  const failed=JSON.parse(await fs.readFile(path.join(f.directory,'heartbeat.json'),'utf8'));
  assert.equal(failed.lastSuccess,success.lastSuccess);assert.equal(failed.status,'failed');assert(!JSON.stringify(failed).includes(url));
}));
