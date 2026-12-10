import fs from 'node:fs/promises';
import path from 'node:path';
import net from 'node:net';
import { spawn, execFileSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { fileURLToPath } from 'node:url';
import pg from 'pg';
import { newCredential, passwordSql } from './database-passwords.mjs';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const directory = path.join(process.env.LOCALAPPDATA ?? path.join(process.env.HOME, '.local/share'), 'VampireDatabaseAccess');
const stateFile = path.join(directory, 'operation.json');
const command = process.argv[2];
const ssh = process.platform === 'win32' ? path.join(process.env.SystemRoot,'System32/OpenSSH/ssh.exe') : 'ssh';
const sshOptions = ['-o','BatchMode=yes','-o','StrictHostKeyChecking=yes','-o','ConnectTimeout=15',
  '-o','ServerAliveInterval=15','-o','ServerAliveCountMax=2',
  '-o','HostName=100.70.15.54','-o','HostKeyAlias=77.216.225.185'];
if (!['prepare','apply','verify'].includes(command)) throw new Error('Use prepare, apply --apply-production, or verify');
async function privateJson(name, data) {
  await fs.writeFile(path.join(directory,name), JSON.stringify(data,null,2)+'\n',{flag:'wx',mode:0o600});
}
if (command === 'prepare') {
  await fs.mkdir(directory,{recursive:true,mode:0o700});
  for (const name of ['operation.json','sethani.json','veerybird.json','receipt.json']) {
    try { await fs.access(path.join(directory,name)); throw new Error('Existing credentials found; refusing to overwrite or reset individual passwords.'); }
    catch(error) { if(error.code!=='ENOENT')throw error; }
  }
  if (process.platform === 'win32') {
    const user = execFileSync('whoami',[],{encoding:'utf8',windowsHide:true}).trim();
    execFileSync(path.join(process.env.SystemRoot,'System32/icacls.exe'),[directory,'/inheritance:r','/grant:r',`${user}:(OI)(CI)F`,'*S-1-5-18:(OI)(CI)F'],{windowsHide:true,stdio:'ignore'});
  }
  const personal = ['sethani','veerybird'].map(newCredential);
  const application = newCredential('vampire');
  await privateJson('operation.json',{operation:randomBytes(16).toString('hex'),personal,application});
  for (const item of personal) await privateJson(`${item.username}.json`,{username:item.username,password:item.password,database:'vampiredatabase',connection:'Use your existing SSH-over-Tailscale tunnel and its local port.'});
  console.log(`Credentials prepared privately in ${directory}. No production changes made.`);
  process.exit(0);
}

async function verify() {
  const server = net.createServer();
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  const port = server.address().port;
  await new Promise(resolve=>server.close(resolve));
  const tunnel = spawn(ssh,[...sshOptions,'-N','-T','-o','ExitOnForwardFailure=yes','-L',`127.0.0.1:${port}:127.0.0.1:15432`,'sethani-vps'],{windowsHide:true,stdio:'ignore'});
  let spawnError;
  tunnel.on('error',error=>{spawnError=error;});
  const clients=[];
  const table='vd_access_check_'+randomBytes(6).toString('hex');
  try {
    for (let attempt=0;attempt<50;attempt++) {
      const connected=await new Promise(resolve=>{const socket=net.connect({host:'127.0.0.1',port});socket.once('connect',()=>{socket.destroy();resolve(true);});socket.once('error',()=>resolve(false));});
      if (connected) break;
      if (spawnError || tunnel.exitCode!==null) throw new Error('SSH verification tunnel failed');
      await new Promise(resolve=>setTimeout(resolve,200));
    }
    for (const user of ['sethani','veerybird']) {
      const account=JSON.parse(await fs.readFile(path.join(directory,`${user}.json`),'utf8'));
      const client=new pg.Client({host:'127.0.0.1',port,database:'vampiredatabase',user,password:account.password,connectionTimeoutMillis:10000});
      clients.push(client);
      await client.connect();
      const wrong=new pg.Client({host:'127.0.0.1',port,database:'vampiredatabase',user,password:'intentionally-invalid-verification-password',connectionTimeoutMillis:10000});
      let rejected=false;
      try { await wrong.connect(); } catch(error) { rejected=error.code==='28P01'; } finally { await wrong.end(); }
      if(!rejected)throw new Error('Expected SCRAM rejection of incorrect personal password');
      const result=await client.query('SELECT session_user AS actor,current_user AS active_role');
      if(result.rows[0].actor!==user||result.rows[0].active_role!=='vd_app_admin')throw new Error('Unexpected database identity');
      await client.query('SELECT count(*) FROM public.users');
    }
    await clients[0].query(`CREATE TABLE public.${table}(id integer PRIMARY KEY,value text)`);
    await clients[0].query(`INSERT INTO public.${table} VALUES(1,'verification')`);
    await clients[1].query(`ALTER TABLE public.${table} ADD COLUMN verified boolean`);
    await clients[1].query(`UPDATE public.${table} SET verified=true WHERE id=1`);
    const audit=await clients[0].query('SELECT count(DISTINCT actor)::int AS actors FROM vd_audit.events WHERE object_identity=$1',[`public.${table}`]);
    if(audit.rows[0].actors!==2)throw new Error('Missing personal audit attribution');
    console.log('Both personal logins verified through SSH over Tailscale; cross-user DDL/DML and audit attribution passed.');
  } finally {
    if(clients[0]) { try { await clients[0].query(`DROP TABLE IF EXISTS public.${table}`); }catch{/* preserve original failure */} }
    for(const client of clients){try{await client.end();}catch{/* cleanup */}}
    tunnel.kill();
  }
}
if(command==='verify'){await verify();process.exit(0);}
if(!process.argv.includes('--apply-production'))throw new Error('Explicit --apply-production is required');
const state=JSON.parse(await fs.readFile(stateFile,'utf8'));
const payload={operation:state.operation,application:state.application,
  setupSql:await fs.readFile(path.join(root,'scripts/database-access.sql'),'utf8'),personalSql:state.personal.map(passwordSql)};
const source=await fs.readFile(path.join(root,'scripts/database-access-operator.py'),'utf8');
const input=`import json,base64\nPAYLOAD=json.loads(base64.b64decode('${Buffer.from(JSON.stringify(payload)).toString('base64')}'))\n${source}`;
const child=spawn(ssh,[...sshOptions,'sethani-vps','python3 -'],{windowsHide:true,stdio:['pipe','pipe','pipe']});
let output='';
child.stdout.on('data',chunk=>{output+=chunk.toString();});
child.stderr.on('data',()=>{/* Do not echo remote SQL/tracebacks containing credential material. */});
const finished=new Promise((resolve,reject)=>{child.on('error',reject);child.on('close',code=>code===0?resolve():reject(new Error('Production operator action failed; inspect its private recovery receipt.')));});
child.stdin.on('error',()=>{});
child.stdin.end(input);
try { await finished; } catch(error) {
  await fs.writeFile(path.join(directory,'failure-receipt.json'),output||JSON.stringify({status:'connection interrupted',operation:state.operation}),{mode:0o600});
  throw new Error(`Operator action requires inspection; private receipt: ${path.join(directory,'failure-receipt.json')}`);
}
const receipt=JSON.parse(output.trim());
if(receipt.status!=='complete')throw new Error('Operator action did not complete');
await fs.writeFile(path.join(directory,'receipt.json'),JSON.stringify(receipt,null,2)+'\n',{mode:0o600});
await verify();
await fs.unlink(stateFile);
console.log(`Application and backup service verified after password rotation. Personal credentials: ${directory}`);
