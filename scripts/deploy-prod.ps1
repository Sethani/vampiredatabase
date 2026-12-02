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
if ($LASTEXITCODE -ne 0) { throw 'Git fetch failed' }
& git checkout $Branch
if ($LASTEXITCODE -ne 0) { throw 'Git checkout failed' }
& git reset --hard "$Remote/$Branch"

if ($LASTEXITCODE -ne 0) { throw 'Git reset failed' }

$composeArgs = @('compose', '-p', $ProjectName, '-f', $ComposeFile)
if ($UseNoLegacyOverride.IsPresent) { $composeArgs += @('-f', $ComposeOverrideFile) }
& docker @composeArgs config --quiet
if ($LASTEXITCODE -ne 0) { throw 'Compose configuration validation failed' }

if ($UseNoLegacyOverride.IsPresent) {
    & docker compose -p $ProjectName -f $ComposeFile -f $ComposeOverrideFile up -d --build --remove-orphans
} else {
    & docker compose -p $ProjectName -f $ComposeFile up -d --build --remove-orphans
}

if ($LASTEXITCODE -ne 0) { throw 'Production Docker deployment failed' }
