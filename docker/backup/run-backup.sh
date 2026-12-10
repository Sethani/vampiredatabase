#!/bin/sh

set -eu

scheduled=false
case "$#:${1:-}" in
  0:) ;;
  1:--scheduled) scheduled=true ;;
  *) echo 'Usage: run-backup.sh [--scheduled]' >&2; exit 64 ;;
esac

DB_HOST=${DB_HOST:-db}
DB_PORT=${DB_PORT:-5432}
DB_NAME=${DB_NAME:-vampiredatabase}
DB_USER=${DB_USER:-vampire}
BACKUP_DIR=${BACKUP_DIR:-/backups}
RETENTION_COUNT=${RETENTION_COUNT:-2}
FILE_PREFIX=${FILE_PREFIX:-vampiredatabase-prod}
TIMESTAMP=$(date +%Y%m%d-%H%M%S)
TEMP_FILE=""

mkdir -p "$BACKUP_DIR"

if ! [ "$RETENTION_COUNT" -ge 1 ] 2>/dev/null; then
  echo "RETENTION_COUNT must be a positive integer, got: $RETENTION_COUNT" >&2
  exit 1
fi

case "$FILE_PREFIX" in ''|*[!a-zA-Z0-9._-]*) echo 'Invalid FILE_PREFIX' >&2; exit 1 ;; esac
TEMP_FILE=$(mktemp "$BACKUP_DIR/$FILE_PREFIX-$TIMESTAMP.in-progress.XXXXXX")
suffix=${TEMP_FILE##*.in-progress.}
FINAL_FILE="$BACKUP_DIR/$FILE_PREFIX-$TIMESTAMP-$suffix.dump"

cleanup_failed_dump() {
  if [ -f "$TEMP_FILE" ]; then
    rm -f "$TEMP_FILE"
  fi
}

trap cleanup_failed_dump EXIT INT TERM

pg_dump \
  -h "$DB_HOST" \
  -p "$DB_PORT" \
  -U "$DB_USER" \
  -d "$DB_NAME" \
  -Fc \
  -f "$TEMP_FILE"

if [ -n "${BACKUP_UID:-}" ]; then
  chown "$BACKUP_UID:${BACKUP_GID:-$BACKUP_UID}" "$TEMP_FILE"
fi
# Enable inherited read-only backup ACLs only after pg_dump has completed.
# In-progress archives remain 0600 and are never served by the reader.
chmod g+r "$TEMP_FILE"
mv "$TEMP_FILE" "$FINAL_FILE"
trap - EXIT INT TERM

total_backups=$(find "$BACKUP_DIR" -maxdepth 1 -type f -name "$FILE_PREFIX-*.dump" ! -name "*.in-progress.dump" | wc -l | tr -d ' ')
excess_backups=$((total_backups - RETENTION_COUNT))

if [ "$excess_backups" -gt 0 ]; then
  # Exclude this run before selecting deletions: random suffixes can sort the
  # new archive first when several backups complete within the same second.
  find "$BACKUP_DIR" -maxdepth 1 -type f -name "$FILE_PREFIX-*.dump" ! -name "*.in-progress.dump" | sort | while IFS= read -r candidate; do
    if [ "$candidate" != "$FINAL_FILE" ]; then printf '%s\n' "$candidate"; fi
  done | head -n "$excess_backups" | while IFS= read -r old_backup; do
    if [ -n "$old_backup" ] && [ "$old_backup" != "$FINAL_FILE" ]; then
      rm -f "$old_backup"
    fi
  done
fi

echo "Created backup: $FINAL_FILE"
if [ "$scheduled" = true ]; then
  script_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
  if ! "$script_dir/send-heartbeat.sh"; then
    echo 'Backup completed; monitoring heartbeat was not delivered.' >&2
  fi
fi
