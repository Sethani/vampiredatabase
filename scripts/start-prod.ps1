param([switch]$WithoutLegacy)

$ErrorActionPreference = "Stop"

function Invoke-DockerCompose {
    param(
        [Parameter(Mandatory = $true)]
        [string]$Arguments,
        [switch]$Quiet,
        [switch]$AllowFailure
    )

    $command = "docker compose -p vampiredatabase-prod -f docker-compose.prod.yml $Arguments"
    $stdoutPath = [System.IO.Path]::GetTempFileName()
    $stderrPath = [System.IO.Path]::GetTempFileName()
    try {
        $process = Start-Process `
            -FilePath "cmd.exe" `
            -ArgumentList @("/d", "/c", $command) `
            -NoNewWindow `
            -Wait `
            -PassThru `
            -RedirectStandardOutput $stdoutPath `
            -RedirectStandardError $stderrPath

        if (-not $Quiet) {
            $stdout = Get-Content -Path $stdoutPath -Raw -ErrorAction SilentlyContinue
            $stderr = Get-Content -Path $stderrPath -Raw -ErrorAction SilentlyContinue
            if ($stdout) {
                Write-Host $stdout -NoNewline
            }
            if ($stderr) {
                Write-Host $stderr -NoNewline
            }
        }

        if (-not $AllowFailure -and $process.ExitCode -ne 0) {
            throw "Command failed: $command"
        }

        return $process.ExitCode
    }
    finally {
        Remove-Item $stdoutPath, $stderrPath -ErrorAction SilentlyContinue
    }

    if (-not $AllowFailure -and $LASTEXITCODE -ne 0) {
        throw "Command failed: $command"
    }
}

$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot

$previousLegacyValue = $env:APP_FLYWAY_LEGACY_IMPORT_MIGRATE_AT_START
$previousBuildKitValue = $env:DOCKER_BUILDKIT
$previousComposeBuildValue = $env:COMPOSE_DOCKER_CLI_BUILD
try {
    Get-Content .env | ForEach-Object {
        if ($_ -match "^(.*?)=(.*)$") {
            Set-Item -Path "env:$($matches[1])" -Value $matches[2]
        }
    }

    if (-not $env:DOMAIN) {
        throw "DOMAIN is not set."
    }

    if (-not $env:LETSENCRYPT_EMAIL) {
        throw "LETSENCRYPT_EMAIL is not set."
    }

    $env:APP_FLYWAY_LEGACY_IMPORT_MIGRATE_AT_START = if ($WithoutLegacy) { "false" } else { "true" }
    $env:DOCKER_BUILDKIT = "0"
    $env:COMPOSE_DOCKER_CLI_BUILD = "0"

    $certExitCode = Invoke-DockerCompose "run --rm --entrypoint /bin/sh certbot -c ""test -f /etc/letsencrypt/live/$($env:DOMAIN)/fullchain.pem""" -Quiet -AllowFailure
    $certExists = $certExitCode -eq 0

    if (-not $certExists) {
        Copy-Item `
            -Path ".\docker\nginx\prod-init.conf.template" `
            -Destination ".\docker\nginx\active-prod.conf.template" `
            -Force

        Invoke-DockerCompose "up --build -d web api db"

        Invoke-DockerCompose "run --rm --entrypoint certbot certbot certonly --webroot -w /var/www/certbot -d $($env:DOMAIN) --email $($env:LETSENCRYPT_EMAIL) --agree-tos --no-eff-email"

        Copy-Item `
            -Path ".\docker\nginx\prod.conf.template" `
            -Destination ".\docker\nginx\active-prod.conf.template" `
            -Force

        Invoke-DockerCompose "up --build -d certbot"
        Invoke-DockerCompose "restart web"
    }
    else {
        Copy-Item `
            -Path ".\docker\nginx\prod.conf.template" `
            -Destination ".\docker\nginx\active-prod.conf.template" `
            -Force

        Invoke-DockerCompose "up --build -d"
    }
}
finally {
    if ($null -eq $previousLegacyValue) {
        Remove-Item Env:APP_FLYWAY_LEGACY_IMPORT_MIGRATE_AT_START -ErrorAction SilentlyContinue
    } else {
        $env:APP_FLYWAY_LEGACY_IMPORT_MIGRATE_AT_START = $previousLegacyValue
    }

    if ($null -eq $previousBuildKitValue) {
        Remove-Item Env:DOCKER_BUILDKIT -ErrorAction SilentlyContinue
    } else {
        $env:DOCKER_BUILDKIT = $previousBuildKitValue
    }

    if ($null -eq $previousComposeBuildValue) {
        Remove-Item Env:COMPOSE_DOCKER_CLI_BUILD -ErrorAction SilentlyContinue
    } else {
        $env:COMPOSE_DOCKER_CLI_BUILD = $previousComposeBuildValue
    }
}
