#!/bin/sh

set -eu

DB_HOST=${DB_HOST:-db}
DB_PORT=${DB_PORT:-5432}
DB_NAME=${DB_NAME:-vampiredatabase}
DB_USER=${DB_USER:-vampire}
BACKUP_DIR=${BACKUP_DIR:-/backups}
RETENTION_COUNT=${RETENTION_COUNT:-2}
FILE_PREFIX=${FILE_PREFIX:-vampiredatabase-prod}
TIMESTAMP=$(date +%Y%m%d-%H%M%S)
TEMP_FILE="$BACKUP_DIR/$FILE_PREFIX-$TIMESTAMP.in-progress.dump"
FINAL_FILE="$BACKUP_DIR/$FILE_PREFIX-$TIMESTAMP.dump"

mkdir -p "$BACKUP_DIR"

if ! [ "$RETENTION_COUNT" -ge 1 ] 2>/dev/null; then
  echo "RETENTION_COUNT must be a positive integer, got: $RETENTION_COUNT" >&2
  exit 1
fi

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

mv "$TEMP_FILE" "$FINAL_FILE"
trap - EXIT INT TERM

total_backups=$(find "$BACKUP_DIR" -maxdepth 1 -type f -name "$FILE_PREFIX-*.dump" | wc -l | tr -d ' ')
excess_backups=$((total_backups - RETENTION_COUNT))

if [ "$excess_backups" -gt 0 ]; then
  find "$BACKUP_DIR" -maxdepth 1 -type f -name "$FILE_PREFIX-*.dump" | sort | head -n "$excess_backups" | while IFS= read -r old_backup; do
    if [ -n "$old_backup" ] && [ "$old_backup" != "$FINAL_FILE" ]; then
      rm -f "$old_backup"
    fi
  done
fi

echo "Created backup: $FINAL_FILE"
