import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import {execFileSync} from 'node:child_process';
import test from 'node:test';
import {fileURLToPath} from 'node:url';
import {randomUUID} from 'node:crypto';
import {SnapshotRunner, hash} from './snapshot-lib.mjs';

test('external badges survive checkout directory replacement and web recreation', () => {
  const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
  const prefix=`vampire-badge-test-${randomUUID()}`;
  const source=`${prefix}-source`, assets=`${prefix}-assets`, web=`${prefix}-web`;
  const png=Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jRZkAAAAASUVORK5CYII=','base64');
  const docker=(...args)=>execFileSync('docker',args,{stdio:'pipe',timeout:60000});
  const helper=(script)=>docker('run','--rm','--network','none',
    '--mount',`type=volume,source=${source},target=/source`,
    '--mount',`type=volume,source=${assets},target=/assets`,
    '--entrypoint','sh','nginx:1.31-alpine','-c',script);
  const start=()=>docker('run','-d','--name',web,'--network','none','--add-host','api:127.0.0.1',
    '--mount',`type=volume,source=${source},target=/usr/share/nginx/html,readonly`,
    '--mount',`type=volume,source=${assets},target=/var/lib/vampiredatabase/badges,readonly`,
    '--mount',`type=bind,source=${path.join(root,'docker/nginx/tunnel.conf')},target=/etc/nginx/conf.d/default.conf,readonly`,
    'nginx:1.31-alpine');
  const fetch=(name)=>docker('exec',web,'wget','-q','-O','-',`http://127.0.0.1/badges/${name}`);
  const ready=()=>{
    for(let i=0;i<30;i++) {
      try { assert.deepEqual(fetch('fixture.png'),png); return; } catch(error) {
        if(i===29) throw error;
        Atomics.wait(new Int32Array(new SharedArrayBuffer(4)),0,0,100);
      }
    }
  };
  try {
    docker('volume','create',source); docker('volume','create',assets);
    helper(`mkdir -p /source/badges; touch /source/badges/.gitkeep; printf '<html>SPA fallback</html>' >/source/index.html; printf '%s' '${png.toString('base64')}' | base64 -d >/assets/fixture.png`);
    start(); ready();
    // Git can remove/recreate an emptied directory in the source bind. A nested mount
    // disappears from Nginx's namespace; the independent asset mount must remain visible.
    helper('rm /source/badges/.gitkeep; rmdir /source/badges; mkdir /source/badges; touch /source/badges/.gitkeep');
    assert.deepEqual(fetch('fixture.png'),png);
    assert.throws(()=>docker('exec',web,'wget','-S','-O','-',
      'http://127.0.0.1/badges/missing.png'),error=>error.status!==0&&String(error.stderr).includes('404'));
    assert.throws(()=>docker('exec',web,'sh','-c',
      'touch /var/lib/vampiredatabase/badges/web-must-not-write.png'));
    docker('rm','-f',web); start(); ready();
    assert.deepEqual(fetch('fixture.png'),png);
  } finally {
    try { docker('rm','-f',web); } catch { /* Startup may have failed. */ }
    for(const volume of [source,assets]) {
      try { docker('volume','rm',volume); } catch { /* Surface the original assertion. */ }
    }
  }
});

test('snapshot code excludes historical and local private badges; explicit assets remain private', () => {
  const temporary = fs.mkdtempSync(path.join(os.tmpdir(), 'synthetic-badge-boundary-'));
  try {
    const root = path.join(temporary, 'repo'); fs.mkdirSync(root);
    const git = (...args) => execFileSync('git', args, {cwd:root, encoding:'utf8'}).trim();
    git('init','-q'); git('config','user.name','Synthetic Test'); git('config','user.email','synthetic@example.invalid');
    fs.mkdirSync(path.join(root,'frontend/badges'),{recursive:true});
    fs.writeFileSync(path.join(root,'frontend/index.html'),'<p>Synthetic fixture</p>');
    fs.writeFileSync(path.join(root,'frontend/badges/private.svg'),'<svg>synthetic private fixture</svg>');
    git('add','.'); git('commit','-qm','synthetic historical fixture');
    const runner = Object.create(SnapshotRunner.prototype); runner.root=root;
    runner.run=(command,args) => execFileSync(command,args,{cwd:root,encoding:'utf8'}).trim();
    for (const revision of ['working-tree','HEAD']) {
      const state={directory:path.join(temporary,revision)}; fs.mkdirSync(state.directory);
      runner.makeCode(state,revision);
      assert(fs.existsSync(path.join(state.directory,'code/frontend/index.html')));
      assert.deepEqual(fs.readdirSync(path.join(state.directory,'code/frontend/badges')),[]);
      runner.seedAssets(state,null);
      assert.deepEqual(fs.readdirSync(path.join(state.directory,'seed-badges')),[]);
      assert.equal(state.assets.externalOnly,true);
    }
    const assets=path.join(temporary,'explicit-private-assets'); fs.mkdirSync(assets);
    const data=Buffer.from('<svg>synthetic external badge</svg>');
    fs.writeFileSync(path.join(assets,'fixture.svg'),data);
    fs.writeFileSync(path.join(assets,'manifest.json'),JSON.stringify({capturedAt:'synthetic',sourceRevision:git('rev-parse','HEAD'),files:[{name:'fixture.svg',sha256:hash(data)}]}));
    const state={directory:path.join(temporary,'explicit')};fs.mkdirSync(state.directory);
    runner.seedAssets(state,assets);
    assert.deepEqual(fs.readFileSync(path.join(state.directory,'seed-badges/fixture.svg')),data);
    fs.writeFileSync(path.join(assets,'fixture.svg'),'changed');
    const bad={directory:path.join(temporary,'tampered')};fs.mkdirSync(bad.directory);
    assert.throws(()=>runner.seedAssets(bad,assets),/checksum mismatch/);
  } finally { fs.rmSync(temporary,{recursive:true,force:true}); }
});
