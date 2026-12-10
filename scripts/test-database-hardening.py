"""Synthetic operator failure injection; no SSH, Docker or production access."""
import contextlib
import importlib.util
import io
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

spec=importlib.util.spec_from_file_location('hardening',Path(__file__).with_name('database-hardening-operator.py'))
operator=importlib.util.module_from_spec(spec)
spec.loader.exec_module(operator)


@unittest.skipIf(os.name=='nt','Linux operator; CI and Linux container run these tests')
class HardeningTest(unittest.TestCase):
    def exercise(self,fail=None):
        with tempfile.TemporaryDirectory(prefix='synthetic-hardening-') as tmp:
            root=Path(tmp)
            (root/'.vps-active').touch()
            (root/'secrets').mkdir()
            original=b'PROD_DB_PASSWORD=synthetic-fixture-only\n'
            (root/'.env').write_bytes(original)
            (root/'docker-compose.tunnel.yml').write_text('${PROD_DB_USER:-vampire}')
            backups=root/'backup-files'
            backups.mkdir()
            (backups/'vampiredatabase-prod-20261210-031500-abcdef.dump').write_bytes(b'PGDMP-synthetic-only')
            calls=[]
            retired=False
            restored=False
            injected=False
            def execute(args,input=None,**kwargs):
                nonlocal retired,restored,injected
                calls.append(args)
                text=input or ''
                output=''
                code=0
                if 'psql' in args:
                    if 'pg_restore' not in args and 'SELECT json_build_object' in text:
                        output=json.dumps(dict(login=True,superuser=True,createdb=True,createrole=True,replication=True,bypassrls=True))
                    elif 'SELECT rolsuper' in text: output='t'
                    elif 'SELECT count(*) FROM pg_roles' in text: output='1'
                    elif '-c' in args: output='37'
                    elif input=='SYNTHETIC_RUNTIME_SQL' or text.endswith('SYNTHETIC_RUNTIME_SQL'):
                        if fail=='runtime-sql' and not injected: code=1;injected=True
                    if 'ALTER ROLE vampire NOLOGIN;' in text: retired=True
                    if 'ALTER ROLE vampire LOGIN SUPERUSER' in text: retired=False;restored=True
                elif 'pg_dumpall' in args: output='-- synthetic recovery roles'
                elif 'pg_restore' in args and fail=='restore' and not injected: code=1;injected=True
                elif 'pg_isready' in args: pass
                elif 'config' in args:
                    output=json.dumps({'services':{'api':{'environment':{'DB_USERNAME':'wrong' if fail=='render' else 'vd_runtime'}},'backup':{'environment':{'DB_USER':'vd_runtime'},'volumes':[{'type':'bind','target':'/backups','source':str(backups)}]},'db':{'image':'synthetic-image'}}})
                elif 'up' in args and fail=='start' and not injected: code=1;injected=True
                elif '/opt/vampiredatabase/backup/run-backup.sh' in args and fail=='backup' and b'PROD_DB_USER=vd_runtime' in (root/'.env').read_bytes() and not injected: code=1;injected=True
                elif 'wget' in args and fail=='health-after-retirement' and retired: code=1
                return subprocess.CompletedProcess(args,code,stdout=output,stderr='synthetic failure' if code else '')
            def check_output(args,**kwargs):
                if 'inspect' in args: return json.dumps({'5432/tcp':[{'HostIp':'127.0.0.1','HostPort':'15432'}]})
                return execute(args,**kwargs).stdout
            output=io.StringIO()
            with patch.object(operator,'ROOT',root),patch.object(operator.subprocess,'run',side_effect=execute),patch.object(operator.subprocess,'check_output',side_effect=check_output),patch.object(operator.time,'sleep'),patch.object(operator.signal,'signal'),contextlib.redirect_stdout(output):
                if fail:
                    with self.assertRaises(RuntimeError): operator.main({'action':'migrate-runtime','runtimeSql':'SYNTHETIC_RUNTIME_SQL'})
                    self.assertEqual((root/'.env').read_bytes(),original)
                    self.assertTrue(restored)
                    self.assertFalse(retired)
                    self.assertEqual(len(list((root/'secrets').glob('*/rolled-back.txt'))),1)
                else:
                    operator.main({'action':'migrate-runtime','runtimeSql':'SYNTHETIC_RUNTIME_SQL'})
                    self.assertTrue(retired)
                    self.assertIn(b'PROD_DB_USER=vd_runtime',(root/'.env').read_bytes())
                    self.assertTrue(json.loads(output.getvalue())['restoreVerified'])
                    self.assertTrue(any('pg_restore' in c for c in calls))
                    self.assertTrue(any('rm' in c and any(str(x).startswith('vampire-hardening-check-') for x in c) for c in calls))
                self.assertNotIn('synthetic-fixture-only',output.getvalue())

    def test_success(self): self.exercise()

    def test_rollback_at_each_boundary(self):
        for stage in ['runtime-sql','render','start','backup','restore','health-after-retirement']:
            with self.subTest(stage=stage): self.exercise(stage)


if __name__=='__main__': unittest.main()
