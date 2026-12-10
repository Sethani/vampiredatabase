"""Owner-operated hardening, never a migration or CI live action."""
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import signal
import subprocess
import sys
import time

ROOT = Path('/opt/stacks/vampire-database')
DB = 'vampiredatabase-prod-db-1'
ADMIN = 'vd_emergency_admin'


def main(payload):
    signal.signal(signal.SIGHUP,signal.SIG_IGN)
    operator_user=ADMIN
    def run(args,input=None,env=None):
        r=subprocess.run(args,input=input,text=True,capture_output=True,timeout=180,cwd=ROOT,env=env)
        if r.returncode:
            raise RuntimeError('Database hardening command failed')
        return r.stdout.strip()

    def sql(statement, user=None):
        prefix = "SET ROLE NONE; SET log_statement='none'; SET log_min_error_statement='panic'; SET log_parameter_max_length=0; SET log_parameter_max_length_on_error=0; "
        r = subprocess.run(['docker','exec','-i',DB,'psql','-X','-qAt','-v','ON_ERROR_STOP=1','-U',user or operator_user,'-d','vampiredatabase'],input=prefix+statement,text=True,capture_output=True,timeout=60)
        if r.returncode:
            raise RuntimeError('Database hardening SQL failed')
        return r.stdout.strip()

    if not (ROOT/'.vps-active').is_file():
        raise RuntimeError('Expected managed active VPS')
    with (ROOT/'.deploy.lock').open('a') as lock:
        fcntl.flock(lock,fcntl.LOCK_EX)
        binding=subprocess.check_output(['docker','inspect',DB,'--format','{{json .HostConfig.PortBindings}}'],text=True)
        if json.loads(binding) != {'5432/tcp':[{'HostIp':'127.0.0.1','HostPort':'15432'}]}:
            raise RuntimeError('Unexpected database binding')
        probe=subprocess.run(['docker','exec',DB,'psql','-X','-qAt','-U',ADMIN,'-d','vampiredatabase','-c','SELECT 1;'],capture_output=True,timeout=15)
        if probe.returncode:
            operator_user='vampire'
        action=payload['action']
        if action=='inventory':
            result=json.loads(sql("SELECT json_build_object('catalogOwner',pg_get_userbyid((SELECT relowner FROM pg_class WHERE oid='pg_authid'::regclass)), 'loginRoles',(SELECT json_agg(json_build_object('name',rolname,'superuser',rolsuper)) FROM pg_roles WHERE rolcanlogin),'databases',(SELECT json_agg(json_build_object('name',datname,'owner',pg_get_userbyid(datdba))) FROM pg_database WHERE NOT datistemplate));"))
        elif action=='prepare-admin':
            verifier=payload['verifier']
            if not re.fullmatch(r'SCRAM-SHA-256\$4096:[A-Za-z0-9+/=]+\$[A-Za-z0-9+/=]+:[A-Za-z0-9+/=]+',verifier):
                raise RuntimeError('Invalid generated verifier')
            # A retry cannot reset an independently changed or unmanaged role.
            exists=sql("SELECT count(*) FROM pg_roles WHERE rolname='vd_emergency_admin';")=='1'
            if exists:
                if sql("SELECT coalesce(shobj_description(oid,'pg_authid'),'') FROM pg_roles WHERE rolname='vd_emergency_admin';")!='Vampire Database emergency administration':
                    raise RuntimeError('Unmanaged emergency role exists')
            else:
                sql("BEGIN; CREATE ROLE vd_emergency_admin LOGIN SUPERUSER NOINHERIT PASSWORD '"+verifier+"'; COMMENT ON ROLE vd_emergency_admin IS 'Vampire Database emergency administration'; ALTER ROLE vd_emergency_admin SET log_statement='none'; ALTER ROLE vd_emergency_admin SET log_min_error_statement='panic'; ALTER ROLE vd_emergency_admin SET log_parameter_max_length=0; ALTER ROLE vd_emergency_admin SET log_parameter_max_length_on_error=0; COMMIT;")
            result={'status':'administrator ready','applicationChanged':False}
        elif action=='migrate-runtime':
            # Requires the reviewed username selector to have reached the VPS.
            if '${PROD_DB_USER:-vampire}' not in (ROOT/'docker-compose.tunnel.yml').read_text():
                raise RuntimeError('Release the runtime username selector first')
            if sql("SELECT rolsuper FROM pg_roles WHERE rolname='vd_emergency_admin';",ADMIN)!='t':
                raise RuntimeError('Emergency administrator unavailable')
            capsule=ROOT/'secrets'/('runtime-hardening-'+secrets.token_hex(12))
            capsule.mkdir(mode=0o700)
            original=(ROOT/'.env').read_bytes()
            def save(name,data):
                fd=os.open(capsule/name,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600)
                with os.fdopen(fd,'wb') as handle: handle.write(data)
            save('original.env',original)
            save('original-roles.sql',run(['docker','exec',DB,'pg_dumpall','-U',ADMIN,'--roles-only']).encode())
            flags=json.loads(sql("SELECT json_build_object('login',rolcanlogin,'superuser',rolsuper,'createdb',rolcreatedb,'createrole',rolcreaterole,'replication',rolreplication,'bypassrls',rolbypassrls) FROM pg_roles WHERE rolname='vampire';",ADMIN))
            save('original-bootstrap-flags.json',json.dumps(flags).encode())
            compose=lambda *args:run(['sh',str(ROOT/'scripts/compose-vps.sh'),*args])
            def health():
                run(['docker','exec','vampiredatabase-prod-web-1','nginx','-t'])
                run(['docker','exec','vampiredatabase-prod-web-1','nginx','-s','reload'])
                for _ in range(90):
                    r=subprocess.run(['docker','exec','vampiredatabase-prod-web-1','wget','-q','-O','/dev/null','http://127.0.0.1/api/health'],capture_output=True,timeout=10)
                    if r.returncode==0: return
                    time.sleep(1)
                raise RuntimeError('Application readiness failed')
            def environment(data):
                tmp=ROOT/'.env.hardening.tmp'
                fd=os.open(tmp,os.O_CREAT|os.O_TRUNC|os.O_WRONLY|os.O_NOFOLLOW,0o600)
                with os.fdopen(fd,'wb') as handle:
                    handle.write(data);handle.flush();os.fsync(handle.fileno())
                os.replace(tmp,ROOT/'.env')
            def backup():
                compose('exec','-T','backup','/opt/vampiredatabase/backup/run-backup.sh')
            try:
                health();backup()
                sql(payload['runtimeSql'],ADMIN)
                text=original.decode()
                if len(re.findall(r'^PROD_DB_USER=',text,re.M))>1: raise RuntimeError('Duplicate runtime username')
                text=re.sub(r'^PROD_DB_USER=.*$','PROD_DB_USER=vd_runtime',text,flags=re.M) if re.search(r'^PROD_DB_USER=',text,re.M) else text.rstrip()+'\nPROD_DB_USER=vd_runtime\n'
                environment(text.encode())
                model=json.loads(compose('config','--format','json'))
                if model['services']['api']['environment']['DB_USERNAME']!='vd_runtime' or model['services']['backup']['environment']['DB_USER']!='vd_runtime':
                    raise RuntimeError('Runtime selector did not render safely')
                compose('up','-d','--no-build','--no-deps','--force-recreate','api','backup')
                health();backup()
                if sql("SELECT count(*) FROM pg_roles WHERE rolname='vd_runtime' AND NOT(rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls);",ADMIN)!='1':
                    raise RuntimeError('Runtime privileges mismatch')
                # Restore the newly generated archive in a disposable no-network
                # server before retiring the old bootstrap identity.
                backup_dir=Path(next(v['source'] for v in model['services']['backup']['volumes'] if v['target']=='/backups' and v['type']=='bind'))
                archives=[p for p in backup_dir.iterdir() if re.fullmatch(r'vampiredatabase-prod-\d{8}-\d{6}-[A-Za-z0-9]{6}\.dump',p.name) and not p.is_symlink() and p.is_file()]
                archive=max(archives,key=lambda p:(p.stat().st_mtime_ns,p.name))
                verifier='vampire-hardening-check-'+secrets.token_hex(6)
                env=os.environ.copy();env['POSTGRES_PASSWORD']=secrets.token_urlsafe(32)
                try:
                    run(['docker','run','-d','--name',verifier,'--network','none','--tmpfs','/var/lib/postgresql','--tmpfs','/tmp','-e','POSTGRES_USER=restore_admin','-e','POSTGRES_DB=restored','-e','POSTGRES_PASSWORD',model['services']['db']['image']],env=env)
                    for _ in range(60):
                        if subprocess.run(['docker','exec',verifier,'pg_isready','-U','restore_admin'],capture_output=True).returncode==0: break
                        time.sleep(1)
                    run(['docker','exec','-i',verifier,'psql','-X','-v','ON_ERROR_STOP=1','-U','restore_admin','-d','restored'],input='CREATE ROLE vd_app_admin NOLOGIN; CREATE ROLE vd_audit_owner NOLOGIN;')
                    with archive.open('rb') as handle:
                        restored=subprocess.run(['docker','exec','-i',verifier,'pg_restore','-U','restore_admin','-d','restored','--exit-on-error','--no-owner','--no-acl'],stdin=handle,capture_output=True,timeout=180)
                    if restored.returncode: raise RuntimeError('Non-superuser backup restore failed')
                    count=run(['docker','exec',verifier,'psql','-X','-qAt','-U','restore_admin','-d','restored','-c',"SELECT count(*) FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname IN ('public','vd_audit') AND c.relkind='r';"])
                    if int(count)<37: raise RuntimeError('Incomplete restored application schema')
                    # PostgreSQL requires its original bootstrap role (OID 10)
                    # to retain SUPERUSER. Retire authentication instead.
                    sql("ALTER ROLE vampire NOLOGIN;",ADMIN)
                    sql("SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE usename='vampire' AND pid<>pg_backend_pid();",ADMIN)
                    health()
                    with archive.open('rb') as handle: digest=hashlib.file_digest(handle,'sha256').hexdigest()
                    result={'status':'complete','runtime':'vd_runtime','bootstrapLogin':False,'runtimeSuperuser':False,'restoreVerified':True,'archiveSha256':digest,'recoveryDirectory':str(capsule)}
                    save('receipt.json',json.dumps(result).encode())
                finally:
                    subprocess.run(['docker','rm','-f',verifier],capture_output=True)
            except Exception:
                attributes=' '.join(('' if flags[key] else 'NO')+word for key,word in [('login','LOGIN'),('superuser','SUPERUSER'),('createdb','CREATEDB'),('createrole','CREATEROLE'),('replication','REPLICATION'),('bypassrls','BYPASSRLS')])
                sql('ALTER ROLE vampire '+attributes+';',ADMIN)
                environment(original)
                compose('up','-d','--no-build','--no-deps','--force-recreate','api','backup')
                health()
                save('rolled-back.txt',b'Original matching identity/configuration restored.\n')
                raise
        else:
            raise RuntimeError('Unknown action')
        print(json.dumps(result))


if __name__=='__main__':
    try:
        main(PAYLOAD)
    except Exception:
        print('Database hardening stopped safely',file=sys.stderr)
        sys.exit(1)
