import hashlib
import importlib.util
import io
import json
import os
from pathlib import Path
import tempfile
import subprocess
import unittest

spec=importlib.util.spec_from_file_location('reader',Path(__file__).with_name('backup-reader.py'))
reader=importlib.util.module_from_spec(spec)
spec.loader.exec_module(reader)


@unittest.skipUnless(hasattr(os,'O_NOFOLLOW'),'reader is Linux-only; run these checks in the Linux test container')
class ReaderTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(prefix='synthetic-backup-reader-')
        self.addCleanup(self.temp.cleanup)
        self.root=Path(self.temp.name)
        self.name='vampiredatabase-prod-20261210-031500-abcdef.dump'
        (self.root/self.name).write_bytes(b'PGDMP-synthetic-only')

    def call(self,request):
        out=io.BytesIO()
        reader.serve(request,self.root,out)
        return out.getvalue()

    def test_manifest_and_exact_download(self):
        (self.root/'vampiredatabase-prod-20261210-031500.in-progress.xyz').write_bytes(b'incomplete')
        m=json.loads(self.call('manifest'))
        self.assertEqual(m['name'],self.name)
        data=self.call('download '+self.name)
        self.assertEqual(m['size'],len(data))
        self.assertEqual(m['sha256'],hashlib.sha256(data).hexdigest())

    def test_arbitrary_commands_and_paths_denied(self):
        for request in ['', 'sh', 'id', 'manifest; id', 'manifest\n', 'download /etc/passwd','download ../'+self.name,'download '+self.name+';id','download '+self.name+'\n']:
            with self.subTest(request=request),self.assertRaises(ValueError):
                self.call(request)

    def test_fifo_and_non_archive_rejected(self):
        file=self.root/self.name
        file.write_bytes(b'private-data')
        with self.assertRaises(ValueError): self.call('download '+self.name)
        file.unlink()
        os.mkfifo(file)
        with self.assertRaises(ValueError): self.call('download '+self.name)

    def test_writer_publishes_only_completed_group_readable_archives(self):
        writer=Path(os.environ.get('BACKUP_WRITER',Path(__file__).resolve().parents[1]/'docker/backup/run-backup.sh'))
        fake=self.root/'bin'
        fake.mkdir()
        dump=fake/'pg_dump'
        dump.write_text('#!/bin/sh\nwhile [ "$1" != "-f" ]; do shift; done\nshift\nprintf PGDMP-synthetic-only > "$1"\nchmod 600 "$1"\n')
        dump.chmod(0o700)
        out=self.root/'archives'
        env=dict(os.environ,PATH=str(fake)+os.pathsep+os.environ['PATH'],BACKUP_DIR=str(out),RETENTION_COUNT='1')
        for key in ['BACKUP_UID','BACKUP_GID']: env.pop(key,None)
        result=subprocess.run(['sh',str(writer)],env=env,capture_output=True,text=True)
        self.assertEqual(result.returncode,0,result.stderr)
        files=list(out.glob('*.dump'))
        self.assertEqual(len(files),1)
        self.assertEqual(files[0].stat().st_mode & 0o777,0o640)
        self.assertFalse(list(out.glob('*.in-progress.*')))

    @unittest.skipIf(os.name=='nt','symlink creation requires Windows privilege; CI verifies on Linux')
    def test_symlink_denied(self):
        target=self.root/'private'
        target.write_bytes(b'not-an-archive')
        (self.root/self.name).unlink()
        (self.root/self.name).symlink_to(target)
        with self.assertRaises((ValueError,OSError)):
            self.call('download '+self.name)
        with self.assertRaises(ValueError):
            self.call('manifest')


if __name__=='__main__':
    unittest.main()
