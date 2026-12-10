"""Synthetic shell integration. No network, SSH or database access."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT=Path(__file__).resolve().parents[1]
URL='https://hc-ping.com/00000000-0000-0000-0000-000000000001'


@unittest.skipIf(os.name=='nt','Linux backup scripts')
class ScheduledTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(prefix='synthetic-scheduled-heartbeat-');self.addCleanup(self.temp.cleanup)
        self.root=Path(self.temp.name);self.bin=self.root/'bin';self.bin.mkdir()
        self.dump=self.root/'archives';self.capture=self.root/'curl-input';self.args=self.root/'curl-args'
        self.secret=self.root/'ping.url';self.secret.write_text(URL+'\n')
        for name in ['run-backup.sh','send-heartbeat.sh']:
            target=self.root/name;target.write_bytes((ROOT/'docker/backup'/name).read_bytes());target.chmod(0o700)
        (self.bin/'pg_dump').write_text('#!/bin/sh\nwhile [ "$1" != "-f" ]; do shift; done\nshift\nprintf PGDMP-synthetic > "$1"\nexit "${DUMP_EXIT:-0}"\n')
        (self.bin/'curl').write_text('#!/bin/sh\nprintf "%s\\n" "$@" > "$CAPTURE_ARGS"\ncat > "$CAPTURE_INPUT"\n[ -f "$BACKUP_DIR"/*.dump ] || exit 99\nprintf "%s" "${HTTP_STATUS:-200}"\nexit "${CURL_EXIT:-0}"\n')
        (self.bin/'date').write_text('#!/bin/sh\nprintf 20261210-031500\n')
        (self.bin/'mktemp').write_text('#!/bin/sh\nif [ -n "${SYNTHETIC_SUFFIX:-}" ]; then\n file="${1%XXXXXX}$SYNTHETIC_SUFFIX"\n (umask 077; set -C; : > "$file") || exit 1\n printf "%s\\n" "$file"\nelse\n exec '+shutil.which('mktemp')+' "$@"\nfi\n')
        for file in self.bin.iterdir(): file.chmod(0o700)
        self.env=dict(os.environ,PATH=str(self.bin)+':'+os.environ['PATH'],BACKUP_DIR=str(self.dump),RETENTION_COUNT='1',BACKUP_HEARTBEAT_URL_FILE=str(self.secret),CAPTURE_ARGS=str(self.args),CAPTURE_INPUT=str(self.capture))
        for key in ['BACKUP_UID','BACKUP_GID']: self.env.pop(key,None)

    def run_backup(self,*args,**overrides):
        return subprocess.run(['sh',str(self.root/'run-backup.sh'),*args],env={**self.env,**overrides},text=True,capture_output=True,timeout=10)

    def test_only_successful_scheduled_runs_ping(self):
        self.assertEqual(self.run_backup().returncode,0);self.assertFalse(self.capture.exists())
        self.assertEqual(self.run_backup('--scheduled',DUMP_EXIT='1').returncode,1);self.assertFalse(self.capture.exists())
        result=self.run_backup('--scheduled')
        self.assertEqual(result.returncode,0,result.stderr)
        self.assertIn(URL,self.capture.read_text());self.assertNotIn(URL,self.args.read_text())
        self.assertNotIn(URL,result.stdout+result.stderr)
        self.assertEqual(len(list(self.dump.glob('*.dump'))),1)
        self.assertFalse(list(self.dump.glob('*.in-progress.*')))

    def test_monitoring_errors_leave_backup_and_retention_successful(self):
        for overrides in [dict(CURL_EXIT='7'),dict(CURL_EXIT='28'),dict(HTTP_STATUS='301'),dict(HTTP_STATUS='500')]:
            with self.subTest(overrides=overrides):
                result=self.run_backup('--scheduled',**overrides)
                self.assertEqual(result.returncode,0,result.stderr)
                self.assertEqual(len(list(self.dump.glob('*.dump'))),1)
                self.assertIn('heartbeat was not delivered',result.stderr)
                self.assertNotIn(URL,result.stdout+result.stderr)

    def test_invalid_or_missing_secret_is_never_sent(self):
        for text in [URL+'\nurl="https://evil.invalid"','http://evil.invalid/private','']:
            self.secret.write_text(text)
            self.assertEqual(self.run_backup('--scheduled').returncode,0)
            self.assertFalse(self.capture.exists())
        self.secret.unlink()
        self.assertEqual(self.run_backup('--scheduled').returncode,0)

    def test_transport_timeout_tls_and_no_retry_configuration(self):
        self.assertEqual(self.run_backup('--scheduled').returncode,0)
        args=self.args.read_text().splitlines()
        for key,value in [('--max-time','10'),('--connect-timeout','3'),('--retry','0'),('--proto','=https'),('--request','POST')]:
            self.assertEqual(args[args.index(key)+1],value)
        self.assertNotIn('-L',args);self.assertNotIn('--location',args);self.assertNotIn('--insecure',args)

    def test_same_second_retention_keeps_new_archive_even_when_its_suffix_sorts_first(self):
        self.assertEqual(self.run_backup(SYNTHETIC_SUFFIX='zzzzzz').returncode,0)
        self.assertEqual(self.run_backup(SYNTHETIC_SUFFIX='AAAAAA').returncode,0)
        files=list(self.dump.glob('*.dump'))
        self.assertEqual(len(files),1)
        self.assertTrue(files[0].name.endswith('-AAAAAA.dump'))


if __name__=='__main__': unittest.main()
