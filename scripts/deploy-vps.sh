#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$ROOT"
operation=${1:-check}
if [ "$operation" = check ]; then
  printf '%s\n' 'DEPLOY_OPERATOR_VERSION=2'
  docker version --format '{{.Server.Version}}'
  sh "$ROOT/scripts/compose-vps.sh" config --quiet
  git rev-parse --is-inside-work-tree
  python3 "$ROOT/scripts/deployment_state.py" read --root "$ROOT"
  exit 0
fi
[ "$operation" = deploy ] || exit 64
sha=${2:-}
case "$sha" in ''|*[!0-9a-f]*) exit 64 ;; esac
[ "${#sha}" -eq 40 ] || exit 64
exec python3 "$ROOT/scripts/deploy_runtime.py" deploy "$sha" --root "$ROOT"
