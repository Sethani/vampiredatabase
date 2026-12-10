import fs from 'node:fs/promises';
import path from 'node:path';
import { spawn, spawnSync, execFileSync } from 'node:child_process';
import net from 'node:net';
import pg from 'pg';

export const ssh = path.join(process.env.SystemRoot ?? '/usr', process.platform === 'win32' ? 'System32/OpenSSH/ssh.exe' : 'bin/ssh');
export const options = ['-o','BatchMode=yes','-o','StrictHostKeyChecking=yes','-o','ConnectTimeout=15','-o','ServerAliveInterval=15','-o','ServerAliveCountMax=2','-o','HostName=100.70.15.54','-o','HostKeyAlias=77.216.225.185'];
export async function privateDirectory(directory) {
  await fs.mkdir(directory,{recursive:true,mode:0o700});
  if(process.platform === 'win32') {
    const user=execFileSync('whoami',[],{encoding:'utf8',windowsHide:true}).trim();
    execFileSync(path.join(process.env.SystemRoot,'System32/icacls.exe'),[directory,'/inheritance:r','/grant:r',`${user}:(OI)(CI)F`,'*S-1-5-18:(OI)(CI)F'],{windowsHide:true,stdio:'ignore'});
  }
}
export function remote(source,payload) {
  if(process.env.CI) throw new Error('Live maintenance is prohibited in CI');
  const input=`import json,base64\nPAYLOAD=json.loads(base64.b64decode('${Buffer.from(JSON.stringify(payload)).toString('base64')}'))\n${source}`;
  const r=spawnSync(ssh,[...options,'sethani-vps','python3 -'],{input,encoding:'utf8',windowsHide:true,timeout:300000,maxBuffer:2*1024*1024});
  if(r.status!==0) throw new Error('Remote maintenance failed; no credentials or remote diagnostic text were printed.');
  return JSON.parse(r.stdout.trim());
}
export async function verifyAdmin(account) {
  const server=net.createServer();
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  const port=server.address().port;
  await new Promise(resolve=>server.close(resolve));
  const tunnel=spawn(ssh,[...options,'-N','-T','-o','ExitOnForwardFailure=yes','-L',`127.0.0.1:${port}:127.0.0.1:15432`,'sethani-vps'],{windowsHide:true,stdio:'ignore'});
  let spawnError; tunnel.on('error',e=>{spawnError=e;});
  const connect= password=>new pg.Client({host:'127.0.0.1',port,database:'vampiredatabase',user:account.username,password,connectionTimeoutMillis:10000});
  try {
    let ready=false;
    for(let i=0;i<50;i++) {
      ready=await new Promise(resolve=>{const s=net.connect({host:'127.0.0.1',port});s.once('connect',()=>{s.destroy();resolve(true);});s.once('error',()=>resolve(false));});
      if(ready) break;
      if(spawnError||tunnel.exitCode!==null) break;
      await new Promise(resolve=>setTimeout(resolve,200));
    }
    if(!ready) throw new Error('Temporary SSH verification forward failed');
    const client=connect(account.password);
    try { await client.connect(); const r=await client.query('SELECT session_user AS name, rolsuper FROM pg_roles WHERE rolname=session_user');
      if(r.rows[0]?.name!==account.username||!r.rows[0]?.rolsuper) throw new Error('Emergency administrator identity mismatch');
      const tables=await client.query("SELECT count(*)::int AS tables FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname IN ('public','vd_audit') AND c.relkind='r'");
      if(tables.rows[0].tables<1) throw new Error('Application tables were not visible');
      await client.query('SELECT 1 FROM public.person LIMIT 0');
    } finally { await client.end(); }
    const wrong=connect('intentionally-wrong-verification-password');
    let denied=false;
    try { await wrong.connect(); } catch(e) {denied=e.code==='28P01';} finally {await wrong.end();}
    if(!denied) throw new Error('Incorrect administrator password was not rejected');
  } finally { tunnel.kill(); }
}
