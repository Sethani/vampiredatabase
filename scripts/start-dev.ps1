$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot

$env:APP_FLYWAY_LEGACY_IMPORT_MIGRATE_AT_START = "false"
$env:DOCKER_BUILDKIT = "0"
$env:COMPOSE_DOCKER_CLI_BUILD = "0"

docker compose -p vampiredatabase-dev -f docker-compose.dev.yml down -v --remove-orphans
docker compose -p vampiredatabase-dev -f docker-compose.dev.yml up -d --build
