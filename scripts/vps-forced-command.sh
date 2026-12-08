#!/bin/sh
set -eu
ROOT=/opt/stacks/vampire-database
request=${SSH_ORIGINAL_COMMAND:-}
case "$request" in
  check) exec sh "$ROOT/scripts/deploy-vps.sh" check ;;
  deploy\ *)
    sha=${request#deploy }
    case "$sha" in ''|*[!0-9a-f]*) exit 64 ;; esac
    [ "${#sha}" -eq 40 ] || exit 64
    exec sh "$ROOT/scripts/deploy-vps.sh" deploy "$sha"
    ;;
  *) echo 'Only check or deploy <production-sha> is allowed' >&2; exit 64 ;;
esac
