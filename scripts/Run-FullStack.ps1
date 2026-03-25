$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw "Docker is not installed or not available on PATH."
}

Write-Host "Run-FullStack is now a dev alias."
powershell -ExecutionPolicy Bypass -File ".\scripts\start-dev.ps1"
