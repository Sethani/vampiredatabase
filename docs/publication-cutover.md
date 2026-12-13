# Single-repository publication cutover

Keep the repository private until security, privacy, rights and final owner approval are complete.
This runbook prepares the existing repository; it does not authorize shared history updates,
credential changes, deletion, Support contact, checkout replacement or visibility changes.

## W0: developer work inventory before freeze

A successful remote branch synchronization does not prove a developer's local checkout is clean.
Jennifer's remote WIP file is preserved by the reviewed Production-to-dev-jen sync, but her local
checkout may contain unpushed commits, uncommitted changes, stashes, ignored assets and obsolete
sensitive files. Inventory each developer's clones/worktrees and local work with that developer
before treating a frozen graph as complete. Do not inspect a collaborator's computer without access
and authorization, and do not infer local completion from the GitHub branch tip.

Record exact branch tips, unique work and an intended-current-tree manifest in restricted local
storage. Separate legitimate development changes from obsolete private exports/keys, operational
assets, generated/IDE files and credentials. Preserve reviewed source work as a clean branch or
selective patch under the normal approval workflow. Never use a blanket add/copy of an old working
directory to transfer work. Private recovery bundles and raw diagnostics stay outside Git and public
issues; they may contain the original sensitive history and need restricted temporary retention.
Obtain explicit maintainer confirmation that all wanted work is accounted for before the freeze.

Record contributor permission and licensor decisions privately. Original project code is intended
for Apache 2.0 with Commons Clause v1.0, licensor Ben Colijn; third-party licenses remain separate.
City badge images are external private assets, excluded from current source and the rewrite candidate.
See [private badge assets](private-badge-assets.md). Favicon authorship is owner-confirmed.

## W8: final isolated rehearsal

Use one final frozen-graph local mirror after work inventory, clean private source release and the
approved removal scope are ready. Keep the four permanent branches and every legitimate current
development difference. Verify intended safe tree contents, parent relationships, removal of private
imports/signing resources and externalized badges, Git integrity and source/distribution regressions.
Refresh changed ancillary surfaces and prepare the exact leased ref update/cleanup manifest.
Do not reconstruct historical CI attestations, signatures or obsolete application versions.

Prepare a reviewed maintenance settings plan: capture the current rules and App identifiers;
quiesce Actions/deployment triggers during exact ref updates; permit only the approved frozen-ref
rewrite; restore and read back protections immediately afterward. No permanent administrator bypass.
Changing these live settings or refs requires the separate cutover approval.

## W9: private cutover and clean local checkouts

Execute only an approved exact old-to-new named-ref update while both maintainers are frozen.
Keep the existing healthy production application running during Git maintenance. Preserve external
configuration, signing identity, restricted deployment keys, database volumes/selectors, badges,
backup state, SSH/Tailscale/Cloudflare and Compose project identity. Stage fresh VPS code beside the
old checkout; do not reset or replace live external files as part of a clone operation.

Replace both developers' old clones/worktrees with fresh clones after their work is safely captured.
This explicitly includes Jennifer's checkout and its outdated ignored sensitive files. Quarantine
old clones privately until review/acceptance; do not silently delete unpushed work or recovery data.
Reapply only reviewed wanted patches to fresh branches and scan the resulting working tree.
Do not merge/rebase/push old branches or copy the old `.git`, ignored secrets, IDE state or badge
folders into the sanitized graph. Each maintainer confirms fresh-clone use and intended work recovery
before the freeze ends. The owner's separate disposal checkpoint governs old recovery material.

Set a new evidence epoch in the frozen sanitized source before Actions resume. Invalidate old
run/artifact/cache trust even when content matches; do not translate old attestations. Establish a
fresh dedicated-App full baseline and inspected backend artifact under the existing protected-ref
workflow. Retain the actual pre-rewrite runtime attestation honestly until a separately approved
normal deployment of the new revision succeeds. Verify health, exact runtime identity, data/storage,
backups and monitoring; Git maintenance itself requires no application downtime.

Complete only separately authorized ancillary cleanup and narrow Support handoff. Verify retained
old sensitive references through authenticated inspection; a private anonymous 404 is not purge
proof. Confirm effective branch/App/environment controls and public-fork approval at the separately
approved visibility transition. Final publication and temporary-backup disposal remain owner decisions.
