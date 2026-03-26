#!/usr/bin/env sh

set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
REPO_ROOT=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)

PROJECT_NAME=${PROJECT_NAME:-vampiredatabase-prod}
COMPOSE_FILE=${COMPOSE_FILE:-"$REPO_ROOT/docker-compose.prod.yml"}

docker compose -p "$PROJECT_NAME" -f "$COMPOSE_FILE" exec -T backup \
  /opt/vampiredatabase/backup/run-backup.sh
