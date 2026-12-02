#Requires -RunAsAdministrator
[CmdletBinding()]
param(
    [string]$DesktopUser = 'SETHIOMEN\Laptop',
    [string]$RunnerDirectory = 'C:\Tools\actions-runner'
)
$ErrorActionPreference = 'Stop'
$serviceName = 'actions.runner.Sethani-vampiredatabase.vampiredatabase-production'
$taskName = 'VampireDatabaseProductionRunner'
$runFile = Join-Path $RunnerDirectory 'run.cmd'
if (-not (Test-Path -LiteralPath $runFile)) { throw "Runner missing: $runFile" }
# Only this repository's runner is changed. Docker and production containers are untouched.
$service = Get-Service -Name $serviceName -ErrorAction Stop
Stop-Service -Name $serviceName -ErrorAction Stop
$service.WaitForStatus('Stopped', [TimeSpan]::FromSeconds(30))
Set-Service -Name $serviceName -StartupType Disabled
$escapedRunner = $RunnerDirectory.Replace("'", "''")
$command = "Set-Location -LiteralPath '$escapedRunner'; & '.\run.cmd'; exit `$LASTEXITCODE"
$arguments = '-NoLogo -NoProfile -NonInteractive -ExecutionPolicy Bypass -WindowStyle Hidden -Command "' + $command + '"'
$action = New-ScheduledTaskAction -Execute 'powershell.exe' -Argument $arguments -WorkingDirectory $RunnerDirectory
$trigger = New-ScheduledTaskTrigger -AtLogOn -User $DesktopUser
# Interactive token = signed-in user's ordinary session. No password is stored.
$principal = New-ScheduledTaskPrincipal -UserId $DesktopUser -LogonType Interactive -RunLevel Limited
$settings = New-ScheduledTaskSettingsSet -ExecutionTimeLimit ([TimeSpan]::Zero) -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1) -MultipleInstances IgnoreNew -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries
Register-ScheduledTask -TaskName $taskName -Action $action -Trigger $trigger -Principal $principal -Settings $settings -Description 'Repository production runner in the signed-in Docker Desktop user session, without elevation.' -Force > $null
Start-ScheduledTask -TaskName $taskName
Write-Host 'Runner task started under the normal Desktop user. Keep Docker Desktop running.'
Write-Host 'Rollback: stop/remove this task, restore the original runner service startup type (Automatic), then start that service.'
