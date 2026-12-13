#!/bin/sh

set -eu

BACKUP_CRON=${BACKUP_CRON:-15 3 * * 0}
CRON_FILE=/var/spool/cron/crontabs/root

mkdir -p /var/spool/cron/crontabs /backups

cat >"$CRON_FILE" <<EOF
SHELL=/bin/sh
PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
$BACKUP_CRON /opt/vampiredatabase/backup/run-backup.sh --scheduled >> /proc/1/fd/1 2>> /proc/1/fd/2
EOF

chmod 600 "$CRON_FILE"

echo "Configured backup cron: $BACKUP_CRON"

exec crond -f -l 2
