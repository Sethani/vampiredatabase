param(
    [Parameter(Mandatory)][string]$NodeExecutable,
    [Parameter(Mandatory)][string]$ConfigPath,
    [Parameter(Mandatory)][string]$LogPath,
    [string]$EntryPath
)
$ErrorActionPreference = 'Stop'
try {
    if (!$EntryPath) { $EntryPath = Join-Path $PSScriptRoot 'offsite-backup.mjs' }
    $start = New-Object Diagnostics.ProcessStartInfo
    $start.FileName = $NodeExecutable
    $start.Arguments = '"' + $EntryPath + '" --config "' + $ConfigPath + '"'
    $start.UseShellExecute = $false
    $start.CreateNoWindow = $true
    $start.RedirectStandardOutput = $true
    $start.RedirectStandardError = $true
    $process = New-Object Diagnostics.Process
    $process.StartInfo = $start
    $process.Start() | Out-Null
    $stdout = $process.StandardOutput.ReadToEndAsync()
    $stderr = $process.StandardError.ReadToEndAsync()
    $process.WaitForExit()
    [IO.File]::WriteAllText($LogPath, ($stdout.Result + $stderr.Result), (New-Object Text.UTF8Encoding($false)))
    exit $process.ExitCode
} catch {
    # Do not echo command lines or private configuration in launcher failures.
    [IO.File]::WriteAllText($LogPath, 'Backup launcher failed; inspect the installed runtime paths.')
    exit 1
}
