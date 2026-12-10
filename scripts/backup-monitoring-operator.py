"""Explicit VPS monitoring toggle. No SQL, SSH infrastructure or account changes."""
import fcntl
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time

ROOT=Path('/opt/stacks/vampire-database')
BACKUP='vampiredatabase-prod-backup-1'


def main(payload):
    action=payload['action']
    if action not in ['status','activate','disable']: raise RuntimeError('Invalid monitoring action')
    marker=ROOT/'.backup-monitoring-active'
    directory=ROOT/'secrets/monitoring'
    secret=directory/'vps.url'
    if not (ROOT/'.vps-active').is_file(): raise RuntimeError('Expected managed VPS')
    def run(args):
        r=subprocess.run(args,cwd=ROOT,text=True,capture_output=True,timeout=180)
        if r.returncode: raise RuntimeError('Monitoring operator command failed')
        return r.stdout.strip()
    compose=lambda *args:run(['sh',str(ROOT/'scripts/compose-vps.sh'),*args])
    def safe_path(file):
        if file.is_symlink(): raise RuntimeError('Unexpected monitoring symlink')
    def write(file,data):
        safe_path(file)
        temp=file.with_name(file.name+'.tmp')
        fd=os.open(temp,os.O_WRONLY|os.O_CREAT|os.O_TRUNC|os.O_NOFOLLOW,0o600)
        with os.fdopen(fd,'wb') as handle:
            handle.write(data);handle.flush();os.fsync(handle.fileno())
        os.replace(temp,file)
    def ready():
        state=run(['docker','inspect',BACKUP,'--format','{{.State.Running}}'])
        if state!='true': raise RuntimeError('Backup service did not start')
    with (ROOT/'.deploy.lock').open('a') as lock:
        fcntl.flock(lock,fcntl.LOCK_EX)
        for file in [ROOT/'secrets',directory,marker,secret]: safe_path(file)
        if action=='status':
            print(json.dumps({'active':marker.is_file(),'secretPresent':secret.is_file()}));return
        if '.backup-monitoring-active' not in (ROOT/'scripts/compose-vps.sh').read_text() or not (ROOT/'docker-compose.monitoring.yml').is_file():
            raise RuntimeError('Release monitoring support before activation')
        run(['docker','exec',BACKUP,'test','-x','/opt/vampiredatabase/backup/send-heartbeat.sh'])
        cron=run(['docker','exec',BACKUP,'printenv','BACKUP_CRON'])
        timezone=run(['docker','exec',BACKUP,'date','+%Z'])
        if cron!='15 3 * * *' or timezone!='UTC': raise RuntimeError('Schedule differs from approved provider check')
        old_marker=marker.is_file()
        old_secret=secret.read_bytes() if secret.is_file() else None
        before=json.loads(compose('config','--format','json'))
        directory.mkdir(mode=0o700,parents=True,exist_ok=True)
        os.chmod(directory,0o700)
        try:
            if action=='activate':
                url=payload['url']
                if not re.fullmatch(r'https://hc-ping\.com/[a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12}',url): raise RuntimeError('Invalid private monitoring URL')
                write(secret,(url+'\n').encode())
                write(marker,b'Enabled by reviewed operator\n')
            else: marker.unlink(missing_ok=True)
            after=json.loads(compose('config','--format','json'))
            for name in before['services']:
                if name!='backup' and before['services'][name]!=after['services'][name]: raise RuntimeError('Unexpected service change')
            if before.get('volumes')!=after.get('volumes') or before.get('networks')!=after.get('networks'): raise RuntimeError('Unexpected infrastructure change')
            # Only the monitoring environment pointer and secret mount may vary.
            def without_monitoring(service):
                copy=json.loads(json.dumps(service))
                copy.get('environment',{}).pop('BACKUP_HEARTBEAT_URL_FILE',None)
                remaining=[s for s in copy.pop('secrets',[]) if s['source']!='vps-backup-heartbeat']
                if remaining: copy['secrets']=remaining
                return copy
            if without_monitoring(before['services']['backup'])!=without_monitoring(after['services']['backup']): raise RuntimeError('Unexpected backup service change')
            if action=='activate' and after['services']['backup']['environment'].get('BACKUP_HEARTBEAT_URL_FILE')!='/run/secrets/vps-backup-heartbeat': raise RuntimeError('Missing monitoring overlay')
            compose('up','-d','--no-build','--no-deps','--force-recreate','backup')
            ready()
            cron_text=run(['docker','exec',BACKUP,'cat','/var/spool/cron/crontabs/root'])
            if 'run-backup.sh --scheduled' not in cron_text: raise RuntimeError('Scheduled-origin flag missing')
            receipt={'active':action=='activate','schedule':cron,'timezone':timezone,'firstScheduledHeartbeat':'pending' if action=='activate' else 'disabled','updatedAt':time.strftime('%Y-%m-%dT%H:%M:%SZ',time.gmtime())}
            write(directory/'receipt.json',json.dumps(receipt).encode())
            print(json.dumps(receipt))
        except Exception:
            if old_secret is None: secret.unlink(missing_ok=True)
            else: write(secret,old_secret)
            if old_marker: write(marker,b'Enabled by reviewed operator\n')
            else: marker.unlink(missing_ok=True)
            compose('up','-d','--no-build','--no-deps','--force-recreate','backup')
            ready()
            raise


if __name__=='__main__':
    try: main(PAYLOAD)
    except Exception:
        print('Monitoring operation failed; inspect private runtime state. No secrets printed.',file=sys.stderr)
        sys.exit(1)
