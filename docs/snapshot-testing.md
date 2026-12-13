# Reproducing bugs on a production snapshot (#44)

This workflow lets a local Codex session reproduce user-specific bugs through the browser using a **copy** of a selected production database backup. It preserves character IDs/history, user profiles, language/theme/preferences, original permission/security grants and inactive-account flags. It does not grant everyone Owner or enable inactive accounts. Both Dev and shared Test remain separate.

Production application passwords are not needed. Every restored application account gets its own random test-only password, all original refresh-token rows are removed, and the copy uses fresh signing keys and an instance-specific issuer. PostgreSQL cluster logins/verifiers are not imported. Repository-embedded legacy signing keys are excluded from copied build inputs. Current production passwords and keys are never fetched.

## Start and inspect

Use Node 24+, Docker/Compose and Playwright Chromium, as described in [bug-investigation.md](bug-investigation.md). Docker, private filesystem access, downloads and browser child processes may require narrowly scoped execution outside the Codex sandbox. Never weaken Docker security or change the production tunnel.

```text
npm ci
npx playwright install chromium
npm run snapshot:up
npm run snapshot:status
npm run snapshot:test
```

The default input is the checksum-verified `OneDrive/Backups/VampireDatabase/latest.dump` plus `latest.json`, maintained by [the offsite task](offsite-backup.md). The runner reads these files without modifying or replacing them. Supply `--backup /private/selected.dump --metadata /private/selected.json` to select another completed custom-format dump and its manifest. The backup timestamp/checksum identify which data is present; changes made after that timestamp are absent.

`up` prints only the loopback URL, selected revision, backup timestamp and private account-file path. Open that account file locally to find the alias for the reported username (`account-001`, etc.); do not paste it, its passwords or its contents into chat/Issues/PRs. A repeat `up` reuses the saved project and checks its database marker. Fresh Codex sessions in the same checkout can use it without setup again.

```text
npm run snapshot:inspect -- --account account-001
```

This opens Chromium in a new browser context, logs in with that profile's test-only password and blocks requests outside the snapshot origin. Closing Chromium leaves the server running. Use a separate private browser window/profile for manual access too: refresh-cookie names are shared by the existing application across local ports. Production's public domain remains separate. The UI shows a persistent LOCAL SNAPSHOT notice.

Bug reports ask for the **application username used when the problem occurred**, which may differ from the GitHub reporter. Match that username privately to its alias in the restored account file, then use that alias for `snapshot:inspect` and targeted `snapshot:test` runs. Preserve the restored user's permissions, security grants and activity flag; do not replace them with an administrator's access. If the username is unknown, the account is absent, or relevant grants changed after the backup, record that limitation and clarify/select an appropriate backup before claiming an equivalent replay. Never ask for production passwords, reset a production account or enable an inactive account to reproduce a report.

## Code and assets

By default the code is a private Git archive of local `origin/production`. You can select `--revision COMMIT_SHA`. `--revision working-tree` copies the current build inputs (including local fixes) without `.env`, backup files, runtime secrets, private snapshot data or embedded signing keys. The state records the selected commit, a content fingerprint and whether local working-tree code was used. No branch or shared checkout is switched/reset.

For uploaded badges, explicitly capture the current files read-only over existing SSH/Tailscale access:

```text
npm run snapshot:assets
npm run snapshot:up
```

Capture uses the existing verified SSH identity and only reads the badge directory and current release SHA. It never changes production infrastructure or data. If a capture is available, its release SHA is the default selected code revision; run `git fetch origin` separately if the commit is not available locally. Captured files are checksum-verified and merged with that revision's tracked badge assets into copy-owned writable storage. `--assets /private/capture-directory` selects a particular capture. The application cannot modify the source capture.

Database backups currently do not contain the exact application Git SHA or uploaded badge files. The chosen revision and asset-capture timestamp are recorded separately; they are not falsely presented as the exact backup-time deployment. Use the reported release SHA where known. Files deleted between a database backup and asset capture may require a historical asset copy. Without an explicit capture, only tracked assets are available. Normal startup/refresh never contacts the VPS or automatically makes a new production dump.

