[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$TailscaleAddress,
    [Parameter(Mandatory)][string]$HostKeyAlias,
    [string]$SshAlias = 'sethani-vps',
    [string]$Destination = (Join-Path $env:OneDrive 'Backups\VampireDatabase')
)
$ErrorActionPreference = 'Stop'
$taskName = 'VampireDatabaseOffsiteBackup'
$runtime = Join-Path $env:LOCALAPPDATA 'VampireDatabaseBackup'
$configPath = Join-Path $runtime 'config.json'
$launcher = Join-Path $runtime 'run-backup.ps1'
$node = (Get-Command node.exe -ErrorAction Stop).Source
$ssh = Join-Path $env:SystemRoot 'System32\OpenSSH\ssh.exe'
$powershell = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
$account = [Security.Principal.WindowsIdentity]::GetCurrent().Name
if (!(Test-Path -LiteralPath $ssh)) { throw 'Windows OpenSSH is required' }
if ([int]((& $node --version).TrimStart('v').Split('.')[0]) -lt 24) { throw 'Node 24 or newer is required' }
$Destination = [IO.Path]::GetFullPath($Destination)
$existing = Get-ScheduledTask -TaskName $taskName -ErrorAction SilentlyContinue
if ($existing -and $existing.State -eq 'Running') { throw 'Wait for the current backup run to finish before updating its runtime' }
if ($existing -and $existing.State -eq 'Running') { throw 'Wait for the current backup run to finish before updating its runtime' }
if ($existing -and @($existing.Actions | Where-Object { $_.Arguments -notlike "*$launcher*" }).Count) {
    throw 'Task name is already used by another action; refusing to replace it'
}
if ((Test-Path -LiteralPath $runtime) -and !(Test-Path -LiteralPath $configPath)) {
    throw 'Runtime directory already exists without the managed configuration; inspect it first'
}
if ((Test-Path -LiteralPath $Destination) -and (Get-ChildItem -LiteralPath $Destination -Force) -and !(Test-Path -LiteralPath $configPath)) {
    throw 'Destination is not empty; choose a new dedicated backup directory'
}
if (Test-Path -LiteralPath $configPath) {
    $previous = Get-Content -Raw -LiteralPath $configPath | ConvertFrom-Json
    if ($previous.destination -ne $Destination -and (Test-Path -LiteralPath $Destination) -and (Get-ChildItem -LiteralPath $Destination -Force)) {
        throw 'A replacement destination must be a dedicated empty directory'
    }
}
if (Test-Path -LiteralPath $configPath) {
    $previous = Get-Content -Raw -LiteralPath $configPath | ConvertFrom-Json
    if ($previous.destination -ne $Destination -and (Test-Path -LiteralPath $Destination) -and (Get-ChildItem -LiteralPath $Destination -Force)) {
        throw 'A replacement destination must be a dedicated empty directory'
    }
}
foreach ($directory in @($runtime, $Destination)) {
    New-Item -ItemType Directory -Path $directory -Force | Out-Null
    # Scope permissions to the two new backup directories, not OneDrive or the profile.
    & (Join-Path $env:SystemRoot 'System32\icacls.exe') $directory /inheritance:r /grant:r "${account}:(OI)(CI)F" '*S-1-5-18:(OI)(CI)F' | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Could not restrict backup-directory permissions' }
}
foreach ($file in @('offsite-backup.mjs', 'offsite-backup-lib.mjs')) {
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot $file) -Destination (Join-Path $runtime $file) -Force
}
$configuration = [ordered]@{
    destination = $Destination
    stateDirectory = (Join-Path $runtime 'state')
    sshExecutable = $ssh
    sshAlias = $SshAlias
    tailscaleAddress = $TailscaleAddress
    hostKeyAlias = $HostKeyAlias
}
# UTF-8 without BOM works with Node JSON.parse on both Windows PowerShell and pwsh.
[IO.File]::WriteAllText($configPath, ($configuration | ConvertTo-Json), (New-Object Text.UTF8Encoding($false)))
function Quote-Literal([string]$value) { "'" + $value.Replace("'", "''") + "'" }
$entry = Join-Path $runtime 'offsite-backup.mjs'
$log = Join-Path $runtime 'last-run.log'
$text = "`$ErrorActionPreference = 'Stop'`r`n& $(Quote-Literal $node) $(Quote-Literal $entry) --config $(Quote-Literal $configPath) *> $(Quote-Literal $log)`r`nexit `$LASTEXITCODE`r`n"
[IO.File]::WriteAllText($launcher, $text, (New-Object Text.UTF8Encoding($false)))
$action = New-ScheduledTaskAction -Execute $powershell -Argument "-NoProfile -NonInteractive -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$launcher`"" -WorkingDirectory $runtime
$login = New-ScheduledTaskTrigger -AtLogOn -User $account
$hourly = New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(1) -RepetitionInterval (New-TimeSpan -Hours 1)
$principal = New-ScheduledTaskPrincipal -UserId $account -LogonType Interactive -RunLevel Limited
$settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -MultipleInstances IgnoreNew -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit (New-TimeSpan -Minutes 10) -RestartCount 2 -RestartInterval (New-TimeSpan -Minutes 5)
Register-ScheduledTask -TaskName $taskName -Action $action -Trigger @($login, $hourly) -Principal $principal -Settings $settings -Description 'Keep one verified latest Vampire Database dump in OneDrive via read-only SSH over Tailscale.' -Force | Out-Null
Start-ScheduledTask -TaskName $taskName
Write-Output "Installed $taskName for $account (limited, signed-in session); checks hourly and at sign-in."
Write-Output "Backup: $(Join-Path $Destination 'latest.dump')"
Write-Output "Status: $(Join-Path $runtime 'state\status.json')"
