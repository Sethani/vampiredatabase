import assert from 'node:assert/strict';
import test from 'node:test';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {createHash} from 'node:crypto';
import {spawnSync} from 'node:child_process';
import {fileURLToPath} from 'node:url';

test('real laptop CLI preserves exit codes and only pings qualified copies',{skip:process.platform==='win32'},async()=>{
  const directory=await fs.mkdtemp(path.join(os.tmpdir(),'synthetic-offsite-cli-'));
  const url='https://hc-ping.com/00000000-0000-0000-0000-000000000001';
  try {
    const data=Buffer.from('PGDMP-synthetic-only'),source=path.join(directory,'archive');await fs.writeFile(source,data);
    const urlFile=path.join(directory,'ping.url');await fs.writeFile(urlFile,url);
    const ssh=path.join(directory,'fake-ssh');
    await fs.writeFile(ssh,"#!/usr/bin/env node\nconst fs=require('node:fs');const request=process.argv.at(-1);if(request==='manifest'){process.stdout.write(fs.readFileSync(process.env.SYNTHETIC_MANIFEST));}else if(request.startsWith('download ')){fs.appendFileSync(process.env.SYNTHETIC_DOWNLOADS,'download\\n');process.stdout.write(fs.readFileSync(process.env.SYNTHETIC_SOURCE));}else{process.exit(1);}\n",{mode:0o700});
    const preload=path.join(directory,'fake-http.mjs');
    await fs.writeFile(preload,"import https from 'node:https';import fs from 'node:fs';import{EventEmitter}from'node:events';https.request=(_url,options,callback)=>{if(options.method!=='POST'||options.headers['Content-Length']!=='0')throw new Error('bad synthetic request');fs.appendFileSync(process.env.SYNTHETIC_PINGS,'ping\\n');const r=new EventEmitter();r.end=()=>queueMicrotask(()=>callback({statusCode:Number(process.env.SYNTHETIC_HTTP_STATUS),destroy(){}}));r.destroy=()=>{};return r;};");
    for(const scenario of [{name:'fresh',age:1000,http:200,exit:0,pings:2,monitor:'delivered'},{name:'provider-down',age:1000,http:500,exit:0,pings:2,monitor:'failed'},{name:'stale',age:37*3600000,http:200,exit:2,pings:0,monitor:'ineligible'},{name:'corrupt',age:1000,http:200,exit:1,pings:0}]) {
      const root=path.join(directory,scenario.name);await fs.mkdir(root);
      const manifestFile=path.join(root,'manifest.json'),pings=path.join(root,'pings'),downloads=path.join(root,'downloads');
      const manifest={name:'vampiredatabase-prod-20261210-031500-abcdef.dump',size:data.length,sha256:scenario.name==='corrupt'?'f'.repeat(64):createHash('sha256').update(data).digest('hex'),createdAt:new Date(Date.now()-scenario.age).toISOString()};
      await fs.writeFile(manifestFile,JSON.stringify(manifest));
      const configFile=path.join(root,'config.json'),stateDirectory=path.join(root,'state');
      await fs.writeFile(configFile,JSON.stringify({destination:path.join(root,'copy'),stateDirectory,sshExecutable:ssh,sshAlias:'synthetic',tailscaleAddress:'100.70.15.54',hostKeyAlias:'synthetic',restrictedIdentity:true,heartbeatUrlFile:urlFile}));
      for(let n=0;n<2;n++) {
        const result=spawnSync(process.execPath,['--import',preload,fileURLToPath(new URL('./offsite-backup.mjs',import.meta.url)),'--config',configFile],{encoding:'utf8',timeout:15000,env:{...process.env,SYNTHETIC_MANIFEST:manifestFile,SYNTHETIC_SOURCE:source,SYNTHETIC_PINGS:pings,SYNTHETIC_DOWNLOADS:downloads,SYNTHETIC_HTTP_STATUS:String(scenario.http)}});
        assert.equal(result.status,scenario.exit,`${scenario.name}: ${result.stderr}`);
        assert(!`${result.stdout}${result.stderr}`.includes(url));
      }
      const count=async file=>{try{return (await fs.readFile(file,'utf8')).trim().split('\n').filter(Boolean).length;}catch(e){if(e.code==='ENOENT')return 0;throw e;}};
      assert.equal(await count(pings),scenario.pings,scenario.name);
      assert.equal(await count(downloads),scenario.name==='corrupt'?2:1,scenario.name);
      if(scenario.monitor) assert.equal(JSON.parse(await fs.readFile(path.join(stateDirectory,'heartbeat.json'),'utf8')).status,scenario.monitor);
    }
  } finally {await fs.rm(directory,{recursive:true,force:true});}
});
