param(
    [switch]$WithSeed
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw "Docker is not installed or not available on PATH."
}

$seedValue = if ($WithSeed) { "true" } else { "false" }
$previousSeedValue = $env:APP_FLYWAY_SEED_MIGRATE_AT_START
$previousBuildKitValue = $env:DOCKER_BUILDKIT
$previousComposeBuildValue = $env:COMPOSE_DOCKER_CLI_BUILD

try {
    $env:APP_FLYWAY_SEED_MIGRATE_AT_START = $seedValue
    # BuildKit has been flaky on Windows for this repo; force the stable legacy builder here.
    $env:DOCKER_BUILDKIT = "0"
    $env:COMPOSE_DOCKER_CLI_BUILD = "0"

    Write-Host "Starting full stack with seed migrate-at-start = $seedValue"
    Write-Host "Resetting compose services and database volume first for a deterministic run..."
    Write-Host "Using legacy Docker builder for this run."

    docker compose down -v --remove-orphans
    docker compose up --build
}
finally {
    if ($null -eq $previousSeedValue) {
        Remove-Item Env:APP_FLYWAY_SEED_MIGRATE_AT_START -ErrorAction SilentlyContinue
    }
    else {
        $env:APP_FLYWAY_SEED_MIGRATE_AT_START = $previousSeedValue
    }

    if ($null -eq $previousBuildKitValue) {
        Remove-Item Env:DOCKER_BUILDKIT -ErrorAction SilentlyContinue
    }
    else {
        $env:DOCKER_BUILDKIT = $previousBuildKitValue
    }

    if ($null -eq $previousComposeBuildValue) {
        Remove-Item Env:COMPOSE_DOCKER_CLI_BUILD -ErrorAction SilentlyContinue
    }
    else {
        $env:COMPOSE_DOCKER_CLI_BUILD = $previousComposeBuildValue
    }
}
