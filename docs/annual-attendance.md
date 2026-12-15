# Annual domain attendance (#78)

Open **Events → Annual attendance**. Active authenticated readers use their
existing event/person visibility; no SQL or administrator permission is needed.
Choose a domain and year, or use the previous/next year controls. The default is
the browser's current calendar year and the first available domain; links preserve
the selected domain/year without installation-specific IDs or dates.

Every visible current event in the domain/year is included, including events with
no guest attendance. Columns sort by event date and stable event entity ID, so
same-day events remain distinct. Rows contain only current visible people with at
least one visible current attendance whose status is exactly `guest`. Hosting,
domain membership, hospitality and other attendance statuses do not imply guest
attendance. Historical versions and removed records do not contribute.

Totals count distinct event entity IDs, not duplicate attendance records. Rows
sort by total descending, canonical visible base-information name ascending, then
person entity ID. Missing names use the existing `Person` fallback; duplicate
names remain distinct and link to their own visible person pages. Name fields are
filtered for visibility before the canonical name service runs. Event columns,
row inclusion, totals and pagination counts must not expose hidden records.

The page shows 50 people at a time and 16 event columns at a time, with independent
previous/next controls. The table scrolls within its own bounded region; headers,
person and total columns stay visible. A person's total always covers the entire
selected year, not just the current column window. Empty years and events have
explicit states. Changing filters clears stale results and ignores older requests.

## CSV download

**Download CSV** exports all visible people and all event columns in the selected
domain/year, regardless of the current row page or column window. It uses the
same backend aggregation and permission filtering once rather than merging
independent pages. Downloads use authenticated API requests; tokens never appear
in a URL. UTF-8 with a BOM supports Excel, and records use CRLF line endings.

Columns are `Person ID`, `Person`, `Total`, then one column per event containing
its date, name and entity ID. IDs distinguish same-day events and duplicate names.
Guest cells contain `X`; other cells are blank. All fields are CSV quoted, embedded
quotes/newlines are escaped, and spreadsheet formula prefixes in text are
neutralized. Responses use `Cache-Control: no-store`. The browser never opens or
submits an attendance-edit form to produce a download.

## API

- `GET /api/event/attendance-overview?domainId=<uuid>&year=<year>&page=0&size=50`
  returns `domainId`, `year`, ordered `events` (`entityId`, `name`, `eventDate`),
  and a `people` page. Each row has `entityId`, `displayName`, `total` and sparse
  `attendedEventIds`. Page sizes are 1–100; out-of-range positive pages clamp to
  the last available page. Years are 1–9998, using a half-open calendar-year range.
- `GET /api/event/attendance-overview/csv?domainId=<uuid>&year=<year>` with
  `Accept: text/csv` streams the complete filtered report as an attachment.

Both endpoints require an active authenticated user. Invalid ranges/missing domain
are rejected. A valid unknown domain returns an empty report without revealing
whether inaccessible events exist. Current attendance is fetched in one batch
for the already-visible event IDs. Person and name authorization are evaluated
before row inclusion, totals and pagination; raw enriched participant IDs are not
treated as proof of person visibility. The explicit existing own-person read
exception is preserved. No schema, event, attendance, host or permission writes are
introduced; migration V40 adds only generic EN/NL/DE UI translations.

This feature changes API behavior and the contract, so it requires full CI and the
normal reviewed dev-ben → testing → production route. It does not qualify as a
frontend-only release. Generated contract sources are regenerated and reviewed.

## Validation

Resource tests use isolated PostgreSQL 18 synthetic fixtures for year boundaries,
same-day/empty events, duplicate guests/names, non-guest status, removed events,
historical attendance, hidden/private/inactive people, hidden name fields,
authentication/range errors and unchanged attendance history. CSV tests include
exports exceeding the current page and quoted Unicode/newline/formula cases.

`browser/issue-78.spec.js` exercises a real Reader's report and CSV download without
mutating attendance/hosts, plus a bounded synthetic UI response for large row and
column windows, mobile overflow and empty-year navigation. Use the existing
synthetic browser runner and its role accounts; do not test against Production.
