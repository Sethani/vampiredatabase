import assert from 'node:assert/strict';
import test from 'node:test';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {spawnSync} from 'node:child_process';
import {fileURLToPath} from 'node:url';

test('Windows hidden launcher preserves native exit codes and stderr without throwing',{skip:process.platform!=='win32'},async()=>{
  const directory=await fs.mkdtemp(path.join(os.tmpdir(),'synthetic-backup-launcher-'));
  try {
    const entry=path.join(directory,'offsite-backup.mjs'),config=path.join(directory,'config.json'),log=path.join(directory,'log.txt');
    const launcher=path.join(directory,'run-backup.ps1');
    await fs.copyFile(fileURLToPath(new URL('./run-offsite-backup.ps1',import.meta.url)),launcher);
    await fs.writeFile(entry,"import fs from 'node:fs';console.log('synthetic stdout');console.error('synthetic stderr');process.exit(JSON.parse(fs.readFileSync(process.argv[3])).code);");
    for(const code of [0,1,2]) {
      await fs.writeFile(config,JSON.stringify({code}));
      const r=spawnSync(path.join(process.env.SystemRoot,'System32/WindowsPowerShell/v1.0/powershell.exe'),['-NoProfile','-NonInteractive','-ExecutionPolicy','Bypass','-File',launcher,'-NodeExecutable',process.execPath,'-ConfigPath',config,'-LogPath',log],{windowsHide:true,encoding:'utf8'});
      assert.equal(r.status,code,r.stderr);
      assert.equal(r.stdout,'');
      const output=await fs.readFile(log,'utf8');
      assert(output.includes('synthetic stdout')&&output.includes('synthetic stderr'));
    }
  } finally {await fs.rm(directory,{recursive:true,force:true});}
});
