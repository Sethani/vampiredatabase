#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
if [ -f "$ROOT/.backup-monitoring-active" ]; then
  set -- -f "$ROOT/docker-compose.monitoring.yml" "$@"
fi
exec docker compose --project-directory "$ROOT" --env-file "$ROOT/.env" -p vampiredatabase-prod -f "$ROOT/docker-compose.tunnel.yml" -f "$ROOT/docker-compose.tunnel-container.yml" -f "$ROOT/docker-compose.vps.yml" "$@"
