"""Operator-only local snapshot. All secret contents go to files, never stdout."""
import argparse
import gzip
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tarfile

p=argparse.ArgumentParser()
p.add_argument('--output',required=True)
p.add_argument('--images',action='store_true')
p.add_argument('--source-root',default='C:/Users/Laptop/OneDrive/code/vampiredatabase')
p.add_argument('--jwt-directory',default=str(Path.home()/'AppData'/'Local'/'VampireDatabase'/'production-jwt'))
a=p.parse_args()
root=Path(a.source_root)
out=Path(a.output).resolve();out.mkdir(parents=True,exist_ok=True)
def save_command(args,path):
    with open(path,'wb') as stream: subprocess.run(args,stdout=stream,check=True)
save_command(['docker','exec','vampiredatabase-prod-db-1','pg_dump','-U','vampire','-d','vampiredatabase','-Fc'],out/'database.dump')
save_command(['docker','exec','vampiredatabase-prod-db-1','pg_dumpall','-U','vampire','--globals-only'],out/'globals.sql')
subprocess.run(['python','scripts/db-fingerprint.py','--container','vampiredatabase-prod-db-1','--output',str(out/'database-manifest.json')],check=True)
shutil.copy2(root/'.env',out/'windows.env')
with tarfile.open(out/'badges.tar.gz','w:gz') as archive: archive.add(root/'frontend'/'badges',arcname='badges')
with tarfile.open(out/'frontend.tar.gz','w:gz') as archive: archive.add(root/'frontend',arcname='frontend')
with open(out/'source.tar','wb') as stream:subprocess.run(['git','-C',str(root),'archive','--format=tar','HEAD'],stdout=stream,check=True)
shutil.copytree(root/'backups',out/'existing-backups',dirs_exist_ok=True)
keydir=Path(a.jwt_directory)
shutil.copytree(keydir,out/'jwt',dirs_exist_ok=True)
lines=(root/'.env').read_text(encoding='utf-8-sig').splitlines()
remove=('JWT_KEY_DIRECTORY=','BADGE_DATA_PATH=','BACKUP_DATA_PATH=','BACKUP_CRON=','BACKUP_RETENTION_COUNT=','PUBLIC_HOSTNAME=','BACKUP_UID=','BACKUP_GID=')
lines=[line for line in lines if not line.startswith(remove)]
lines += ['JWT_KEY_DIRECTORY=./secrets/jwt','BADGE_DATA_PATH=./data/badges','BACKUP_DATA_PATH=/opt/backups/vampire-database','BACKUP_CRON="15 3 * * *"','BACKUP_RETENTION_COUNT=14','BACKUP_UID=1001','BACKUP_GID=1001','PUBLIC_HOSTNAME=tantalum.sethani.nl']
(out/'vps.env').write_text(chr(10).join(lines)+chr(10),encoding='utf-8')
if a.images:
    process=subprocess.Popen(['docker','image','save','vampiredatabase-prod-api','vampiredatabase-prod-backup'],stdout=subprocess.PIPE)
    with gzip.open(out/'runtime-images.tar.gz','wb',compresslevel=3) as stream:shutil.copyfileobj(process.stdout,stream)
    if process.wait()!=0:raise RuntimeError('Image archive failed')
if (root/'temp').exists():
    with tarfile.open(out/'legacy-local-files.tar.gz','w:gz') as archive:archive.add(root/'temp',arcname='temp')
containers=json.loads(subprocess.check_output(['docker','inspect','vampiredatabase-prod-web-1','vampiredatabase-prod-api-1','vampiredatabase-prod-db-1','vampiredatabase-prod-backup-1','vampiredatabase-prod-cloudflared-1'],text=True))
inventory={'revision':subprocess.check_output(['git','-C',str(root),'rev-parse','HEAD'],text=True).strip(),'containers':[{'name':c['Name'],'image_id':c['Image'],'mounts':c['Mounts'],'networks':list(c['NetworkSettings']['Networks'])} for c in containers]}
(out/'inventory.json').write_text(json.dumps(inventory,indent=2)+chr(10))
checks={}
for path in out.rglob('*'):
    if path.is_file() and path.name!='SHA256SUMS.json':
        digest=hashlib.sha256()
        with path.open('rb') as stream:
            for block in iter(lambda:stream.read(1024*1024),b''):digest.update(block)
        checks[path.relative_to(out).as_posix()]=digest.hexdigest()
(out/'SHA256SUMS.json').write_text(json.dumps(checks,indent=2,sort_keys=True)+chr(10))
print('Complete snapshot saved; %d file checksums recorded. No secret values printed.'%len(checks))
