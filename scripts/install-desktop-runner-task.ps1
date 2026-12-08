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
$launcherSource = Join-Path $PSScriptRoot 'desktop-runner.cs'
if (-not (Test-Path -LiteralPath $launcherSource)) { throw "Launcher missing: $launcherSource" }
# Only this repository's runner is changed. Docker and production containers are untouched.
$activeWorker = Get-Process -Name Runner.Worker -ErrorAction SilentlyContinue | Where-Object { $_.Path -eq (Join-Path $RunnerDirectory 'bin/Runner.Worker.exe') }
if ($activeWorker) { throw 'A runner job is active. Wait for it to finish before changing runner setup.' }
$service = Get-Service -Name $serviceName -ErrorAction Stop
Stop-Service -Name $serviceName -ErrorAction Stop
$service.WaitForStatus('Stopped', [TimeSpan]::FromSeconds(30))
Set-Service -Name $serviceName -StartupType Disabled
if (Get-ScheduledTask -TaskName $taskName -ErrorAction SilentlyContinue) {
    Stop-ScheduledTask -TaskName $taskName -ErrorAction Stop
}
# Task Scheduler can leave a cmd-launched listener alive after stopping its wrapper.
Get-Process -Name Runner.Listener -ErrorAction SilentlyContinue | Where-Object {
    $_.Path -eq (Join-Path $RunnerDirectory 'bin/Runner.Listener.exe')
} | Stop-Process -Force
$launcherPath = Join-Path $RunnerDirectory 'DesktopRunner.exe'
if (Test-Path -LiteralPath $launcherPath) { Remove-Item -LiteralPath $launcherPath -Force }
Add-Type -Path $launcherSource -OutputAssembly $launcherPath -OutputType WindowsApplication
$action = New-ScheduledTaskAction -Execute $launcherPath -WorkingDirectory $RunnerDirectory
$trigger = New-ScheduledTaskTrigger -AtLogOn -User $DesktopUser
# Interactive token = signed-in user's ordinary session. No password is stored.
$principal = New-ScheduledTaskPrincipal -UserId $DesktopUser -LogonType Interactive -RunLevel Limited
$settings = New-ScheduledTaskSettingsSet -ExecutionTimeLimit ([TimeSpan]::Zero) -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1) -MultipleInstances IgnoreNew -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries
Register-ScheduledTask -TaskName $taskName -Action $action -Trigger $trigger -Principal $principal -Settings $settings -Description 'Repository production runner in the signed-in Docker Desktop user session, without elevation.' -Force > $null
Start-ScheduledTask -TaskName $taskName
Write-Host 'Runner task started under the normal Desktop user. Keep Docker Desktop running.'
Write-Host 'Rollback: stop/remove this task, restore the original runner service startup type (Automatic), then start that service.'
