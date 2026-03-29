#!/usr/bin/env sh

set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
REPO_ROOT=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)

BRANCH=${BRANCH:-production}
REMOTE=${REMOTE:-origin}
PROJECT_NAME=${PROJECT_NAME:-vampiredatabase-prod}
COMPOSE_FILE=${COMPOSE_FILE:-"$REPO_ROOT/docker-compose.prod.yml"}
COMPOSE_OVERRIDE_FILE=${COMPOSE_OVERRIDE_FILE:-"$REPO_ROOT/docker-compose.prod.nolegacy.yml"}
USE_NOLEGACY_OVERRIDE=${USE_NOLEGACY_OVERRIDE:-false}

cd "$REPO_ROOT"

git fetch "$REMOTE" "$BRANCH"
git checkout "$BRANCH"
git reset --hard "$REMOTE/$BRANCH"

if [ "$USE_NOLEGACY_OVERRIDE" = "true" ]; then
  docker compose -p "$PROJECT_NAME" -f "$COMPOSE_FILE" -f "$COMPOSE_OVERRIDE_FILE" up -d --build --remove-orphans
else
  docker compose -p "$PROJECT_NAME" -f "$COMPOSE_FILE" up -d --build --remove-orphans
fi
