import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import { spawnSync } from 'node:child_process';
import { createHash, generateKeyPairSync, randomBytes } from 'node:crypto';
import { checksum, validateManifest, withLock } from './offsite-backup-lib.mjs';

export const postgres = 'postgres:18-alpine@sha256:4239b4eefbca93fc6c8acc998198c6fdccfdf74d1c05f4aebf882998bdc01411';
const projectPattern = /^vampire-snapshot-[a-f0-9]{12}$/;
const buildPaths = ['.mvn','mvnw','mvnw.cmd','pom.xml','LICENSE','NOTICE','licenses','.dockerignore','generated-sources','openapi','src/main','frontend','docker/api','scripts/GenerateDevJwtKeys.java','scripts/check-distribution.py'];
const posix = value => value.replaceAll('\\','/');
const same = (left,right) => JSON.stringify(left) === JSON.stringify(right);
const requireThat = (condition,message) => { if (!condition) throw new Error(message); };
export const hash = value => createHash('sha256').update(value).digest('hex');
export function privateDirectory(directory) {
  fs.mkdirSync(directory,{recursive:true,mode:0o700});
  requireThat(fs.realpathSync(directory)===path.resolve(directory),'Redirected private directory');
  if(process.platform==='win32') {
    const user=spawnSync('whoami',[],{encoding:'utf8',windowsHide:true});
    requireThat(user.status===0,'Cannot determine private directory owner');
    const acl=spawnSync(path.join(process.env.SystemRoot,'System32/icacls.exe'),[directory,'/inheritance:r','/grant:r',`${user.stdout.trim()}:(OI)(CI)F`,'*S-1-5-18:(OI)(CI)F'],{windowsHide:true,stdio:'ignore'});
    requireThat(acl.status===0,'Cannot protect snapshot directory');
  } else fs.chmodSync(directory,0o700);
}
export function storageFor(root) {
  return path.join(process.env.LOCALAPPDATA ?? path.join(os.homedir(),'.local/state'),'VampireDatabaseSnapshots',hash(fs.realpathSync(root)).slice(0,16));
}
export function writePrivate(file,value) {
  fs.writeFileSync(file,typeof value==='string'||Buffer.isBuffer(value)?value:JSON.stringify(value,null,2)+'\n',{mode:0o600});
}
function atomicPrivate(file,value) {
  const temporary=`${file}.${randomBytes(6).toString('hex')}.tmp`;
  writePrivate(temporary,value);fs.renameSync(temporary,file);
}
export function validateState(state,root,storage) {
  requireThat(state.version===1 && state.root===root && projectPattern.test(state.project),'Invalid snapshot ownership marker');
  requireThat(state.directory===path.join(storage,state.project),'Invalid snapshot runtime path');
  if(state.baseURL) requireThat(/^http:\/\/127\.0\.0\.1:\d+$/.test(state.baseURL),'Invalid snapshot browser origin');
  requireThat(/^[a-f0-9]{64}$/.test(state.backup.sha256),'Invalid snapshot backup identity');
  requireThat(/^[A-Za-z0-9_-]{43}$/.test(state.dbPassword),'Invalid private snapshot credential');
  requireThat(fs.realpathSync(state.directory)===state.directory,'Redirected snapshot runtime');
  return state;
}
export function validateModel(model,state,root) {
  requireThat(same(Object.keys(model.services).sort(),['api','db','web']),'Unexpected snapshot services');
  requireThat(same(Object.keys(model.networks).sort(),['ingress','isolated']) && model.networks.isolated.internal===true && !model.networks.isolated.external && model.networks.isolated.name===`${state.project}_isolated`,'Snapshot backend network must be isolated and project-owned');
  requireThat(model.networks.ingress.name===`${state.project}_ingress`&&!model.networks.ingress.external&&!model.networks.ingress.driver_opts,'Snapshot ingress must be project-owned');
  requireThat(same(Object.keys(model.volumes).sort(),['snapshot-badges','snapshot-db']),'Unexpected snapshot storage');
  for(const name of Object.keys(model.volumes)) requireThat(model.volumes[name].name===`${state.project}_${name}`&&!model.volumes[name].external&&!model.volumes[name].driver_opts&&(!model.volumes[name].driver||model.volumes[name].driver==='local'),'Snapshot volume must be project-owned local storage');
  requireThat(!model.networks.isolated.driver_opts&&Object.keys(model.networks.isolated.ipam??{}).length===0&&(!model.networks.isolated.driver||model.networks.isolated.driver==='bridge'),'Unexpected backend network routing');
  requireThat(Object.keys(model.networks.ingress.ipam??{}).length===0&&(!model.networks.ingress.driver||model.networks.ingress.driver==='bridge'),'Unexpected ingress network routing');
  const bindings=Object.entries(model.services).flatMap(([name,s])=>(s.ports??[]).map(p=>[name,p.host_ip,p.target,p.published]));
  requireThat(bindings.length===1 && bindings[0][0]==='web' && bindings[0][1]==='127.0.0.1' && bindings[0][2]===80 && (!bindings[0][3]||bindings[0][3]==='0'),'Only a dynamically allocated loopback web port is allowed');
  const app=model.services.api.environment;
  requireThat(app.DB_URL==='jdbc:postgresql://db:5432/vampiredatabase'&&app.DB_USERNAME==='snapshot'&&app.DB_PASSWORD===state.dbPassword,'Snapshot database connection changed');
  requireThat(model.services.db.image===postgres&&model.services.db.environment.POSTGRES_USER==='snapshot'&&model.services.db.environment.POSTGRES_PASSWORD===state.dbPassword,'Unexpected snapshot PostgreSQL identity');
  for(const key of ['QUARKUS_FLYWAY_MIGRATE_AT_START','APP_FLYWAY_LEGACY_IMPORT_MIGRATE_AT_START','APP_FLYWAY_DEV_SEED_MIGRATE_AT_START','APP_SAMPLE_USERS_ENABLED','APP_DIAGNOSTICS_SQL_ENABLED']) requireThat(app[key]==='false',`Unexpected snapshot startup setting: ${key}`);
  requireThat(app.JWT_ISSUER===state.project && app.JWT_PRIVATE_KEY_LOCATION==='file:/run/snapshot-keys/privateKey.pem'&&app.JWT_PUBLIC_KEY_LOCATION==='file:/run/snapshot-keys/publicKey.pem','Snapshot signing identity changed');
  requireThat(model.services.api.image===`${state.project}-api`&&posix(model.services.api.build.context)===posix(path.join(state.directory,'code')),'Unexpected snapshot build source');
  requireThat(Object.keys(model.services.api.build).every(key=>['context','dockerfile'].includes(key)),'Unexpected snapshot build access');
  const allowed=new Map([
    [`web:/usr/share/nginx/html`,path.join(state.directory,'code/frontend')],
    [`web:/etc/nginx/conf.d/default.conf`,path.join(root,'docker/nginx/snapshot.conf')],
    [`api:/run/snapshot-keys`,path.join(state.directory,'keys')],
    [`api:/snapshot-seed-badges`,path.join(state.directory,'seed-badges')]
  ]);
  const volumeTargets={db:{'/var/lib/postgresql':'snapshot-db'},api:{'/app/frontend/badges':'snapshot-badges'},web:{'/var/lib/vampiredatabase/badges':'snapshot-badges'}};
  for(const [name,service] of Object.entries(model.services)) {
    requireThat(same(Object.keys(service.networks).sort(),name==='web'?['ingress','isolated']:['isolated'])&&!service.network_mode&&!service.privileged&&!service.cap_add&&!service.devices&&!service.extra_hosts&&!service.env_file&&!service.configs&&!service.secrets&&!service.volumes_from,'Unexpected snapshot container access');
    requireThat(service.volumes.length===(name==='db'?1:3),'Unexpected snapshot mounts');
    for(const mount of service.volumes) {
      if(mount.type==='bind') requireThat(mount.read_only===true&&posix(mount.source)===posix(allowed.get(`${name}:${mount.target}`)??'(forbidden)'),'Unexpected snapshot host mount');
      else {
        requireThat(mount.type==='volume'&&volumeTargets[name][mount.target]===mount.source,'Unexpected snapshot volume mount');
        if(name==='web') requireThat(mount.read_only===true,'Snapshot web must not write badges');
      }
    }
  }
}

