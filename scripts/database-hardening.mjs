import fs from 'node:fs/promises';
import path from 'node:path';
import { newCredential } from './database-passwords.mjs';
import { privateDirectory, remote, verifyAdmin } from './maintenance-ssh.mjs';

const command=process.argv[2];
if(!['inventory','prepare-admin','verify-admin','migrate-runtime'].includes(command)) throw new Error('Use inventory, prepare-admin, verify-admin, or migrate-runtime --confirm-admin-saved');
if(process.env.CI) throw new Error('Live operator commands are prohibited in CI');
const directory=path.join(process.env.LOCALAPPDATA??path.join(process.env.HOME,'.local/share'),'VampireDatabaseAccess');
const file=path.join(directory,'vd_emergency_admin.json');
const source=await fs.readFile(new URL('./database-hardening-operator.py',import.meta.url),'utf8');
if(command==='inventory'){console.log(JSON.stringify(remote(source,{action:'inventory'}),null,2));process.exit(0);}
await privateDirectory(directory);
let account;
try {account=JSON.parse(await fs.readFile(file,'utf8'));} catch(e) {
  if(e.code!=='ENOENT'||command!=='prepare-admin') throw new Error('Existing private emergency credential is required');
  const credential=newCredential('vd_emergency_admin');
  account={...credential,database:'vampiredatabase',connection:'Use your existing SSH-over-Tailscale tunnel and its local port.'};
  await fs.writeFile(file,JSON.stringify(account,null,2)+'\n',{flag:'wx',mode:0o600});
}
if(account.username!=='vd_emergency_admin') throw new Error('Unexpected emergency identity');
if(command==='prepare-admin') {
  remote(source,{action:'prepare-admin',verifier:account.verifier});
  await verifyAdmin(account);
  console.log(`Emergency administrator created and password authentication verified. Save this private credential in your password manager: ${file}`);
} else if(command==='verify-admin') {
  await verifyAdmin(account); console.log('Emergency login and application-table access verified in vampiredatabase; incorrect password rejected.');
} else {
  if(!process.argv.includes('--confirm-admin-saved')) throw new Error('Owner confirmation of password-manager storage and login is required before demotion');
  await verifyAdmin(account);
  console.log(JSON.stringify(remote(source,{action:command,runtimeSql:await fs.readFile(new URL('./database-runtime.sql',import.meta.url),'utf8')}),null,2));
}
