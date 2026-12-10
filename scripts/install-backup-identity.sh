#!/bin/sh
# Explicit root-only, additive setup. Never changes sshd or existing identities.
set -eu
[ "$(id -u)" = 0 ] || { echo 'Run this reviewed installer with sudo.' >&2; exit 1; }
source_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
# New archives must enable their inherited read ACL only after completion.
docker exec vampiredatabase-prod-backup-1 grep -F 'chmod g+r "$TEMP_FILE"' /opt/vampiredatabase/backup/run-backup.sh >/dev/null || {
    echo 'Release the reviewed backup-script change before installing this identity.' >&2; exit 1;
}
key=$(cat "$source_dir/backup-key.pub")
printf '%s\n' "$key" | grep -Eq '^ssh-ed25519 [A-Za-z0-9+/=]+( .*)?$' || exit 1
if ! command -v setfacl >/dev/null 2>&1; then
    apt-get update -qq
    apt-get install -y --no-install-recommends acl
fi
if getent passwd vd-backup >/dev/null; then
    [ "$(getent passwd vd-backup | cut -d: -f6)" = /var/lib/vampire-backup ] || { echo 'Unmanaged account exists' >&2; exit 1; }
    [ -f /var/lib/vampire-backup/.managed-vampire-backup ] || { echo 'Unmanaged account exists' >&2; exit 1; }
else
    useradd --system --user-group --home-dir /var/lib/vampire-backup --shell /bin/sh vd-backup
fi
passwd -l vd-backup >/dev/null
install -d -o root -g root -m 755 /var/lib/vampire-backup /usr/local/libexec
touch /var/lib/vampire-backup/.managed-vampire-backup
chown root:root /var/lib/vampire-backup/.managed-vampire-backup
chmod 644 /var/lib/vampire-backup/.managed-vampire-backup
install -d -o root -g root -m 755 /var/lib/vampire-backup/.ssh
install -o root -g root -m 755 "$source_dir/backup-reader.py" /usr/local/libexec/vampire-backup-reader
tmp=$(mktemp)
trap 'rm -f "$tmp"' EXIT
printf 'restrict,from="100.64.0.0/10",command="/usr/local/libexec/vampire-backup-reader" %s\n' "$key" > "$tmp"
if [ -f /var/lib/vampire-backup/.ssh/authorized_keys ]; then
    cmp -s "$tmp" /var/lib/vampire-backup/.ssh/authorized_keys || { echo 'Different backup key already installed; review before replacing' >&2; exit 1; }
fi
install -o root -g root -m 644 "$tmp" /var/lib/vampire-backup/.ssh/authorized_keys
setfacl -m u:vd-backup:--x /opt/backups
setfacl -m u:vd-backup:r-x /opt/backups/vampire-database
# A default named-user ACL remains constrained by mode bits until pg_dump closes
# its 0600 staging file; run-backup.sh grants read access only after completion.
setfacl -m d:u:vd-backup:r-- /opt/backups/vampire-database
find /opt/backups/vampire-database -regextype posix-extended -maxdepth 1 -type f -regex '.*/vampiredatabase-prod-[0-9]{8}-[0-9]{6}-[A-Za-z0-9]{6}\.dump' -exec setfacl -m u:vd-backup:r-- {} +
echo 'Restricted backup identity installed. Existing SSH/tunnel configuration was preserved.'
