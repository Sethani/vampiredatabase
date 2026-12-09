import fs from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import {SnapshotRunner,hash,privateDirectory,writePrivate} from './snapshot-lib.mjs';

const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const command=process.argv[2];
const options={};
for(let i=3;i<process.argv.length;i++) {
  const arg=process.argv[i];
  if(arg==='--pending'){options.pending=true;continue}
  if(arg==='--from-baseline'){options.fromBaseline=true;continue}
  if(!['--backup','--metadata','--assets','--revision','--account','--spec'].includes(arg)||!process.argv[i+1])throw new Error('Unknown or incomplete snapshot option');
  options[arg.slice(2)]=process.argv[++i];
}
if(!['up','refresh','down','status','test','inspect','logs','capture-assets'].includes(command))throw new Error('Use snapshot up|refresh|down|status|test|inspect|logs|capture-assets');
const runner=new SnapshotRunner(root);
function show(state) {
  console.log(`Private snapshot: ${state.baseURL}\nBackup: ${state.backup.createdAt}\nCode: ${state.codeRevision}${state.workingTree?' (working-tree copy)':''}\nAccounts: ${path.join(state.directory,'accounts.json')}\nPrivate state: ${runner.activeFile}`);
}
async function captureAssets() {
  if(process.env.CI)throw new Error('Live asset capture is forbidden in CI');
  runner.stage='explicit read-only asset capture';
  const source=`import pathlib,json,hashlib,base64,subprocess,datetime
root=pathlib.Path('/opt/stacks/vampire-database/data/badges')
files=[]
for p in sorted(root.iterdir()):
 if p.is_symlink() or not p.is_file(): raise RuntimeError('Expected regular badge files')
 data=p.read_bytes()
 if len(data)>4*1024*1024: raise RuntimeError('Badge size exceeds capture limit')
 files.append(dict(name=p.name,size=len(data),sha256=hashlib.sha256(data).hexdigest(),data=base64.b64encode(data).decode()))
print(json.dumps(dict(capturedAt=datetime.datetime.now(datetime.timezone.utc).isoformat(),sourceRevision=subprocess.check_output(['git','-C','/opt/stacks/vampire-database','rev-parse','HEAD'],text=True).strip(),files=files)))`;
  const ssh=process.platform==='win32'?path.join(process.env.SystemRoot,'System32/OpenSSH/ssh.exe'):'ssh';
  const result=JSON.parse(runner.run(ssh,['-o','BatchMode=yes','-o','StrictHostKeyChecking=yes','-o','ConnectTimeout=15','-o','HostName=100.70.15.54','-o','HostKeyAlias=77.216.225.185','sethani-vps','python3 -'],{input:source}));
  const cache=path.join(runner.storage,'assets-'+new Date().toISOString().replaceAll(/[^0-9]/g,''));privateDirectory(cache);
  for(const file of result.files) {
    if(path.basename(file.name)!==file.name||!/^[a-zA-Z0-9][a-zA-Z0-9_. -]*\.(webp|png|jpe?g|gif|svg)$/i.test(file.name))throw new Error('Unsafe captured asset name');
    const data=Buffer.from(file.data,'base64');if(data.length!==file.size||hash(data)!==file.sha256)throw new Error('Captured asset checksum mismatch');
    writePrivate(path.join(cache,file.name),data);delete file.data;
  }
  writePrivate(path.join(cache,'manifest.json'),result);writePrivate(path.join(runner.storage,'assets.json'),{directory:cache});
  console.log(`Captured ${result.files.length} badge files read-only. Private assets: ${cache}`);
}
try {
  if(process.env.CI)throw new Error('The live snapshot CLI is not a CI entry point; use the synthetic harness');
  await runner.locked(async()=>{
    if(command==='capture-assets'){await captureAssets();return}
    runner.localDocker();
    if(command==='up'||command==='refresh') {
      if(command==='up'&&fs.existsSync(runner.activeFile)) {
        if(Object.keys(options).length)throw new Error('Snapshot already exists; use refresh for different inputs');
        const state=runner.read();runner.validate(state);
        if(runner.sql(runner.container(state,'db'),'SELECT project FROM snapshot_runtime.identity;')!==state.project)throw new Error('Snapshot database identity mismatch');
        show(state);return;
      }
      let previous=fs.existsSync(runner.activeFile)?runner.read():null;
      const backup=options.backup??previous?.sourceBackup??path.join(process.env.OneDrive??path.join(process.env.USERPROFILE??process.env.HOME,'OneDrive'),'Backups/VampireDatabase/latest.dump');
      const metadata=options.metadata??(options.backup?path.join(path.dirname(backup),path.basename(backup,'.dump')+'.json'):previous?.sourceMetadata??path.join(path.dirname(backup),'latest.json'));
      const cached=fs.existsSync(path.join(runner.storage,'assets.json'))?JSON.parse(fs.readFileSync(path.join(runner.storage,'assets.json'),'utf8')).directory:null;
      const assets=options.assets??(options.fromBaseline?previous?.sourceAssets:cached??previous?.sourceAssets);
      const captured=assets?JSON.parse(fs.readFileSync(path.join(assets,'manifest.json'),'utf8')):null;
      if(options.fromBaseline){
        if(!previous||options.backup||options.metadata)throw new Error('Saved-baseline refresh requires an existing snapshot and no new backup options');
        show(await runner.prepare({backup:path.join(previous.directory,'sanitized.dump'),metadata:path.join(previous.directory,'sanitized.json'),assets,revision:options.revision??previous.codeRevision,baselineOf:previous}));
      }else show(await runner.prepare({backup,metadata,assets,revision:options.revision??captured?.sourceRevision??'origin/production'}));
      return;
    }
    if(command==='down') {
      const files=options.pending?[runner.pendingFile]:[runner.pendingFile,runner.activeFile,path.join(runner.storage,'retired.json')];
      for(const file of files)if(fs.existsSync(file)){runner.remove(runner.read(file));fs.unlinkSync(file)}
      console.log('Owned snapshot environment removed. Source backups/assets and other environments were preserved.');return;
    }
    if(!fs.existsSync(runner.activeFile)) {if(command==='status'){console.log('No snapshot environment exists.');return}throw new Error('Start snapshot:up first')}
    const state=runner.read();runner.validate(state);
    if(command==='status'){console.log(runner.compose(state,['ps']));show(state);return}
    if(command==='logs'){const file=path.join(state.directory,'application.log');writePrivate(file,runner.compose(state,['logs','--no-color','--tail','200']));console.log('Private application logs: '+file);return}
    const childEnv={VAMPIRE_SNAPSHOT_STATE:runner.activeFile,...(options.account?{VAMPIRE_SNAPSHOT_ACCOUNT:options.account}:{})};
    if(command==='test') {
      runner.stage='private snapshot browser checks';
      const args=[path.join(root,'node_modules/@playwright/test/cli.js'),'test','--config',path.join(root,'playwright.snapshot.config.js')];
      if(options.spec){
        const directory=path.join(root,'snapshot-browser');
        const file=path.resolve(directory,options.spec);
        if(options.spec.startsWith('-')||!file.startsWith(directory+path.sep)||!/[.]spec[.][cm]?[jt]s$/.test(file)||fs.realpathSync(file)!==file)throw new Error('Choose a regular spec file inside snapshot-browser');
        args.push(file);
      }
      runner.run(process.execPath,args,{env:childEnv});console.log('Snapshot browser checks passed. Private results: '+path.join(state.directory,'results'));return;
    }
    if(command==='inspect') {
      runner.stage='interactive snapshot inspection';
      runner.run(process.execPath,[path.join(root,'scripts/snapshot-inspect.mjs')],{env:childEnv});
    }
  });
} catch(error){console.error(error.message);process.exitCode=1}
