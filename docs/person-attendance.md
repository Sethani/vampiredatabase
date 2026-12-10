# Person event attendance (#65)

The Events section on a person detail page lists visible hosted events and events with a current attendance record. An event appears once even when the person both hosts and attends it. Event visibility and person access are checked independently; attendance does not grant access to a hidden event.

Keepers and Admins can select a visible event, register/unregister the person as a guest, and change hospitality approval and its comment. Reader/Writer accounts can view accessible attendance but cannot edit it. Hosting remains a separate event relationship. Existing stored participant statuses are preserved when hospitality changes; new attendance uses the existing `guest` status.

## API

- `GET /api/event/person/{personId}` returns enriched visible hosted/attended events after checking person access. The existing host-only route remains available.
- `PUT /api/event/{id}/attendance/{personId}` changes only the named person's attendance. The body requires `attending` (boolean), with `hospitalityGranted` and optional `hospitalityComment`. A false attending value unregisters the person; the response is the updated enriched event.

Writes require an active Keeper/Admin and access to both event and person. The event row is locked during the single-person transaction to serialize concurrent person-page registrations. Repeated identical submissions do not add versions. Updates and removal use the existing metadata/history/rollback model and never replace the whole guest list or change the event host. The existing event editor reads/writes the same participant records.

V38 adds person-page translations in English, Dutch and German and preserves existing custom translations; it does not change attendance storage or reference semantics.

## Verification

Run `mvn -B -ntp -DskipITs=false verify` and `npm run browser:test`. EventResource integration tests cover non-host attendance, both editing directions, other guests/host preservation, history, concurrent duplicate prevention, visibility, invalid requests and Reader/Writer denial. `browser/issue-65.spec.js` exercises the person form, event editor, reload, removal and read-only profiles in the isolated synthetic environment.
