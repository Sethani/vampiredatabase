import fs from 'node:fs/promises';
import path from 'node:path';
import { spawn, spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { privateDirectory, remote, ssh, options } from './maintenance-ssh.mjs';

if(process.env.CI) throw new Error('Live backup identity operations are prohibited in CI');
const command=process.argv[2];
if(!['prepare','activate','verify'].includes(command)) throw new Error('Use prepare, activate, or verify');
const runtime=path.join(process.env.LOCALAPPDATA??path.join(process.env.HOME,'.local/share'),'VampireDatabaseBackup');
const directory=path.join(runtime,'identity');
const key=path.join(directory,'backup_ed25519');
const configFile=path.join(runtime,'config.json');
await privateDirectory(directory);
if(command==='prepare') {
  try {await fs.access(key);} catch(e) {
    if(e.code!=='ENOENT') throw e;
    const keygen=process.platform==='win32'?path.join(process.env.SystemRoot,'System32/OpenSSH/ssh-keygen.exe'):'ssh-keygen';
    const result=spawnSync(keygen,['-q','-t','ed25519','-N','','-C','VampireDatabase read-only backup','-f',key],{windowsHide:true,encoding:'utf8'});
    if(result.status!==0) throw new Error('Backup key generation failed');
  }
  const files={
    'backup-key.pub':await fs.readFile(key+'.pub','utf8'),
    'backup-reader.py':await fs.readFile(new URL('./backup-reader.py',import.meta.url),'utf8'),
    'install.sh':await fs.readFile(new URL('./install-backup-identity.sh',import.meta.url),'utf8')
  };
  const result=remote(`
import os
from pathlib import Path
root=Path.home()/'.local/share/vampire-backup-setup'
root.mkdir(parents=True,mode=0o700,exist_ok=True)
if root.is_symlink(): raise RuntimeError('Unexpected setup path')
os.chmod(root,0o700)
for name,text in PAYLOAD.items():
    if name not in ['backup-key.pub','backup-reader.py','install.sh']: raise RuntimeError('Unexpected setup file')
    file=root/name
    fd=os.open(file,os.O_CREAT|os.O_TRUNC|os.O_WRONLY|os.O_NOFOLLOW,0o700 if name=='install.sh' else 0o600)
    with os.fdopen(fd,'w') as handle: handle.write(text.replace('\\r\\n','\\n'))
print(json.dumps({'installer':str(root/'install.sh'),'status':'staged; root execution required after release'}))
`,files);
  console.log(JSON.stringify(result,null,2));
  process.exit(0);
}
const args=[...options,'-l','vd-backup','-i',key,'-o','IdentitiesOnly=yes','sethani-vps'];
const run=request=>spawnSync(ssh,[...args,request],{encoding:'utf8',windowsHide:true,timeout:30000,maxBuffer:1024*1024});
const response=run('manifest');
if(response.status!==0) throw new Error('Restricted identity is not ready; previous backup configuration remains unchanged');
const manifest=JSON.parse(response.stdout);
if(!/^vampiredatabase-prod-\d{8}-\d{6}-[A-Za-z0-9]{6}\.dump$/.test(manifest.name)||!Number.isSafeInteger(manifest.size)||manifest.size<5||!/^[a-f0-9]{64}$/.test(manifest.sha256)) throw new Error('Invalid restricted manifest');
for(const request of ['id','cat /etc/passwd','download ../private','manifest; id']) {
  if(run(request).status===0) throw new Error('Restricted identity accepted an unauthorized request');
}
const forward=spawnSync(ssh,[...options,'-l','vd-backup','-i',key,'-o','IdentitiesOnly=yes','-W','127.0.0.1:15432','sethani-vps'],{windowsHide:true,stdio:'ignore',timeout:15000});
if(forward.status===0||forward.error?.code==='ETIMEDOUT') throw new Error('Forwarding denial could not be verified');
const hash=createHash('sha256');let size=0;let header=Buffer.alloc(0);
const child=spawn(ssh,[...args,`download ${manifest.name}`],{windowsHide:true,stdio:['ignore','pipe','ignore']});
child.stdout.on('data',chunk=>{hash.update(chunk);size+=chunk.length;if(header.length<5)header=Buffer.concat([header,chunk.subarray(0,5-header.length)]);});
const timer=setTimeout(()=>child.kill(),120000);
try {await new Promise((resolve,reject)=>{child.on('error',reject);child.on('close',code=>code===0?resolve():reject(new Error('Restricted archive read failed')));});} finally {clearTimeout(timer);}
if(size!==manifest.size||hash.digest('hex')!==manifest.sha256||header.toString()!=='PGDMP') throw new Error('Restricted archive verification failed');
if(command==='activate') {
  const original=await fs.readFile(configFile,'utf8');const config=JSON.parse(original);
  const candidate=configFile+'.candidate';
  await fs.writeFile(candidate,JSON.stringify({...config,sshUser:'vd-backup',identityFile:key,restrictedIdentity:true},null,2)+'\n',{flag:'wx',mode:0o600});
  try {
    const result=spawnSync(process.execPath,[path.join(runtime,'offsite-backup.mjs'),'--config',candidate],{windowsHide:true,encoding:'utf8',timeout:180000});
    if(result.status!==0) throw new Error('Candidate backup run failed; previous identity retained');
    await fs.writeFile(path.join(runtime,'config.before-restricted-'+Date.now()+'.json'),original,{flag:'wx',mode:0o600});
    await fs.rename(candidate,configFile);
  } finally {await fs.rm(candidate,{force:true});}
}
console.log(`Restricted backup identity ${command==='activate'?'activated':'verified'}: checksum-matched archive, arbitrary requests and forwarding denied.`);
