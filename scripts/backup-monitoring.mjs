import fs from 'node:fs/promises';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { readPingUrl, readCheckPair, sendHeartbeat } from './backup-heartbeat.mjs';
import { writeJson } from './offsite-backup-lib.mjs';
import { privateDirectory, remote } from './maintenance-ssh.mjs';

if(process.env.CI) throw new Error('Live monitoring commands are prohibited in CI');
const command=process.argv[2];
if(!['status','activate-laptop','disable-laptop','activate-vps','disable-vps','status-vps','acceptance-ping'].includes(command)) throw new Error('Use status, activate-laptop, disable-laptop, activate-vps, disable-vps, status-vps or acceptance-ping');
const runtime=path.join(process.env.LOCALAPPDATA??path.join(process.env.HOME,'.local/share'),'VampireDatabaseBackup');
const directory=path.join(runtime,'monitoring');
const configFile=path.join(runtime,'config.json');
await privateDirectory(directory);
if(command==='acceptance-ping') {
  const file=path.join(directory,'acceptance.url');
  const testUrl=await readPingUrl(file);
  for(const url of Object.values(await readCheckPair(directory))) {
    if(testUrl.toLowerCase()===url.toLowerCase()) throw new Error('Use a separate temporary acceptance check; production checks must not receive synthetic success');
  }
  const result=await sendHeartbeat({urlFile:file});
  if(result.status!=='delivered') throw new Error('Temporary acceptance heartbeat was not delivered');
  console.log('Temporary acceptance heartbeat delivered. This did not ping either production check.');process.exit(0);
}
if(command.endsWith('-vps')) {
  if(command!=='status-vps'&&!process.argv.includes('--apply-production')) throw new Error('Explicit --apply-production is required after reviewed deployment');
  const action=command.split('-')[0];
  const payload={action};
  if(action==='activate') payload.url=(await readCheckPair(directory)).vps;
  const source=await fs.readFile(new URL('./backup-monitoring-operator.py',import.meta.url),'utf8');
  console.log(JSON.stringify(remote(source,payload),null,2));
  process.exit(0);
}
const original=await fs.readFile(configFile,'utf8');
const config=JSON.parse(original);
if(command==='status') {
  let state={status:'not yet checked'};
  try {state=JSON.parse(await fs.readFile(path.join(config.stateDirectory,'heartbeat.json'),'utf8'));}catch{/* first run */}
  console.log(JSON.stringify({enabled:Boolean(config.heartbeatUrlFile),...state},null,2));process.exit(0);
}
await fs.writeFile(path.join(directory,'previous-laptop-config.json'),original,{mode:0o600});
if(command==='disable-laptop') {
  delete config.heartbeatUrlFile;
  await writeJson(configFile,config);
  console.log('Laptop heartbeat disabled. Pause the provider check to suppress missing-heartbeat alerts.');process.exit(0);
}
await readCheckPair(directory);
// Old runtimes must not silently ignore the candidate monitoring configuration.
const entry=path.join(runtime,'offsite-backup.mjs');
if(!(await fs.readFile(entry,'utf8')).includes('copyHeartbeat')) throw new Error('Install the reviewed laptop runtime before activation');
const candidate=path.join(runtime,'config.heartbeat-candidate.json');
const started=Date.now();
await fs.writeFile(candidate,JSON.stringify({...config,heartbeatUrlFile:path.join(directory,'laptop.url')},null,2)+'\n',{flag:'wx',mode:0o600});
try {
  const result=spawnSync(process.execPath,[entry,'--config',candidate],{windowsHide:true,encoding:'utf8',timeout:180000});
  if(result.status!==0) throw new Error('Candidate backup run failed; previous monitoring configuration retained');
  const state=JSON.parse(await fs.readFile(path.join(config.stateDirectory,'heartbeat.json'),'utf8'));
  if(state.status!=='delivered'||Date.parse(state.lastAttempt)<started) throw new Error('Heartbeat delivery not confirmed; previous monitoring configuration retained');
  await fs.rename(candidate,configFile);
} finally {await fs.rm(candidate,{force:true});}
console.log('Laptop heartbeat enabled after a fresh verified-copy heartbeat. No URLs were printed.');
