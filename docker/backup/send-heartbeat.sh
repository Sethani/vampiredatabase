#!/bin/sh
# Best-effort transport. The caller preserves the backup's result.
set +x
set -u
file=${BACKUP_HEARTBEAT_URL_FILE:-}
[ -n "$file" ] || exit 0
[ -f "$file" ] && [ ! -L "$file" ] || exit 1
[ "$(wc -c < "$file")" -le 256 ] || exit 1
url=$(cat -- "$file" 2>/dev/null) || exit 1
# Disallow whitespace/quotes before producing a curl config on stdin.
case "$url" in *[!A-Za-z0-9:/.-]*) exit 1 ;; esac
printf '%s' "$url" | LC_ALL=C grep -Eq '^https://hc-ping\.com/[A-Fa-f0-9]{8}-[A-Fa-f0-9]{4}-[A-Fa-f0-9]{4}-[A-Fa-f0-9]{4}-[A-Fa-f0-9]{12}$' || exit 1
status=$(printf 'url = "%s"\n' "$url" | curl --disable --config - --silent --request POST --header 'Content-Length: 0' --output /dev/null --write-out '%{http_code}' --connect-timeout 3 --max-time 10 --retry 0 --proto '=https' --tlsv1.2 --max-redirs 0 --fail 2>/dev/null) || exit 1
[ "$status" = 200 ]
