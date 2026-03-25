$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot

powershell -ExecutionPolicy Bypass -File ".\scripts\start-prod.ps1"
