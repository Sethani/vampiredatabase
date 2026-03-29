param(
    [string]$Branch = "production",
    [string]$Remote = "origin",
    [string]$ProjectName = "vampiredatabase-prod",
    [string]$ComposeFile = "",
    [string]$ComposeOverrideFile = "",
    [switch]$UseNoLegacyOverride
)

$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$repoRoot = Split-Path -Parent $scriptDir

if ([string]::IsNullOrWhiteSpace($ComposeFile)) {
    $ComposeFile = Join-Path $repoRoot "docker-compose.prod.yml"
}

if ([string]::IsNullOrWhiteSpace($ComposeOverrideFile)) {
    $ComposeOverrideFile = Join-Path $repoRoot "docker-compose.prod.nolegacy.yml"
}

Set-Location -LiteralPath $repoRoot

& git fetch $Remote $Branch
& git checkout $Branch
& git reset --hard "$Remote/$Branch"

if ($UseNoLegacyOverride.IsPresent) {
    & docker compose -p $ProjectName -f $ComposeFile -f $ComposeOverrideFile up -d --build --remove-orphans
} else {
    & docker compose -p $ProjectName -f $ComposeFile up -d --build --remove-orphans
}
