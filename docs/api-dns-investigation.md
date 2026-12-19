# Recurring API DNS failure (#150)

Service was restored on 19 December with the approved exact-image API-only recovery.
The deployed revision, image and successful attestation stayed unchanged. PostgreSQL
and the other services kept their existing containers and storage. This restored
service; it did not establish the original trigger or prevent a recurrence.

Before recovery, only API failed to resolve `db` and `api`. The other containers
resolved both aliases, while API could connect directly to PostgreSQL by IP. A valid
DNS query to `127.0.0.11` in API received no response. This rules out a PostgreSQL
outage and identifies a failure in API's embedded-DNS/namespace path. It does not
identify whether the resolver listener, namespace NAT rules or another component
caused it. The failed namespace was removed by recovery, so its original rules
cannot now be reconstructed from the healthy replacement.

Read-only package history and systemd state show no Docker/containerd/Tailscale
package update after the 8 December installation and no Docker restart since then.
The observed host uses Docker 29.10.1 and Debian 13. Older upstream reports with
similar symptoms are hypotheses, not evidence that this host has the same bug.
Unprivileged journal access does not establish that the protected logs are empty.

## Collecting evidence

`scripts/diagnose_api_dns.py` is a standalone standard-library collector. It can be
staged outside the live checkout before the next release. It does not restart,
recreate, build or pull containers, change firewall/network rules, alter Docker
configuration, install a timer or update the deployment marker. It creates only
the explicitly named new report and refuses to overwrite an existing report or
follow its final symlink.

Run without sudo for container identities and DNS resolution from API, database,
backup and web. Sudo additionally permits reading each container's network namespace
with `iptables-save` and `ss`, comparing Docker DNS NAT target ports with actual
listeners, and issuing a bounded direct DNS query. It also reads Docker, Tailscale
and kernel journal events, exporting only fixed error categories, counts and times.
No credentials, container environment/command, raw journal messages, SQL data or
image contents are written to the report. Protected information stays on the VPS.

Example in the owner's existing VPS SSH session after reviewing the staged helper:

```sh
sudo python3 /home/sethani/.local/share/vampire-dns-investigation/diagnose_api_dns.py \
  --since '2026-12-19 00:00:00 UTC' \
  --output /home/sethani/.local/share/vampire-dns-investigation/root-report-20261219.json
```

The output directory must already exist and be private. Reports use mode 0600;
when invoked by sudo, the new report is assigned to the invoking account so the
owner can inspect it without making it public. Use a new filename for another
capture. Namespace inspection needs host privilege; do not work around that with
privileged diagnostic containers or by exposing the Docker socket.

Capture a healthy reference now and, if the fault recurs, capture again **before**
recreating API when operationally practical. Recovery should not wait for prolonged
diagnostics during an urgent outage. Compare UDP/TCP NAT targets and listener ports,
direct DNS response, service identity and journal categories. Missing evidence is
reported as unavailable, not as proof that no fault exists.

## Next decision

The privileged post-recovery reference captured on 19 December shows matching UDP
and TCP DNS NAT/listener ports for all four containers. Direct API DNS succeeds
with rcode 0 in about 5 ms. The report's journal category summaries contain no
matching errors. This is a healthy reference, not an explanation of the removed
failed namespace. New collector reports also record journal entry counts to
distinguish no entries from entries without matching errors.

The optional `--watch` mode prepares evidence for a recurrence. It writes one
initial reference and polls API's `getent hosts db` once a minute. Two consecutive
failures/timeouts trigger one full namespace/journal snapshot, then the watcher
exits. It also exits after at most seven days. Docker unavailability or a missing
API is reported as unknown, not assumed to be the observed DNS fault. A captured
probe failure is evidence for analysis, not a claim that the original fault was
reproduced. There are at most two new mode-0600 reports, with no overwrite.

Starting a background watcher needs a separate owner-approved operational action.
A temporary transient systemd unit can run a root-owned reviewed copy, bounded
by both the watch deadline and RuntimeMaxSec, without enabling a permanent timer
or surviving reboot. Do not execute a user-writable collector in a root service.
The watcher does not recover anything, restart any container or change firewall,
DNS, secrets, source, image or attestation. Do not enable automatic recovery until
the evidence and its separate authorization have been reviewed.

Inspect the privileged report before proposing a permanent change. Keep API DNS
failure distinct from database failure or authentication rejection. Any engine
upgrade, firewall change, automatic recovery service or infrastructure activation
needs its own reviewed scope and owner approval. Do not change JDBC to an observed
container IP, publish PostgreSQL beyond loopback or replace Docker service-name
resolution with public DNS as a speculative workaround.

Validate the collector locally with:

```text
python -B -m unittest discover -s scripts -p 'test_ci_dns_diagnostics.py' -v
```

The tests cover DNS namespace rule/listener mismatches, private-message exclusion,
strictly read-only command scope and safe report creation. They do not reproduce
the unknown original Docker failure. No hosted CI or application rebuild is needed
to run these tests or collect evidence.