export class SnapshotRunner {
  constructor(root,storage=storageFor(root)) {
    this.root=fs.realpathSync(root); this.storage=path.resolve(storage); this.stage='initialization';
    privateDirectory(this.storage);
    this.activeFile=path.join(this.storage,'active.json'); this.pendingFile=path.join(this.storage,'pending.json');
    this.env={...process.env};
    for(const key of Object.keys(this.env)) if(/^(COMPOSE_|APP_|DB_|JWT_|PROD_|TEST_|DEV_|TUNNEL_|BADGE_|BACKUP_|CLOUDFLARED_|SNAPSHOT_)/.test(key)) delete this.env[key];
  }
  run(program,args,{input,env,output,source,cwd}={}) {
    const descriptor=output?fs.openSync(output,'w',0o600):undefined;
    const incoming=source?fs.openSync(source,'r'):undefined;
    let result;
    try { result=spawnSync(program,args,{cwd:cwd??this.root,env:{...this.env,...env},input,encoding:'utf8',windowsHide:true,maxBuffer:64*1024*1024,stdio:[incoming??'pipe',descriptor??'pipe','pipe']}); }
    finally {if(descriptor!==undefined)fs.closeSync(descriptor);if(incoming!==undefined)fs.closeSync(incoming)}
    if(result.error||result.status!==0) {
      writePrivate(path.join(this.storage,'last-error.log'),String(result.stderr??result.error??'Command failed'));
      throw new Error(`Snapshot operation failed at ${this.stage}; inspect the private last-error.log`);
    }
    return result.stdout?.trim()??'';
  }
  localDocker() {
    const context=this.run('docker',['context','show']);
    const endpoint=JSON.parse(this.run('docker',['context','inspect',context]))[0].Endpoints.docker.Host;
    requireThat(!process.env.DOCKER_HOST&&/^(npipe:\/\/|unix:\/\/)/.test(endpoint),'Snapshots require a local Docker context');
    this.env.DOCKER_CONTEXT=context;
    this.run('docker',['info','--format','{{.ServerVersion}}']);
  }
  read(file=this.activeFile) {
    requireThat(!fs.lstatSync(file).isSymbolicLink(),'Redirected snapshot state');
    return validateState(JSON.parse(fs.readFileSync(file,'utf8')),this.root,this.storage);
  }
  compose(state,args) {
    validateState(state,this.root,this.storage);
    return this.run('docker',['compose','--project-directory',this.root,'--env-file',path.join(state.directory,'empty.env'),'-p',state.project,'-f',path.join(this.root,'docker-compose.snapshot.yml'),...args],{env:{SNAPSHOT_PROJECT:state.project,SNAPSHOT_DIRECTORY:state.directory,SNAPSHOT_SOURCE:path.join(state.directory,'code'),SNAPSHOT_DB_PASSWORD:state.dbPassword}});
  }
  validate(state) {
    requireThat(!state.dockerContext||state.dockerContext===this.env.DOCKER_CONTEXT,'Use the original local Docker context for this snapshot');
    validateModel(JSON.parse(this.compose(state,['config','--format','json'])),state,this.root);
  }
  container(state,service) {return this.compose(state,['ps','-a','-q',service])}
  sql(container,statement) {
    return this.run('docker',['exec','-i','-e','PGOPTIONS=-c role=none -c TimeZone=UTC -c extra_float_digits=3 -c log_statement=none -c log_min_error_statement=panic -c log_parameter_max_length=0 -c log_parameter_max_length_on_error=0',container,'psql','-X','-qAt','-v','ON_ERROR_STOP=1','-U','snapshot','-d','vampiredatabase'],{input:statement});
  }
  async ready(container) {
    for(let i=0;i<90;i++) {
      const result=spawnSync('docker',['exec',container,'pg_isready','-h','127.0.0.1','-U','snapshot'],{env:this.env,windowsHide:true,stdio:'ignore'});
      if(result.status===0)return;
      await new Promise(resolve=>setTimeout(resolve,500));
    }
    throw new Error('Snapshot PostgreSQL readiness timeout');
  }
  skeleton(container) {this.sql(container,'CREATE ROLE vd_app_admin NOLOGIN; CREATE ROLE vd_audit_owner NOLOGIN;')}
  restore(container,file) {
    this.skeleton(container);
    // Docker's archive-copy API does not write into a running tmpfs mount.
    // Stream through exec so the original archive stays in memory-only staging.
    this.run('docker',['exec','-i',container,'sh','-c','umask 077; cat > /tmp/snapshot.dump'],{source:file});
    this.run('docker',['exec',container,'pg_restore','--exit-on-error','--no-owner','--no-acl','-U','snapshot','-d','vampiredatabase','/tmp/snapshot.dump']);
    this.run('docker',['exec',container,'rm','-f','/tmp/snapshot.dump']);
  }
  profiles(container) {
    return JSON.parse(this.sql(container,`SELECT coalesce(json_agg(p ORDER BY id),'[]') FROM (SELECT id,username,display_name AS "displayName",language_id AS "languageId",person_entity_id AS "personEntityId",stylesheet,active,coalesce((SELECT json_agg(name ORDER BY name) FROM user_permission up JOIN index_user_permission ip ON ip.id=up.index_user_permission_id WHERE up.user_id=u.id),'[]') permissions FROM users u) p;`));
  }
  fingerprints(container) {
    const tables=this.sql(container,"SELECT format('%I.%I',schemaname,tablename) FROM pg_tables WHERE schemaname NOT IN ('pg_catalog','information_schema') ORDER BY 1;").split('\n').filter(Boolean);
    return Object.fromEntries(tables.map(table=>[table,{rows:Number(this.sql(container,`SELECT count(*) FROM ${table};`)),sha256:hash(this.sql(container,`COPY (SELECT row_to_json(t)::text FROM ${table} t ORDER BY row_to_json(t)::text COLLATE "C") TO STDOUT;`))}]));
  }
  makeCode(state,revision) {
    const target=path.join(state.directory,'code'); fs.mkdirSync(target);
    if(revision==='working-tree') {
      const files=this.run('git',['ls-files','--cached','--others','--exclude-standard','-z']).split('\0').filter(Boolean);
      const selected=files.filter(name=>buildPaths.some(prefix=>name===prefix||name.startsWith(prefix+'/'))&&!name.startsWith('src/main/resources/keys/')&&!name.startsWith('src/main/resources/db/migration/seed/')&&!name.startsWith('frontend/badges/'));
      for(const name of selected) {
        const source=path.join(this.root,name); if(!fs.existsSync(source))continue;
        requireThat(fs.lstatSync(source).isFile(),'Only regular working-tree code files are allowed');
        const destination=path.join(target,name);fs.mkdirSync(path.dirname(destination),{recursive:true});fs.copyFileSync(source,destination);
      }
      state.codeRevision=this.run('git',['rev-parse','HEAD']);state.workingTree=true;
    } else {
      requireThat(/^[a-zA-Z0-9_./-]+$/.test(revision)&&!revision.startsWith('-'),'Invalid code revision');
      state.codeRevision=this.run('git',['rev-parse','--verify',`${revision}^{commit}`]);
      const archive=path.join(state.directory,'code.tar');
      // Resolve existing paths so historical source revisions need not contain newer build helpers.
      // Private imports and signing material are never needed by snapshot reproduction.
      const listed=paths=>this.run('git',['ls-tree','--name-only',state.codeRevision,'--',...paths]).split('\n').filter(Boolean);
      // Archive whole safe subtrees rather than thousands of file arguments (Windows command limit).
      const main=listed(['src/main/']).filter(name=>name!=='src/main/resources');
      const resources=listed(['src/main/resources/']).filter(name=>!['src/main/resources/keys','src/main/resources/db'].includes(name));
      const database=listed(['src/main/resources/db/']).filter(name=>!['src/main/resources/db/migration','src/main/resources/db/snapshot'].includes(name));
      const migrations=listed(['src/main/resources/db/migration/']).filter(name=>name!=='src/main/resources/db/migration/seed');
      const selected=[...listed(buildPaths.filter(name=>!['src/main','frontend'].includes(name))),...listed(['frontend/']).filter(name=>name!=='frontend/badges'),...main,...resources,...database,...migrations];
      this.run('git',['archive','--format=tar','--output',archive,state.codeRevision,'--',...selected]);
      this.run('tar',['-xf',archive,'-C',target]);fs.unlinkSync(archive);
      state.workingTree=false;
    }
    // Nested badge volumes need a mountpoint inside the read-only frontend bind.
    if(fs.existsSync(path.join(target,'frontend')))fs.mkdirSync(path.join(target,'frontend/badges'),{recursive:true});
    const inspect=directory=>{for(const entry of fs.readdirSync(directory,{withFileTypes:true})){requireThat(!entry.isSymbolicLink(),'Code archive contains a symlink');if(entry.isDirectory())inspect(path.join(directory,entry.name));}};inspect(target);
    const sourceHashes=[];
    const fingerprint=directory=>{for(const entry of fs.readdirSync(directory,{withFileTypes:true}).sort((a,b)=>a.name.localeCompare(b.name))){const file=path.join(directory,entry.name);if(entry.isDirectory())fingerprint(file);else sourceHashes.push([posix(path.relative(target,file)),hash(fs.readFileSync(file))]);}};
    fingerprint(target);state.codeTree=hash(JSON.stringify(sourceHashes));
  }
  seedAssets(state,assets) {
    const directory=path.join(state.directory,'seed-badges');fs.mkdirSync(directory);
    const copy=source=>{if(!fs.existsSync(source))return;for(const entry of fs.readdirSync(source,{withFileTypes:true})){
      requireThat(entry.isFile()&&!entry.isSymbolicLink(),'Badge inputs must be regular files');
      if(entry.name==='manifest.json')continue;
      requireThat(/^[a-zA-Z0-9][a-zA-Z0-9_. -]*\.(webp|png|jpe?g|gif|svg)$/i.test(entry.name),'Unsupported badge filename');
      fs.copyFileSync(path.join(source,entry.name),path.join(directory,entry.name));
    }};
    if(assets) {
      const manifest=JSON.parse(fs.readFileSync(path.join(assets,'manifest.json'),'utf8'));
      for(const file of manifest.files) requireThat(path.basename(file.name)===file.name&&hash(fs.readFileSync(path.join(assets,file.name)))===file.sha256,'Badge capture checksum mismatch');
      copy(assets);state.assets={capturedAt:manifest.capturedAt,sourceRevision:manifest.sourceRevision,files:manifest.files.length};
    } else state.assets={files:0,externalOnly:true};
  }
  async resume(state) {
    this.stage='resume saved snapshot';this.validate(state);
    this.compose(state,['up','-d','--no-build','--no-deps','db']);
    const db=this.container(state,'db');await this.ready(db);
    requireThat(this.sql(db,'SELECT project FROM snapshot_runtime.identity;')===state.project,'Saved snapshot database identity mismatch');
    this.compose(state,['up','-d','--no-build','--no-deps','api','web']);
    // Compose can return while the Nginx entrypoint is still starting. After a
    // mount-layout change/recreation, reload only once its master is running.
    for(let i=0;i<30;i++) {
      try {
        this.compose(state,['exec','-T','web','sh','-ec','test -s /run/nginx.pid && kill -0 "$(cat /run/nginx.pid)"']);
        break;
      } catch(error) {
        if(i===29) throw error;
        await new Promise(resolve=>setTimeout(resolve,100));
      }
    }
    this.compose(state,['exec','-T','web','nginx','-t']);
    this.compose(state,['exec','-T','web','nginx','-s','reload']);
    const binding=this.compose(state,['port','web','80']);requireThat(/^127\.0\.0\.1:\d+$/.test(binding),'Unexpected resumed web binding');
    state.baseURL=`http://${binding}`;
    for(let i=0;i<120;i++){
      try{if((await fetch(state.baseURL+'/api/health',{signal:AbortSignal.timeout(2000)})).ok){atomicPrivate(this.activeFile,state);return state}}catch{}
      await new Promise(resolve=>setTimeout(resolve,1000));
    }
    throw new Error('Saved snapshot readiness timeout');
  }
  async prepare({backup,metadata,assets,revision='origin/production',syntheticFixture=false,baselineOf=null}) {
    requireThat(!process.env.CI||syntheticFixture,'CI may use synthetic snapshot fixtures only');
    requireThat(!fs.existsSync(this.pendingFile),'Incomplete snapshot exists; clean up with snapshot:down --pending');
    const manifest=JSON.parse(fs.readFileSync(metadata,'utf8'));validateManifest(manifest);
    if(baselineOf){
      validateState(baselineOf,this.root,this.storage);
      requireThat(path.resolve(backup)===path.join(baselineOf.directory,'sanitized.dump')&&path.resolve(metadata)===path.join(baselineOf.directory,'sanitized.json')&&manifest.sanitizedBaseline===true&&manifest.sha256===baselineOf.baseline?.sha256,'Invalid saved snapshot baseline');
    }
    requireThat(!syntheticFixture||manifest.syntheticFixture===true,'Synthetic fixture marker required');
    requireThat(fs.statSync(backup).size===manifest.size&&await checksum(backup)===manifest.sha256,'Snapshot source checksum mismatch');
    const project=`vampire-snapshot-${randomBytes(6).toString('hex')}`;
    const state={version:1,root:this.root,project,directory:path.join(this.storage,project),dockerContext:this.env.DOCKER_CONTEXT,backup:baselineOf?.backup??manifest,inputSha256:manifest.sha256,sourceBackup:baselineOf?.sourceBackup??path.resolve(backup),sourceMetadata:baselineOf?.sourceMetadata??path.resolve(metadata),sourceAssets:assets?path.resolve(assets):null,dbPassword:randomBytes(32).toString('base64url'),syntheticFixture,fromSavedBaseline:Boolean(baselineOf),phase:'preparing'};
    fs.mkdirSync(state.directory,{mode:0o700});writePrivate(this.pendingFile,state);writePrivate(path.join(state.directory,'empty.env'),'');
    const scrub=`${project}-scrub`;
    let promoted=false;
    try {
      this.stage='code and signing identity';this.makeCode(state,revision);this.seedAssets(state,assets);
      fs.mkdirSync(path.join(state.directory,'keys'),{mode:0o700});
      const keys=generateKeyPairSync('rsa',{modulusLength:2048,publicKeyEncoding:{type:'spki',format:'pem'},privateKeyEncoding:{type:'pkcs8',format:'pem'}});
      for(const name of ['publicKey','privateKey'])writePrivate(path.join(state.directory,`keys/${name}.pem`),keys[name]);
      this.validate(state);writePrivate(this.pendingFile,state);
      this.stage='application image build';this.compose(state,['build','api']);
      this.stage='temporary no-network restore';
      this.run('docker',['run','-d','--name',scrub,'--network','none','--tmpfs','/var/lib/postgresql','--tmpfs','/tmp','-e','POSTGRES_USER=snapshot','-e','POSTGRES_DB=vampiredatabase','-e','POSTGRES_PASSWORD','-e','POSTGRES_INITDB_ARGS=--auth-host=scram-sha-256',postgres,'postgres','-c','log_statement=none','-c','log_min_error_statement=panic','-c','log_parameter_max_length=0','-c','log_parameter_max_length_on_error=0'],{env:{POSTGRES_PASSWORD:state.dbPassword}});
      await this.ready(scrub);this.restore(scrub,backup);
      requireThat(await checksum(backup)===manifest.sha256,'Snapshot source changed during restore');
      const before=this.fingerprints(scrub),profiles=this.profiles(scrub);
      const profileHash=this.sql(scrub,"COPY (SELECT (to_jsonb(u)-'password_hash')::text FROM users u ORDER BY id) TO STDOUT;");
      const hashes=JSON.parse(this.sql(scrub,"SELECT coalesce(json_object_agg(id,password_hash),'{}') FROM users;"));
      const accounts=Object.fromEntries(profiles.map((profile,index)=>[`account-${String(index+1).padStart(3,'0')}`,{...profile,password:randomBytes(32).toString('base64url')+'!9a'}]));
      this.stage='offline credential replacement';
      this.sql(scrub,'BEGIN; TRUNCATE refresh_tokens; '+Object.values(accounts).map(a=>`UPDATE users SET password_hash=crypt('${a.password}',gen_salt('bf',12)) WHERE id='${a.id}';`).join('\n')+' COMMIT;');
      const after=this.fingerprints(scrub),newHashes=JSON.parse(this.sql(scrub,"SELECT coalesce(json_object_agg(id,password_hash),'{}') FROM users;"));
      requireThat(same(profiles,this.profiles(scrub))&&profileHash===this.sql(scrub,"COPY (SELECT (to_jsonb(u)-'password_hash')::text FROM users u ORDER BY id) TO STDOUT;"),'Snapshot user profile changed during sanitization');
      requireThat(Object.keys(hashes).length===Object.keys(newHashes).length&&Object.keys(hashes).every(id=>hashes[id]!==newHashes[id]),'Not all source credentials were replaced');
      requireThat(after['public.refresh_tokens'].rows===0,'Source refresh tokens remain');
      for(const table of Object.keys(before)) if(!['public.users','public.refresh_tokens'].includes(table))requireThat(same(before[table],after[table]),'Snapshot data changed during sanitization');
      state.sanitized={accounts:profiles.length,refreshTokensCleared:true,profilesPreserved:true,domainDataPreserved:true,rawPasswordsReplaced:true};
      writePrivate(path.join(state.directory,'accounts.json'),accounts);
      const sanitized=path.join(state.directory,'sanitized.dump');
      this.run('docker',['exec',scrub,'pg_dump','-U','snapshot','-d','vampiredatabase','-Fc'],{output:sanitized});
      state.baseline={sha256:await checksum(sanitized),size:fs.statSync(sanitized).size};
      writePrivate(path.join(state.directory,'sanitized.json'),{...state.backup,...state.baseline,sanitizedBaseline:true,syntheticFixture});
      this.run('docker',['rm','-f','-v',scrub]);
      this.stage='isolated persistent snapshot restore';this.compose(state,['up','-d','db']);
      const db=this.container(state,'db');await this.ready(db);this.restore(db,sanitized);
      requireThat(same(after,this.fingerprints(db)),'Sanitized snapshot restore mismatch');
      this.sql(db,`CREATE SCHEMA snapshot_runtime; CREATE TABLE snapshot_runtime.identity(project text NOT NULL,backup_sha text NOT NULL); INSERT INTO snapshot_runtime.identity VALUES('${project}','${state.backup.sha256}');`);
      state.dataFingerprint=after;state.phase='sanitized';writePrivate(this.pendingFile,state);
      this.stage='isolated application startup';
      this.compose(state,['run','--rm','--no-deps','--entrypoint','sh','api','-c','cp -a /snapshot-seed-badges/. /app/frontend/badges/']);
      this.compose(state,['up','-d','--no-build','api','web']);
      const binding=this.compose(state,['port','web','80']);requireThat(/^127\.0\.0\.1:\d+$/.test(binding),'Unexpected snapshot web binding');
      state.baseURL=`http://${binding}`;
      for(let attempt=0;attempt<120;attempt++) {
        try{if((await fetch(`${state.baseURL}/api/health`,{signal:AbortSignal.timeout(2000)})).ok){state.phase='ready';break}}catch{}
        await new Promise(resolve=>setTimeout(resolve,1000));
      }
      requireThat(state.phase==='ready','Snapshot API did not become ready');
      const marker=this.sql(db,'SELECT project FROM snapshot_runtime.identity;');requireThat(marker===project,'Snapshot database marker mismatch');
      const previous=fs.existsSync(this.activeFile)?this.read():null;
      atomicPrivate(this.activeFile,state);promoted=true;fs.unlinkSync(this.pendingFile);
      if(previous)try{this.remove(previous)}catch{writePrivate(path.join(this.storage,'retired.json'),previous)}
      return state;
    } catch(error) {
      if(promoted)throw new Error('New snapshot is ready; metadata cleanup needs attention in its private directory');
      spawnSync('docker',['rm','-f','-v',scrub],{env:this.env,windowsHide:true,stdio:'ignore'});
      try{this.remove(state);fs.rmSync(this.pendingFile,{force:true})}catch{throw new Error('Snapshot setup failed and cleanup needs attention; use snapshot:down --pending')}
      throw error;
    }
  }
  remove(state) {
    this.stage='owned snapshot cleanup';this.validate(state);
    const scrub=`${state.project}-scrub`;
    const probe=spawnSync('docker',['inspect',scrub,'--format','{{.Name}}'],{env:this.env,windowsHide:true,stdio:'ignore'});
    if(probe.status===0)this.run('docker',['rm','-f','-v',scrub]);
    this.compose(state,['down','--volumes','--remove-orphans']);
    requireThat(path.dirname(state.directory)===this.storage&&fs.realpathSync(state.directory)===state.directory,'Unsafe snapshot cleanup path');
    fs.rmSync(state.directory,{recursive:true});
    spawnSync('docker',['image','rm',`${state.project}-api`],{env:this.env,windowsHide:true,stdio:'ignore'});
  }
  async locked(work) {
    try{return await withLock(this.storage,work)}catch(error){
      if(error.message==='Another offsite backup sync is running')throw new Error('Another snapshot operation is running; close its inspector or wait for its checks');
      throw error;
    }
  }
}
