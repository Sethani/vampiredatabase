#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$ROOT"
compose() { sh "$ROOT/scripts/compose-vps.sh" "$@"; }
database_volume() { compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["volumes"]["postgres-data"]["name"])'; }
operation=${1:-check}
if [ "$operation" = check ]; then
  docker version --format '{{.Server.Version}}'
  compose config --quiet
  git rev-parse --is-inside-work-tree
  docker volume inspect "$(database_volume)" --format '{{.Name}}'
  python3 "$ROOT/scripts/deployment_state.py" read --root "$ROOT"
  exit 0
fi
[ "$operation" = deploy ] || exit 64
sha=${2:-}
case "$sha" in ''|*[!0-9a-f]*) exit 64 ;; esac
[ "${#sha}" -eq 40 ] || exit 64
[ -f "$ROOT/.vps-active" ] || { echo 'VPS activation marker missing; migration is not complete' >&2; exit 1; }
exec 9>"$ROOT/.deploy.lock"
flock -w 300 9
[ "$(git branch --show-current)" = production ] || { echo 'Expected production checkout' >&2; exit 1; }
[ -z "$(git status --porcelain --untracked-files=no)" ] || { echo 'Tracked VPS edits require review' >&2; exit 1; }
git fetch origin production
[ "$(git rev-parse origin/production)" = "$sha" ] || { echo 'Superseded deployment refused' >&2; exit 1; }
docker volume inspect "$(database_volume)" > /dev/null
compose exec -T backup /opt/vampiredatabase/backup/run-backup.sh
git reset --hard "$sha"
compose config --quiet
find "$ROOT/frontend" -type d -exec chmod 755 {} +
find "$ROOT/frontend" -type f -exec chmod 644 {} +
# Uploaded files are already 0644; do not chmod root-owned files unnecessarily.
find "$ROOT/data/badges" -type d ! -perm -005 -exec chmod 755 {} +
find "$ROOT/data/badges" -type f ! -perm -004 -exec chmod 644 {} +
compose build api backup
compose up -d --no-build --remove-orphans --wait --wait-timeout 180
compose exec -T web nginx -t
compose exec -T web nginx -s reload
ready=false
for attempt in $(seq 1 30); do
  if compose exec -T web wget -q -O /dev/null http://127.0.0.1/api/health; then ready=true; break; fi
  sleep 2
done
[ "$ready" = true ] || { echo 'Nginx/API readiness failed' >&2; exit 1; }
compose exec -T cloudflared cloudflared tunnel --metrics 127.0.0.1:2000 ready
compose ps
python3 "$ROOT/scripts/deployment_state.py" write --root "$ROOT"
