$ErrorActionPreference = 'Stop'
$notice = [Console]::In.ReadToEnd() | ConvertFrom-Json
if ($notice.kind -notin @('failure', 'stale', 'recovery')) { throw 'Unknown backup notice' }
$message = switch ($notice.kind) {
    'failure' { 'The offsite backup check failed repeatedly. Your previous verified backup is retained.' }
    'stale' { 'The newest available database backup is older than 36 hours.' }
    'recovery' { 'The offsite backup check is healthy again.' }
}
[Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] > $null
[Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, ContentType = WindowsRuntime] > $null
$xml = New-Object Windows.Data.Xml.Dom.XmlDocument
$path = [Security.SecurityElement]::Escape([string]$notice.statusFile)
$xml.LoadXml("<toast><visual><binding template='ToastGeneric'><text>Vampire Database backup</text><text>$message</text><text>Status: $path</text></binding></visual><audio silent='true'/></toast>")
$toast = [Windows.UI.Notifications.ToastNotification]::new($xml)
# Notification Center only: no focus stealing, banner or sound during gameplay.
$toast.SuppressPopup = $true
[Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('VampireDatabase.Backup').Show($toast)
