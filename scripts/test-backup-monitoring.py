"""Synthetic activation/rollback checks. Never invokes Docker, SSH or HTTP."""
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

spec=importlib.util.spec_from_file_location('monitoring',Path(__file__).with_name('backup-monitoring-operator.py'))
operator=importlib.util.module_from_spec(spec);spec.loader.exec_module(operator)
URL='https://hc-ping.com/00000000-0000-0000-0000-000000000001'


@unittest.skipIf(os.name=='nt','Linux VPS operator')
class MonitoringTest(unittest.TestCase):
    def exercise(self,action='activate',fail=None,already_active=False):
        with tempfile.TemporaryDirectory(prefix='synthetic-monitoring-toggle-') as tmp:
            root=Path(tmp);(root/'.vps-active').touch();(root/'scripts').mkdir();(root/'secrets/monitoring').mkdir(parents=True)
            (root/'scripts/compose-vps.sh').write_text('.backup-monitoring-active')
            (root/'docker-compose.monitoring.yml').touch()
            marker=root/'.backup-monitoring-active';secret=root/'secrets/monitoring/vps.url'
            original='https://hc-ping.com/00000000-0000-0000-0000-000000000002\n'
            if already_active: marker.touch();secret.write_text(original)
            calls=[];injected=False
            def execute(args,**kwargs):
                nonlocal injected
                calls.append(args);out='';code=0
                if 'config' in args:
                    backup={'image':'synthetic-backup','environment':{'DB_USER':'vd_runtime'}}
                    if marker.is_file():
                        backup['environment']['BACKUP_HEARTBEAT_URL_FILE']='/run/secrets/vps-backup-heartbeat'
                        backup['secrets']=[{'source':'vps-backup-heartbeat','target':'vps-backup-heartbeat'}]
                    model={'services':{'backup':backup,'api':{'image':'unchanged-api'},'db':{'ports':['127.0.0.1:15432:5432']}},'volumes':{'data':{}},'networks':{'default':{}}}
                    if fail=='unexpected-change' and marker.is_file() and not injected:
                        model['services']['api']['image']='unwanted';injected=True
                    out=json.dumps(model)
                elif 'up' in args and fail=='start' and not injected: code=1;injected=True
                elif 'printenv' in args: out='15 3 * * *'
                elif 'date' in args: out='UTC'
                elif 'inspect' in args: out='true'
                elif 'cat' in args:
                    out='15 3 * * * run-backup.sh --scheduled'
                    if fail=='cron' and not injected: out='missing';injected=True
                return subprocess.CompletedProcess(args,code,stdout=out,stderr='synthetic error' if code else '')
            output=io.StringIO()
            with patch.object(operator,'ROOT',root),patch.object(operator.subprocess,'run',side_effect=execute),contextlib.redirect_stdout(output):
                if fail:
                    with self.assertRaises(RuntimeError): operator.main({'action':action,'url':URL})
                    self.assertEqual(marker.is_file(),already_active)
                    self.assertEqual(secret.read_text() if secret.exists() else None,original if already_active else None)
                else:
                    operator.main({'action':action,'url':URL})
                    self.assertEqual(marker.is_file(),action=='activate')
                    self.assertEqual(json.loads(output.getvalue())['active'],action=='activate')
                self.assertNotIn(URL,output.getvalue())
                for args in calls:
                    if 'up' in args: self.assertEqual(args[-1],'backup');self.assertIn('--no-deps',args)

    def test_enable_and_disable(self):
        self.exercise();self.exercise('disable',already_active=True)

    def test_every_failure_restores_prior_configuration(self):
        for stage in ['unexpected-change','start','cron']:
            for enabled in ([False] if stage=='unexpected-change' else [False,True]):
                with self.subTest(stage=stage,enabled=enabled): self.exercise(fail=stage,already_active=enabled)


if __name__=='__main__': unittest.main()
