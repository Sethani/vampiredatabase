# One latest offsite database backup (#41)

Policy: keep **one managed database dump**, always the newest completed VPS dump that has copied and passed SHA-256 verification. On this laptop it is `OneDrive\Backups\VampireDatabase\latest.dump`. `latest.json` records its source filename, checksum, size, source time and copy time. These two files are pinned to remain available locally with OneDrive Files On-Demand.

This does not change VPS backup generation/retention or delete the separate `VampireMigrationBackups` archives. OneDrive version history/recycle-bin retention is also independent of the single current file managed here. A database dump does not contain uploaded badges, application signing keys or PostgreSQL cluster-level roles; preserve the existing recovery material for complete application recovery.

## Installed laptop workflow

`VampireDatabaseOffsiteBackup` runs as the normal signed-in laptop user, without elevation or a stored Windows password. It runs at sign-in and hourly, with missed-start catch-up enabled and two five-minute retries after failure. The first scheduled hourly trigger is one minute after installation; installation also requests an immediate run. It is allowed on battery and does not wake the laptop. The laptop must be signed in, online and connected to Tailscale. If it is unavailable, the previous verified copy remains and the next available run catches up.

The installed runtime is `%LOCALAPPDATA%\VampireDatabaseBackup`, outside the mutable development checkout. It contains two Node scripts, a local non-secret connection config, a hidden PowerShell launcher, a latest-run log and status metadata. The installer restricts these two dedicated directories to the user/SYSTEM; no parent folders or production permissions are changed. OneDrive was observed reapplying parent inheritance to its destination: the backup file remained readable only by the laptop user, SYSTEM and local Administrators. Local ACLs do not control OneDrive cloud sharing. No SSH keys, database passwords or production application secrets are copied into the runtime or Git.

The connection uses the existing `sethani-vps` SSH identity, overrides its destination to the VPS Tailscale IPv4 address, and checks the already trusted host key under its existing public-address alias. `BatchMode=yes` and strict host-key checking prevent unattended prompts or accepting an unexpected server. On the VPS it executes only an in-memory Python script to select/hash completed dumps and `cat` to read the selected file. It never connects to PostgreSQL, starts a new production dump, modifies retention or deploys anything. The current SSH identity has broader existing privileges; a dedicated read-only backup identity is an optional later security improvement requiring separate server-side approval.

## Check, run or pause

```powershell
Get-ScheduledTaskInfo -TaskName VampireDatabaseOffsiteBackup
Get-Content "$env:LOCALAPPDATA\VampireDatabaseBackup\state\status.json"
Get-Content "$env:LOCALAPPDATA\VampireDatabaseBackup\last-run.log"
Start-ScheduledTask -TaskName VampireDatabaseOffsiteBackup
```

For synchronous manual execution, run Node with the installed configuration:

```powershell
node "$env:LOCALAPPDATA\VampireDatabaseBackup\offsite-backup.mjs" --config "$env:LOCALAPPDATA\VampireDatabaseBackup\config.json"
```

Exit 0 means current/copied and younger than 24 hours; exit 1 means transfer/configuration failure; exit 2 means the latest available source dump is older than 24 hours. Inspect `lastSuccess`, `sourceCreatedAt`, `error` and `stale` in the status file. A successful transfer cannot improve a stale VPS dump or compensate for a sleeping/offline laptop. No email or external notification is configured.

To pause: `Disable-ScheduledTask -TaskName VampireDatabaseOffsiteBackup`. To resume: `Enable-ScheduledTask -TaskName VampireDatabaseOffsiteBackup`, then start it. To remove automation only, stop and unregister this exact task; retain the backup files. Do not remove the unrelated production runner task, migration archives or other projects' backups.

## Safe replacement and failures

The puller ignores unfinished dumps. It hashes the completed source, downloads into private local staging, verifies size, PostgreSQL archive header and SHA-256, copies into destination staging, verifies again and flushes before a same-directory rename replaces `latest.dump`. The old verified dump is not deleted first. The metadata is replaced separately; an interrupted metadata update is repaired by hashing the actual current dump on the next run. Unchanged dumps are not downloaded again.

An exclusive local lock prevents manual/scheduled overlap. A dead process lock can be reclaimed; a running process blocks a second copy. Failed transfers remove their partial files; the next run also removes only this tool's recognizable interrupted staging files. Other archives are never pruned. If server retention removes the selected file mid-transfer, the run fails safely and a retry selects the then-current dump.

The files contain production data. Keep this OneDrive folder private and review diagnostics before sharing. Local copy/checksum/pinning and a running OneDrive client do not independently prove upload to Microsoft's cloud: inspect OneDrive synchronization status or verify the file through OneDrive separately. The laptop copy itself is already offsite from the VPS.

## Install or update from the repository

Use Node 24+, Windows OpenSSH, an existing working SSH alias with a trusted host key, Tailscale and the user's configured OneDrive folder. Run:

```powershell
./scripts/install-offsite-backup-task.ps1 -TailscaleAddress 100.70.15.54 -HostKeyAlias 77.216.225.185
```

This is the currently verified VPS/host-key mapping; confirm it before installing on another machine. The optional `-Destination` chooses a dedicated empty folder for a first install. The installer copies scripts into LocalAppData, registers only `VampireDatabaseOffsiteBackup`, and starts a copy. Future repository changes do not silently update the installed copy: rerun this installer after review. Local Codex may need narrowly scoped approval outside the sandbox for SSH, OneDrive/LocalAppData writes and Scheduled Tasks. Do not bypass sandbox restrictions or weaken global SSH/Docker security settings.

## Restore verification

Use PostgreSQL 18 tools after the [major upgrade](postgres-upgrade.md), with an isolated local container using `--network none`, no host ports, a temporary database and disposable storage mounted at `/var/lib/postgresql`. PostgreSQL 18 can also restore the older PostgreSQL 17 logical archives. Copy only `latest.dump` into it, then use `pg_restore --exit-on-error --clean --if-exists --no-owner --no-acl` into the isolated database. `--no-owner --no-acl` is appropriate for this validation, not a complete reconstruction of production roles. Never restore into Dev/shared Test/production as a verification shortcut.

On 9 December 2026 the copied dump was restored completely in such a verifier and all application tables/sequences were fingerprinted with `scripts/db-fingerprint.py`, without logging record contents. The verifier and its data were removed. The local private `restore-verification.json` records the checksum and time tested; `restored-fingerprint.json` contains counts/hashes, not rows. Later copied dumps have transfer verification automatically; they do not inherit a full-restore verification claim for a different checksum. Periodic restore drills remain useful.

Synthetic regression checks: `node --test scripts/test-offsite-backup.mjs`. CI tests retention, replacement, interrupted/corrupt transfers, archive-header checks, metadata repair, safe source names, overlap and interrupted-staging cleanup with fake data and no SSH/production access.

After #42 on the same date, the newest dump was copied and fully restored again: 37 tables and four sequences, including the audit ledger and both developer identities. Database-global roles still require the separate [database access bootstrap](database-access.md); they are not included in pg_dump.
