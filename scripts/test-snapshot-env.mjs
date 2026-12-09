import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import {fileURLToPath} from 'node:url';
import {randomBytes} from 'node:crypto';
import {spawnSync} from 'node:child_process';
import {SnapshotRunner,hash,postgres,validateModel} from './snapshot-lib.mjs';
import {checksum} from './offsite-backup-lib.mjs';

const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const temporary=fs.mkdtempSync(path.join(os.tmpdir(),'vampire-snapshot-fixture-'));
const runner=new SnapshotRunner(root,path.join(temporary,'runtime'));
const source=`vampire-snapshot-source-${randomBytes(6).toString('hex')}`;
const canary=`vampire-snapshot-canary-${randomBytes(6).toString('hex')}`;
let state;
try{
  runner.localDocker();
  runner.run('docker',['run','-d','--name',source,'--network','none','--tmpfs','/var/lib/postgresql','--tmpfs','/tmp','-e','POSTGRES_USER=snapshot','-e','POSTGRES_DB=vampiredatabase','-e','POSTGRES_PASSWORD=synthetic-fixture-only',postgres]);
  await runner.ready(source);
  const migrations=path.join(root,'src/main/resources/db/migration/schema');
  for(const name of fs.readdirSync(migrations).filter(n=>n.endsWith('.sql')).sort((a,b)=>parseInt(a.slice(1))-parseInt(b.slice(1))))runner.sql(source,fs.readFileSync(path.join(migrations,name),'utf8'));
  runner.sql(source,"CREATE ROLE vampire LOGIN SUPERUSER;\n"+fs.readFileSync(path.join(root,'scripts/database-access.sql'),'utf8'));
  runner.sql(source,`INSERT INTO users(id,username,display_name,password_hash,active) VALUES
    ('10000000-0000-0000-0000-000000000001','fixture-owner','Fixture owner',crypt('source-password-not-valid-in-clone',gen_salt('bf',4)),true),
    ('10000000-0000-0000-0000-000000000002','fixture-reader','Fixture reader',crypt('source-password-not-valid-in-clone',gen_salt('bf',4)),true),
    ('10000000-0000-0000-0000-000000000003','fixture-inactive','Fixture inactive',crypt('source-password-not-valid-in-clone',gen_salt('bf',4)),false);
    INSERT INTO user_permission(user_id,index_user_permission_id) SELECT '10000000-0000-0000-0000-000000000001',id FROM index_user_permission WHERE name IN ('Read','Write','Owner');
    INSERT INTO user_permission(user_id,index_user_permission_id) SELECT '10000000-0000-0000-0000-000000000002',id FROM index_user_permission WHERE name='Read';
    INSERT INTO refresh_tokens(user_id,token_hash,expires_at) VALUES ('10000000-0000-0000-0000-000000000001','synthetic-original-refresh-hash',now()+interval '1 day');`);
  const original=runner.fingerprints(source);
  const backup=path.join(temporary,'fixture.dump'),metadata=path.join(temporary,'fixture.json');
  runner.run('docker',['exec',source,'pg_dump','-U','snapshot','-d','vampiredatabase','-Fc'],{output:backup});
  const sha=await checksum(backup);
  fs.writeFileSync(metadata,JSON.stringify({name:'vampiredatabase-prod-20261209-000000-ABC123.dump',sha256:sha,size:fs.statSync(backup).size,createdAt:new Date().toISOString(),syntheticFixture:true}));
  if(process.env.CI)await assert.rejects(runner.prepare({backup,metadata,revision:'HEAD',syntheticFixture:false}),/CI/);
  state=await runner.prepare({backup,metadata,revision:'HEAD',syntheticFixture:true});
  runner.validate(state);
  assert.equal(fs.existsSync(path.join(state.directory,'code/src/main/resources/keys')),false,'Embedded signing keys entered the build context');
  const model=JSON.parse(runner.compose(state,['config','--format','json']));
  for(const mutate of [m=>m.services.db.ports=[{host_ip:'127.0.0.1',published:'15432',target:5432}],m=>m.services.api.environment.DB_URL='jdbc:postgresql://production.invalid/db',m=>m.networks.isolated.internal=false,m=>m.services.api.networks.ingress={},m=>m.services.web.volumes[0].source=path.join(root,'.env'),m=>m.services.api.environment.APP_SAMPLE_USERS_ENABLED='true']){
    const changed=structuredClone(model);mutate(changed);assert.throws(()=>validateModel(changed,state,root));
  }
  const db=runner.container(state,'db');
  assert.equal(runner.sql(db,'SELECT count(*) FROM refresh_tokens;'),'0');
  assert.equal(runner.sql(db,"SELECT count(*) FROM users WHERE password_hash=crypt('source-password-not-valid-in-clone',password_hash);"),'0');
  assert.equal(runner.sql(db,"SELECT active FROM users WHERE username='fixture-inactive';"),'f');
  assert.equal(runner.sql(db,"SELECT count(*) FROM pg_roles WHERE rolname IN ('sethani','veerybird','vampire');"),'0');
  const backend=JSON.parse(runner.run('docker',['network','inspect',`${state.project}_isolated`]))[0];assert.equal(backend.Internal,true);
  runner.run('docker',['run','-d','--name',canary,'--network','bridge','nginx:1.31-alpine']);
  const outside=JSON.parse(runner.run('docker',['inspect',canary]))[0].NetworkSettings.Networks.bridge.IPAddress;
  let blocked=false;try{runner.run('docker',['exec',db,'wget','-q','-T','2','-O','/dev/null',`http://${outside}`])}catch{blocked=true}assert(blocked,'Snapshot backend reached another network');
  runner.stage='synthetic snapshot browser suite';
  runner.run(process.execPath,[path.join(root,'node_modules/@playwright/test/cli.js'),'test','--config',path.join(root,'playwright.snapshot.config.js')],{env:{VAMPIRE_SNAPSHOT_STATE:runner.activeFile}});
  assert.deepEqual(runner.fingerprints(source),original,'Source database was modified');assert.equal(await checksum(backup),sha,'Source archive changed');
  const activeBefore=fs.readFileSync(runner.activeFile,'utf8');
  const badMetadata=path.join(temporary,'invalid.json');fs.writeFileSync(badMetadata,JSON.stringify({...JSON.parse(fs.readFileSync(metadata)),sha256:'0'.repeat(64)}));
  await assert.rejects(runner.prepare({backup,metadata:badMetadata,revision:'HEAD',syntheticFixture:true}),/checksum/);
  assert.equal(fs.readFileSync(runner.activeFile,'utf8'),activeBefore,'Failed refresh replaced the working snapshot');
  await assert.rejects(runner.prepare({backup,metadata,revision:'snapshot-missing-revision',syntheticFixture:true}),/failed/);
  assert.equal(fs.readFileSync(runner.activeFile,'utf8'),activeBefore,'Failed preparation replaced the working snapshot');
  assert.equal(fs.existsSync(runner.pendingFile),false,'Failed preparation left pending resources');
  const previousProject=state.project;
  const previousState=state;
  state=await runner.prepare({backup:path.join(state.directory,'sanitized.dump'),metadata:path.join(state.directory,'sanitized.json'),revision:'HEAD',syntheticFixture:true,baselineOf:state});
  assert.notEqual(state.project,previousProject);
  assert.equal(state.backup.sha256,previousState.backup.sha256,'Saved-baseline reset lost the original backup identity');
  assert.equal(runner.sql(runner.container(state,'db'),'SELECT count(*) FROM person;'),String(original['public.person'].rows),'Refresh retained test mutations');
  assert.equal((await fetch(state.baseURL+'/api/health')).status,200);
  runner.compose(state,['stop','web','api','db']);
  await runner.resume(state);
  assert.equal(runner.sql(runner.container(state,'db'),'SELECT count(*) FROM person;'),String(original['public.person'].rows),'Resume changed saved data');
  assert.deepEqual(runner.fingerprints(source),original,'Refresh modified the source database');
  assert.equal(await checksum(backup),sha,'Refresh modified the source archive');
  // Simulate the temporary memory-only container left by a killed preparation.
  runner.run('docker',['run','-d','--name',`${state.project}-scrub`,'--network','none','--tmpfs','/var/lib/postgresql','--tmpfs','/tmp',postgres,'sleep','300']);
  fs.rmSync(path.join(root,'.browser-results/snapshot-synthetic-error.log'),{force:true});
  console.log('PASS: snapshot isolation, original credentials/session removal, user profile preservation, browser login/write checks, source immutability and failed-refresh preservation.');
}catch(error){
  fs.mkdirSync(path.join(root,'.browser-results'),{recursive:true});
  const privateError=path.join(runner.storage,'last-error.log');
  if(fs.existsSync(privateError))fs.copyFileSync(privateError,path.join(root,'.browser-results/snapshot-synthetic-error.log'));
  if(state&&fs.existsSync(path.join(state.directory,'results')))fs.cpSync(path.join(state.directory,'results'),path.join(root,'.browser-results/snapshot-synthetic-results'),{recursive:true});
  console.error(error.message);
  console.error('Synthetic-only private diagnostics: '+temporary);
  throw error;
}finally{
  for(const file of [runner.pendingFile,runner.activeFile,path.join(runner.storage,'retired.json')])if(fs.existsSync(file)){runner.remove(runner.read(file));fs.unlinkSync(file)}
  if(state)assert.notEqual(spawnSync('docker',['inspect',`${state.project}-scrub`],{env:runner.env,windowsHide:true,stdio:'ignore'}).status,0,'Interrupted scrub container remains');
  for(const container of [source,canary]){assert(/^vampire-snapshot-(source|canary)-[a-f0-9]{12}$/.test(container));spawnSync('docker',['rm','-f','-v',container],{env:runner.env,windowsHide:true,stdio:'ignore'})}
  assert(path.dirname(temporary)===path.resolve(os.tmpdir())&&path.basename(temporary).startsWith('vampire-snapshot-fixture-'));
  fs.rmSync(temporary,{recursive:true});
}
