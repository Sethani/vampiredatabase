import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import {execFileSync} from 'node:child_process';
import test from 'node:test';
import {SnapshotRunner, hash} from './snapshot-lib.mjs';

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
      assert(!fs.existsSync(path.join(state.directory,'code/frontend/badges')));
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
