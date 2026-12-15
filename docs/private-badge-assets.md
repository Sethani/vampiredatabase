# Private badge assets

City badges and uploaded badge images are operational files, separate from the source distribution.
The project favicon is original project artwork and remains in source. No private badge download,
private URL or production asset is needed for a fresh public checkout or for CI.

## Storage and compatibility

Set `BADGE_DATA_PATH` to an external directory. Local Dev/Test, legacy production Compose and tunnel
Compose default to `./data/badges`, which is ignored by Git and Docker. API and Nginx mount the same
directory: API writes at `/app/frontend/badges`, while Nginx reads at
`/var/lib/vampiredatabase/badges` through a read-only mount. Browser URLs remain
`/badges/<filename>`. The tag-definition API returns the assigned filename; Nginx serves the
image bytes. Uploads and replacements continue through the authorized application editor. The API
client leaves multipart `Content-Type` to the browser so that its boundary matches the `FormData`.
Synthetic browser tests use their own named volume and synthetic uploads.
No database changes or filename rewrites are required.

The existing VPS already uses `/opt/stacks/vampire-database/data/badges`. Before release, compare the
preserved private recovery copies against that directory; never replace live uploads from an old
source checkout. Leave the existing volume selectors, account permissions and SSH restrictions intact.
No automatic copy from Git is performed during deployment.

For an existing local setup using `frontend/badges`, stop only that owned Dev/Test application,
make a private checksum-verified copy, and explicitly select the existing directory with
`BADGE_DATA_PATH` or migrate it to `data/badges` after comparing all files. Preserve newer uploads and
resolve conflicts instead of overwriting. A clean checkout starts without city images and remains
usable; missing optional assets can be uploaded by an authorized user.

Snapshot reproduction accepts only explicitly captured, checksum-verified private asset inputs.
Working-tree and historical code exports exclude badge files even if an old commit tracked them.
Private asset capture remains a separate approved read-only operation and never runs in CI.

## Distribution and history

Only an empty legacy `frontend/badges/.gitkeep` placeholder is tracked; image contents are ignored
in Git and the whole directory is excluded from Docker contexts. Nginx serves `/badges/` through
an explicit alias outside its checkout-backed HTML tree; missing images return 404, never the SPA
HTML fallback. The separate mount survives Git removing/recreating the legacy badge directory.
A normal Compose deployment recreates web when installing the new mount layout; no data copy,
filename rewrite or manual database change is needed. Snapshot and synthetic browser environments
use the same separate read-only web mount, with private or synthetic assets in their own storage.
Distribution inspection rejects the known removed
image bytes in renamed members, nested archives and earlier image layers. Frontend images are
inspected in both full and frontend CI. Fixtures contain only synthetic image data.

Removing current files does not remove older Git copies. Include historical `frontend/badges/`
paths and any verified renamed copies in the separately reviewed W8 rewrite scope. Refresh the
blob/location inventory at freeze. Do not rewrite shared history, delete evidence or contact Support
without the corresponding approval. Existing snapshots, images and private asset backups remain
private; final publication checks cover historical artifacts and GitHub-managed retained references.

External badge files are not included in PostgreSQL dumps. Preserve their existing operational
storage and a separate private recovery copy; this source change does not install or alter backup
schedules or retention.