## Reproduce, fix and refresh

Browser checks exercise each active Read account's login/profile, permission-preserving character reads, instance issuer, local-only navigation, and a disposable create/read/delete operation by an original Write account when one exists. Detailed results stay in the private runtime. The write check changes only the copy, and its application history may remain until reset.

Put issue-specific tests in `snapshot-browser/issue-N.spec.js`, importing `test`, `expect`, `login`, `api`, `accounts` and `selected` from `./fixtures.js`. `login(page)` uses the selected account alias; do not embed passwords. Use `snapshot:test -- --account account-001 --spec issue-N.spec.js` to run a targeted reproduction. Avoid assertions that publish character values; even failures/artifacts are production-derived private data.

To run local fixes against exactly the same character data:

```text
npm run snapshot:refresh -- --from-baseline --revision working-tree
npm run snapshot:test -- --account account-001 --spec issue-N.spec.js
```

The saved baseline is a sanitized database archive in protected test storage, separate from the single managed offsite backup. It contains test-only hashes, no source refresh tokens or cluster credentials. Reset creates a new project from it, regenerates test passwords/keys and discards test mutations only after the replacement is healthy. It remains reproducible even if the rolling OneDrive dump is replaced. Account aliases remain ordered by the preserved user IDs.

A plain `snapshot:refresh` reads the selected source backup again and uses the latest explicit asset capture. It may therefore select newer data. Select a different backup/revision/assets explicitly when needed. Startup migrations, legacy import, development seeding and sample-user seeding are disabled: reproduction does not silently alter the backup's schema or user grants. Schema-changing fixes need a separately reviewed migration test; this workflow does not pretend an old schema matches new code automatically.

```text
npm run snapshot:logs
npm run snapshot:down
```

Logs are written to a private file, never dumped into the terminal by default. `down` deletes only the marked snapshot's containers, owned volumes, image tag, test credentials, baseline, code copy and results. Source backups/asset captures and unrelated services are preserved. If preparation was interrupted, `snapshot:down -- --pending` removes the incomplete new project (including its memory-only scrub container) while leaving the previous active copy available. Inspect private state if cleanup reports a blocker; never use global Docker pruning.

## Isolation and verification

Raw restore and password/session replacement happen in a no-network PostgreSQL 18 container using memory-only PGDATA and temporary archive storage. Only a second logical dump of the sanitized state reaches the persistent test database, so its storage/WAL does not retain original password hashes. The runner compares user profiles, domain table counts/content hashes and the final restore before exposing the app. A failed restore/preparation preserves the previous active project.

Database and API attach only to a project-owned internal network, with no host ports or host mounts containing production configuration. The web server alone also attaches to a project-owned ingress network for a dynamically allocated **127.0.0.1** port. Its proxy upstream is the isolated API. Browser fixtures and the web CSP restrict requests to the snapshot origin; outbound integrations are intentionally unavailable. There is no Cloudflare connector, production JWT material or SSH tunnel inside this project.

Production-derived accounts, keys, data, assets, sanitized baselines and artifacts live outside Git and OneDrive in the owner/SYSTEM-protected `%LOCALAPPDATA%/VampireDatabaseSnapshots/<checkout-hash>/` on Windows (private local state storage on Unix). Terminal reporting is summary-only; raw diagnostic files must be reviewed locally and never attached to public reports. CI publishes no artifacts and runs only `node scripts/test-snapshot-env.mjs`, which builds its own synthetic source, never calls SSH and never reads the managed offsite backup. The live CLI refuses CI use.

The synthetic harness checks original-password/session removal, unchanged profiles/inactive flags, denied external backend traffic, browser role/write behavior, source/archive immutability, failed-refresh preservation and saved-baseline reset/cleanup. Existing synthetic #45 tests remain unchanged and should be preferred for normal CI regressions whenever the defect can be represented with fake data.
