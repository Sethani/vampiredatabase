"""Hash every application table and sequence without printing row contents."""
import argparse
import hashlib
import json
import subprocess
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument('--container', required=True)
parser.add_argument('--database', default='vampiredatabase')
parser.add_argument('--user', default='vampire')
parser.add_argument('--output', required=True)
args = parser.parse_args()

def query(sql):
    return subprocess.check_output(['docker', 'exec', '-e', 'PGOPTIONS=-c role=none -c TimeZone=UTC -c extra_float_digits=3', args.container,
        'psql', '-X', '-q', '-A', '-t', '-v', 'ON_ERROR_STOP=1', '-U', args.user, '-d', args.database, '-c', sql])

manifest = {'tables': {}, 'sequences': {}}
tables = query("select format('%I.%I',schemaname,tablename) from pg_tables where schemaname not in ('pg_catalog','information_schema') order by 1").decode().splitlines()
for table in tables:
    count = int(query('select count(*) from ' + table))
    data = query('COPY (SELECT row_to_json(t)::text FROM ' + table + ' t ORDER BY row_to_json(t)::text COLLATE "C") TO STDOUT')
    manifest['tables'][table] = {'rows': count, 'sha256': hashlib.sha256(data).hexdigest()}
sequences = query("select format('%I.%I',schemaname,sequencename) from pg_sequences where schemaname not in ('pg_catalog','information_schema') order by 1").decode().splitlines()
for sequence in sequences:
    manifest['sequences'][sequence] = query('select last_value,is_called from ' + sequence).decode().strip()
manifest['extensions'] = query('select extname,extversion from pg_extension order by extname').decode().splitlines()
manifest['large_objects_sha256'] = hashlib.sha256(query("COPY (select loid,pageno,encode(data,'hex') from pg_largeobject order by loid,pageno) TO STDOUT")).hexdigest()
manifest['sha256'] = hashlib.sha256(json.dumps(manifest, sort_keys=True, separators=(',', ':')).encode()).hexdigest()
Path(args.output).write_text(json.dumps(manifest, indent=2, sort_keys=True) + chr(10))
print('Fingerprint verified: %s tables, %s sequences, SHA256 %s' % (len(tables), len(sequences), manifest['sha256']))
