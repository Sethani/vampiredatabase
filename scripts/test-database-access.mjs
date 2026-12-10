import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { fileURLToPath } from 'node:url';
import { newCredential, passwordSql } from './database-passwords.mjs';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const container = `vampire-access-test-${randomBytes(6).toString('hex')}`;
const credentials = Object.fromEntries(['sethani','veerybird','vampire'].map(user => [user,newCredential(user)]));
let checks = 0;
function command(args, input, env = {}) {
  return spawnSync('docker', args, { cwd: root, input, env: { ...process.env, ...env }, encoding: 'utf8', windowsHide: true });
}
function clean(message) {
  let text = String(message ?? '');
  for (const item of Object.values(credentials)) text = text.replaceAll(item.password,'[removed]').replaceAll(item.verifier,'[removed]');
  return text.replace(/SCRAM-SHA-256\$[^\s']+/g,'[removed]');
}
function sql(user, input, options = {}) {
  const args = ['exec','-i'];
  if (options.password) args.push('-e','PGPASSWORD');
  args.push(container,'psql','-X','-q','-A','-t','-v','ON_ERROR_STOP=1','-U',user,'-d','vampiredatabase');
  if (options.password) args.push('-h','127.0.0.1');
  const result = command(args,input, options.password ? { PGPASSWORD: options.password } : {});
  if (options.denied) {
    assert.notEqual(result.status,0,'Expected denied SQL');
  } else {
    assert.equal(result.status,0,clean(result.stderr));
  }
  return result.stdout.trim();
}
function check(name, work) { work(); checks++; console.log(`PASS: ${name}`); }
try {
  const started = command(['run','-d','--name',container,'--network','none','--tmpfs','/var/lib/postgresql',
    '-e','POSTGRES_USER=vampire','-e','POSTGRES_DB=vampiredatabase','-e','POSTGRES_PASSWORD=synthetic-test-only',
    '-e','POSTGRES_INITDB_ARGS=--auth-host=scram-sha-256','postgres:18-alpine']);
  assert.equal(started.status,0,clean(started.stderr));
  let ready = false;
  for (let attempt=0; attempt<60; attempt++) {
    if (command(['exec',container,'pg_isready','-h','127.0.0.1','-U','vampire']).status===0) { ready=true; break; }
    await new Promise(resolve=>setTimeout(resolve,500));
  }
  assert(ready,'PostgreSQL readiness timeout');
  const migrations = path.join(root,'src/main/resources/db/migration/schema');
  for (const file of fs.readdirSync(migrations).sort((a,b)=>parseInt(a.slice(1))-parseInt(b.slice(1)))) {
    if (file.endsWith('.sql')) sql('vampire',fs.readFileSync(path.join(migrations,file),'utf8'));
  }
  const setup = fs.readFileSync(path.join(root,'scripts/database-access.sql'),'utf8');
  check('operator setup is transactional and repeatable',()=>{ sql('vampire',setup); sql('vampire',setup); });
  for (const user of ['sethani','veerybird']) sql('vampire',passwordSql(credentials[user]));
  check('both personal credentials authenticate with individual session identities',()=>{
    for (const user of ['sethani','veerybird']) {
      assert.equal(sql(user,'SELECT session_user || \'/\' || current_user;', {password:credentials[user].password}),`${user}/vd_app_admin`);
      sql(user,'SELECT count(*) FROM public.users; SELECT count(*) FROM public.person;',{password:credentials[user].password});
    }
  });
  check('personal roles lack cluster-wide powers',()=>{
    assert.equal(sql('vampire',"SELECT count(*) FROM pg_roles WHERE rolname IN ('sethani','veerybird') AND NOT (rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls);"),'2');
    for (const query of ['CREATE ROLE unwanted;', 'CREATE DATABASE unwanted;', 'DROP DATABASE postgres;', "ALTER ROLE vampire PASSWORD 'synthetic-denied';"]) {
      sql('sethani',query,{denied:true,password:credentials.sethani.password});
    }
  });
  check('developers share application ownership and new tables receive auditing',()=>{
    sql('sethani',"CREATE TABLE public.access_probe (id integer PRIMARY KEY, payload text); INSERT INTO public.access_probe VALUES (1,'CREDENTIAL_SENTINEL'); UPDATE public.access_probe SET payload='changed' WHERE id=1;",{password:credentials.sethani.password});
    sql('veerybird',"ALTER TABLE public.access_probe ADD COLUMN extra text; DELETE FROM public.access_probe WHERE id=1; INSERT INTO public.access_probe VALUES (2,'next',NULL); TRUNCATE public.access_probe;",{password:credentials.veerybird.password});
    assert.equal(sql('vampire',"SELECT count(DISTINCT actor) FROM vd_audit.events WHERE schema_name='public';"),'2');
    assert.equal(sql('vampire',"SELECT count(DISTINCT operation) FROM vd_audit.events WHERE operation IN ('INSERT','UPDATE','DELETE','TRUNCATE');"),'4');
  });
  check('audit metadata contains neither row values nor credential statements',()=>{
    const audit = sql('vampire','SELECT coalesce(json_agg(e)::text,\'[]\') FROM vd_audit.events e;');
    assert(!audit.includes('CREDENTIAL_SENTINEL'));
    for (const item of Object.values(credentials)) assert(!audit.includes(item.password) && !audit.includes(item.verifier));
    sql('sethani','DELETE FROM vd_audit.events;',{password:credentials.sethani.password,denied:true});
    sql('veerybird','TRUNCATE vd_audit.events;',{password:credentials.veerybird.password,denied:true});
  });
  check('audit preserves session identity after SET ROLE and excludes rolled-back changes',()=>{
    const before = sql('vampire','SELECT count(*) FROM vd_audit.events;');
    sql('sethani',"BEGIN; INSERT INTO public.access_probe VALUES (3,'rolled back',NULL); ROLLBACK;",{password:credentials.sethani.password});
    assert.equal(sql('vampire','SELECT count(*) FROM vd_audit.events;'),before);
    sql('sethani',"SET ROLE NONE; INSERT INTO public.access_probe VALUES (4,'committed',NULL);",{password:credentials.sethani.password});
    assert.equal(sql('vampire',"SELECT actor FROM vd_audit.events WHERE operation='INSERT' ORDER BY id DESC LIMIT 1;"),'sethani');
  });
  check('new schemas, table drops and schema changes are attributed',()=>{
    sql('veerybird',"CREATE SCHEMA access_extra; CREATE TABLE access_extra.probe(id integer); INSERT INTO access_extra.probe VALUES(1); DROP TABLE access_extra.probe; DROP SCHEMA access_extra;",{password:credentials.veerybird.password});
    assert.equal(sql('vampire',"SELECT count(*)>0 FROM vd_audit.events WHERE actor='veerybird' AND schema_name='access_extra' AND operation='INSERT';"),'t');
    assert.equal(sql('vampire',"SELECT count(*)>0 FROM vd_audit.events WHERE actor='veerybird' AND operation='DROP TABLE';"),'t');
  });
  check('application account can migrate and back up under its database owner role',()=>{
    assert.equal(sql('vampire','SELECT current_user;'),'vd_app_admin');
    sql('vampire','CREATE TABLE public.app_migration_probe(id integer); ALTER TABLE public.app_migration_probe ADD COLUMN value text; DROP TABLE public.app_migration_probe;');
    const dump = command(['exec',container,'pg_dump','-U','vampire','-d','vampiredatabase','-Fc','-f','/tmp/verify.dump']);
    assert.equal(dump.status,0,clean(dump.stderr));
  });
  check('owner-free recovery plus role bootstrap restores usable protected auditing',()=>{
    const restored=command(['exec',container,'pg_restore','--exit-on-error','--clean','--if-exists','--no-owner','--no-acl','--role=vampire','-U','vampire','-d','vampiredatabase','/tmp/verify.dump']);
    assert.equal(restored.status,0,clean(restored.stderr));
    sql('vampire',setup);
    sql('veerybird',"INSERT INTO public.access_probe VALUES(5,'after recovery',NULL);",{password:credentials.veerybird.password});
    assert.equal(sql('vampire',"SELECT nspowner::regrole FROM pg_namespace WHERE nspname='vd_audit';"),'vd_audit_owner');
    assert.equal(sql('vampire',"SELECT actor FROM vd_audit.events WHERE operation='INSERT' ORDER BY id DESC LIMIT 1;"),'veerybird');
  });
  check('application password rotation rejects the old credential and accepts the new one',()=>{
    sql('vampire',passwordSql(credentials.vampire));
    sql('vampire','SELECT 1;',{password:'synthetic-test-only',denied:true});
    assert.equal(sql('vampire','SELECT 1;',{password:credentials.vampire.password}),'1');
  });
  check('personal passwords rotate independently and one account can be revoked without affecting others',()=>{
    const previous=credentials.sethani;
    const replacement=newCredential('sethani');
    sql('sethani',`SET ROLE NONE; ALTER ROLE sethani PASSWORD '${replacement.verifier}';`,{password:previous.password});
    credentials.sethani=replacement;
    sql('sethani','SELECT 1;',{password:previous.password,denied:true});
    assert.equal(sql('sethani','SELECT 1;',{password:replacement.password}),'1');
    sql('vampire','SET ROLE NONE; ALTER ROLE sethani NOLOGIN; REVOKE vd_app_admin FROM sethani;');
    sql('sethani','SELECT 1;',{password:replacement.password,denied:true});
    assert.equal(sql('veerybird','SELECT 1;',{password:credentials.veerybird.password}),'1');
    assert.equal(sql('vampire','SELECT 1;',{password:credentials.vampire.password}),'1');
  });
  check('fresh runtime has application access without bootstrap catalog ownership',()=>{
    const admin=newCredential('vd_emergency_admin');
    sql('vampire',`SET ROLE NONE; CREATE ROLE vd_emergency_admin LOGIN SUPERUSER PASSWORD '${admin.verifier}';`);
    const runtimeSql=fs.readFileSync(path.join(root,'scripts/database-runtime.sql'),'utf8');
    sql('vd_emergency_admin',runtimeSql);sql('vd_emergency_admin',runtimeSql);
    assert.equal(sql('vd_runtime','SELECT session_user || \'/\' || current_user;',{password:credentials.vampire.password}),'vd_runtime/vd_app_admin');
    sql('vd_runtime','CREATE TABLE public.runtime_probe(id integer); INSERT INTO public.runtime_probe VALUES(1); ALTER TABLE public.runtime_probe ADD COLUMN value text; DROP TABLE public.runtime_probe;',{password:credentials.vampire.password});
    for(const query of ['SET ROLE vampire;','SELECT rolpassword FROM pg_authid;','CREATE DATABASE unwanted;','CREATE ROLE unwanted;']) {
      sql('vd_runtime',query,{password:credentials.vampire.password,denied:true});
    }
    const dump=command(['exec','-e','PGPASSWORD',container,'pg_dump','-h','127.0.0.1','-U','vd_runtime','-d','vampiredatabase','-Fc','-f','/tmp/runtime.dump'],undefined,{PGPASSWORD:credentials.vampire.password});
    assert.equal(dump.status,0,clean(dump.stderr));
    sql('vd_emergency_admin','SET ROLE NONE; CREATE DATABASE runtime_restored;');
    const restored=command(['exec',container,'pg_restore','--exit-on-error','--no-owner','--no-acl','-U','vd_emergency_admin','-d','runtime_restored','/tmp/runtime.dump']);
    assert.equal(restored.status,0,clean(restored.stderr));
    sql('vd_emergency_admin','ALTER ROLE vampire NOLOGIN;');
    sql('vampire','SELECT 1;',{password:credentials.vampire.password,denied:true});
    assert.equal(sql('vd_runtime','SELECT count(*)>=0 FROM public.users;',{password:credentials.vampire.password}),'t');
    assert.equal(sql('vd_emergency_admin','SELECT rolsuper FROM pg_roles WHERE rolname=session_user;',{password:admin.password}),'t');
    sql('vd_emergency_admin','SELECT 1;',{password:'deliberately-wrong',denied:true});
  });
  console.log(`${checks} database access/audit checks passed against PostgreSQL 18 and the full schema.`);
} finally {
  assert(/^vampire-access-test-[a-f0-9]{12}$/.test(container));
  command(['rm','-f','-v',container]);
}
