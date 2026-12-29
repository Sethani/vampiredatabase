"""Synthetic only: never contact Production, Healthchecks, Docker, SSH or a database."""
import contextlib
import http.client
import importlib.util
import io
import json
import os
from pathlib import Path
import socket
import ssl
import stat
import subprocess
import sys
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

import availability_monitor as monitor

spec = importlib.util.spec_from_file_location("acceptance", Path(__file__).with_name("availability_acceptance.py"))
acceptance = importlib.util.module_from_spec(spec)
spec.loader.exec_module(acceptance)
URL = "https://hc-ping.com/00000000-0000-0000-0000-000000000001"
OTHER = "https://hc-ping.com/00000000-0000-0000-0000-000000000002"
BODY = json.dumps([{"translationKey": "invented", "language": "EN", "translation": "Synthetic label"}]).encode()
GOOD = {"ok": True, "reason": "ok"}
BAD = {"ok": False, "reason": "http"}


class Response:
    def __init__(self, status=200, body=BODY, headers=None):
        self.status = status
        self.body = body
        self.headers = {"Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store"}
        self.headers.update(headers or {})
        self.reads = []

    def getheader(self, name, default=None):
        return self.headers.get(name, default)

    def read(self, length):
        self.reads.append(length)
        return self.body[:length]


class Connection:
    def __init__(self, response):
        self.response = response
        self.calls = []
        self.closed = False

    def request(self, *args, **kwargs):
        self.calls.append((args, kwargs))

    def getresponse(self):
        return self.response

    def close(self):
        self.closed = True


class AvailabilityTest(unittest.TestCase):
    def setUp(self):
        network = patch.object(socket, "create_connection", side_effect=AssertionError("Unmocked network is forbidden"))
        network.start()
        self.addCleanup(network.stop)
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.state = self.root / "state"
        self.state.mkdir(mode=0o700)
        self.secret = self.secret_file("availability.url", URL)

    def secret_file(self, name, value):
        path = self.root / name
        path.write_text(value, encoding="ascii")
        path.chmod(0o600)
        return path

    def run_cycles(self, outcomes, deliveries=None):
        signals = []
        results = []
        deliveries = iter(deliveries or [True] * 100)
        for index, result in enumerate(outcomes):
            def execute(kind, path=None, decision=None):
                if kind == "probe":
                    return result
                signals.append(decision)
                self.assertEqual(self.secret, path)
                return next(deliveries)
            results.append(monitor.cycle(self.state, self.secret, now=1000 + index * 60, execute=execute))
        return results, signals

    def test_three_failed_cycles_emit_one_down_and_no_success(self):
        results, signals = self.run_cycles([BAD] * 8)
        self.assertEqual(["down"], signals)
        self.assertEqual([0, 0, 0], [r["successes"] for r in results[:3]])
        self.assertEqual(["unknown", "unknown", "down"], [r["status"] for r in results[:3]])

    def test_two_good_cycles_are_required_for_startup_and_recovery(self):
        results, signals = self.run_cycles([GOOD, GOOD, BAD, BAD, BAD, GOOD, BAD, GOOD, GOOD, GOOD])
        self.assertEqual(["up", "down", "up", "up"], signals)
        self.assertEqual("withheld", results[5]["delivery"])
        self.assertEqual("down", results[7]["status"])
        self.assertEqual("up", results[8]["status"])

    def test_transient_failure_does_not_send_fake_success_or_fail(self):
        results, signals = self.run_cycles([GOOD, GOOD, BAD, BAD, GOOD, GOOD])
        self.assertEqual(["up", "up", "up"], signals)
        self.assertTrue(all(r["delivery"] == "withheld" for r in results[2:4]))

    def test_isolated_failures_do_not_starve_qualified_healthy_heartbeats(self):
        outcomes = [GOOD, GOOD] + [BAD, GOOD] * 8
        results, signals = self.run_cycles(outcomes)
        self.assertEqual(["up"] * 9, signals)
        self.assertNotIn("down", [r["status"] for r in results])

    def test_provider_failure_has_bounded_backoff_and_does_not_stop_observation(self):
        results, signals = self.run_cycles([BAD] * 10, [False, False, False, True])
        self.assertEqual(["down"] * 4, signals)
        self.assertEqual("failed", results[2]["delivery"])
        self.assertEqual("withheld", results[4]["delivery"])
        self.assertEqual("sent", results[9]["delivery"])

    def test_stale_success_signal_is_replaced_by_confirmed_failure(self):
        _, signals = self.run_cycles([GOOD, GOOD, BAD, BAD, BAD], [False, True])
        self.assertEqual(["up", "down"], signals)

    def test_recovery_replaces_undelivered_failure(self):
        _, signals = self.run_cycles([BAD, BAD, BAD, GOOD, GOOD], [False, False, True])
        self.assertEqual(["down", "down", "up"], signals)

    def test_restart_reuses_private_state_and_deduplicates_down(self):
        self.run_cycles([BAD] * 3)
        calls = []
        def execute(kind, *args):
            calls.append(kind)
            return BAD
        result = monitor.cycle(self.state, self.secret, now=1180, execute=execute)
        self.assertEqual(["probe"], calls)
        self.assertEqual("down", result["status"])

    def test_long_gap_or_clock_rollback_cannot_join_nonconsecutive_samples(self):
        previous = monitor.empty_state()
        previous, _ = monitor.observe(previous, BAD, 1000)
        previous, _ = monitor.observe(previous, BAD, 1060)
        for now in (100, 2000):
            current, signal = monitor.observe(previous, BAD, now)
            self.assertEqual(1, current["failures"])
            self.assertIsNone(signal)

    def test_state_rejects_unexpected_fields_nan_and_invalid_counts(self):
        variants = [{"credential": URL}, {"last_cycle": float("nan")}, {"successes": True}, {"attempts": 11}]
        for update in variants:
            with self.subTest(update=list(update)), self.assertRaises(monitor.MonitorError):
                monitor.validate_state(dict(monitor.empty_state(), **update))

    def test_corrupt_state_fails_before_network_and_does_not_overwrite_evidence(self):
        file = self.secret_file("state/state.json", "invalid private state")
        with patch.object(monitor, "worker") as worker, self.assertRaises(ValueError):
            monitor.cycle(self.state, self.secret, now=1000, execute=worker)
        worker.assert_not_called()
        self.assertEqual("invalid private state", file.read_text())

    def test_agent_worker_error_sends_no_heartbeat(self):
        with patch.object(monitor, "worker", side_effect=monitor.MonitorError("synthetic")) as execute:
            with self.assertRaises(monitor.MonitorError):
                monitor.cycle(self.state, self.secret, execute=execute)
        self.assertEqual(1, execute.call_count)

    def test_state_is_small_private_and_contains_no_credentials_or_bodies(self):
        self.run_cycles([GOOD, GOOD])
        path = self.state / "state.json"
        text = path.read_text()
        self.assertLess(len(text), 4096)
        for forbidden in (URL, BODY.decode(), "Synthetic label", "hc-ping", "password"):
            self.assertNotIn(forbidden, text)
        if os.name == "posix":
            self.assertEqual(0o600, path.stat().st_mode & 0o777)

    def test_nonregular_credentials_are_rejected_without_blocking(self):
        with self.assertRaises(monitor.MonitorError):
            monitor.credential(self.state)
        if os.name == "posix":
            fifo = self.root / "fifo"
            os.mkfifo(fifo, 0o600)
            with self.assertRaises(monitor.MonitorError):
                monitor.credential(fifo)

    def test_lock_prevents_overlapping_cycles(self):
        with monitor.state_lock(self.state), self.assertRaises(OSError):
            with monitor.state_lock(self.state):
                self.fail("Overlapping lock acquired")

    def test_credentials_reject_nonprivate_or_non_uuid_urls_before_delivery(self):
        for value in ("http://hc-ping.com/x", URL + "/fail", URL + "?secret=x", URL + "\n" + URL,
                      URL.replace("hc-ping.com", "other.invalid")):
            with self.subTest(case=value[-10:]), self.assertRaises(monitor.MonitorError):
                monitor.credential(self.secret_file("invalid.url", value))
        if os.name == "posix":
            self.secret.chmod(0o644)
            with self.assertRaises(monitor.MonitorError):
                monitor.credential(self.secret)

    def test_group_readable_ordinary_handoff_and_state_are_still_rejected(self):
        if os.name != "posix":
            return
        self.secret.chmod(0o440)
        with patch.dict(os.environ, {"CREDENTIALS_DIRECTORY": str(self.root)}):
            with self.assertRaises(monitor.MonitorError):
                monitor.credential(self.secret)
            with self.assertRaises(monitor.MonitorError):
                monitor.private_read(self.secret, 256)

    def test_managed_format_requires_root_exact_mode_fixed_path_and_readonly_mount(self):
        if os.name != "posix":
            return
        path = Path("/run/credentials/vampire-availability.service/healthchecks.url")
        directory = path.parent
        valid = SimpleNamespace(st_uid=0, st_mode=stat.S_IFREG | 0o440)
        safe_directory = SimpleNamespace(st_uid=0, st_mode=stat.S_IFDIR | 0o750)
        with patch.dict(os.environ, {"CREDENTIALS_DIRECTORY": str(directory)}), \
             patch.object(Path, "resolve", return_value=directory), \
             patch.object(Path, "stat", return_value=safe_directory), \
             patch.object(os, "fstatvfs", return_value=SimpleNamespace(f_flag=os.ST_RDONLY)) as filesystem:
            self.assertTrue(monitor.managed_credential(path, valid, 123))
            for mode in (0o444, 0o460, 0o640, 0o660):
                self.assertFalse(monitor.managed_credential(path, SimpleNamespace(st_uid=0, st_mode=stat.S_IFREG | mode), 123))
            self.assertFalse(monitor.managed_credential(path, SimpleNamespace(st_uid=9999, st_mode=valid.st_mode), 123))
            self.assertFalse(monitor.managed_credential(directory/'other.url', valid, 123))
            self.assertFalse(monitor.managed_credential(Path('/tmp/healthchecks.url'), valid, 123))
            filesystem.return_value = SimpleNamespace(f_flag=0)
            self.assertFalse(monitor.managed_credential(path, valid, 123))

    def test_managed_format_rejects_directory_redirection_and_write_access(self):
        if os.name != "posix":
            return
        path = Path('/run/credentials/vampire-availability.service/healthchecks.url')
        value = SimpleNamespace(st_uid=0, st_mode=stat.S_IFREG | 0o440)
        with patch.dict(os.environ, {'CREDENTIALS_DIRECTORY':str(path.parent)}), \
             patch.object(Path, 'resolve', return_value=Path('/tmp/redirect')):
            self.assertFalse(monitor.managed_credential(path, value, 123))
        for owner, mode in ((0,0o777),(9999,0o750)):
            with patch.dict(os.environ, {'CREDENTIALS_DIRECTORY':str(path.parent)}), \
                 patch.object(Path, 'resolve', return_value=path.parent), \
                 patch.object(Path, 'stat', return_value=SimpleNamespace(st_uid=owner,st_mode=stat.S_IFDIR|mode)):
                self.assertFalse(monitor.managed_credential(path, value, 123))

    def test_real_readonly_managed_credential_fixture_when_supplied(self):
        fixture = os.environ.get("VD_TEST_MANAGED_CREDENTIAL")
        if not fixture:
            return  # Exercised in the isolated local read-only Linux fixture image.
        path = Path(fixture)
        self.assertNotEqual(0, os.geteuid())
        self.assertEqual(0, path.stat().st_uid)
        self.assertEqual(0o440, stat.S_IMODE(path.stat().st_mode))
        self.assertEqual(36, len(monitor.credential(path)))
        with self.assertRaises(monitor.MonitorError):
            monitor.private_read(path, 256)
        with patch.dict(os.environ, {"CREDENTIALS_DIRECTORY": "/tmp"}):
            with self.assertRaises(monitor.MonitorError):
                monitor.credential(path)

    def test_symlink_inputs_and_state_are_rejected(self):
        if os.name == "nt":
            return  # Linux execution additionally validates symlink protections.
        link = self.root / "link.url"
        link.symlink_to(self.secret)
        with self.assertRaises((OSError, monitor.MonitorError)):
            monitor.credential(link)
        (self.state / "state.json").symlink_to(self.secret)
        with self.assertRaises(monitor.MonitorError):
            monitor.save_state(self.state, monitor.empty_state())

    def test_probe_checks_both_database_endpoints_not_static_health(self):
        calls = []
        result = monitor.public_probe(lambda page: calls.append(page) or GOOD)
        self.assertEqual(GOOD, result)
        self.assertEqual(["global", "login"], calls)
        self.assertEqual(BAD, monitor.public_probe(lambda page: BAD))

    def test_http_request_has_fixed_origin_no_credentials_and_cache_buster(self):
        response = Response()
        connection = Connection(response)
        with patch.object(monitor.http.client, "HTTPSConnection") as _unused:
            result = monitor.fetch_page("global", connection=lambda host, **kw: self.fixed_connection(host, kw, connection))
        self.assertEqual(GOOD, result)
        args, kwargs = connection.calls[0]
        self.assertEqual("GET", args[0])
        self.assertIn("/translations/global?language=EN&availability_probe=", args[1])
        self.assertNotIn("Authorization", kwargs["headers"])
        self.assertEqual([monitor.MAX_BODY + 1], response.reads)
        self.assertTrue(connection.closed)

    def fixed_connection(self, host, kwargs, connection):
        self.assertEqual(monitor.PUBLIC_HOST, host)
        self.assertTrue(kwargs["context"].check_hostname)
        self.assertEqual(ssl.CERT_REQUIRED, kwargs["context"].verify_mode)
        self.assertEqual(5, kwargs["timeout"])
        return connection

    def test_non_success_status_html_redirect_and_bad_cache_fail(self):
        cases = [(Response(status=s), "http") for s in (301, 302, 401, 403, 429, 500, 503)]
        cases += [(Response(headers={"Content-Type": "text/html"}), "content_type"),
                  (Response(headers={"Cache-Control": "max-age=300"}), "cache"),
                  (Response(headers={"Age": "5"}), "cache"),
                  (Response(headers={"Age": "invalid"}), "cache"),
                  (Response(headers={"CF-Cache-Status": "HIT"}), "cache")]
        for response, reason in cases:
            with self.subTest(reason=reason, status=response.status):
                client = Connection(response)
                self.assertEqual({"ok": False, "reason": reason}, monitor.fetch_page("login", lambda *a, **k: client))
                self.assertTrue(client.closed)

    def test_bad_empty_wrong_schema_and_oversized_json_fail(self):
        for body in (b"[]", b"{}", b"not json", b"[null]", b"[{\"translationKey\":\"x\"}]", b"\xff", b"A" * (monitor.MAX_BODY + 1)):
            with self.subTest(length=len(body)):
                result = monitor.fetch_page("login", lambda *a, **k: Connection(Response(body=body)))
                self.assertEqual({"ok": False, "reason": "payload"}, result)
        self.assertFalse(monitor.valid_payload(BODY.replace(b'"EN"', b'"DE"')))
        response = Response(headers={"Content-Length": str(monitor.MAX_BODY + 1)})
        self.assertFalse(monitor.fetch_page("login", lambda *a, **k: Connection(response))["ok"])
        self.assertEqual([], response.reads)

    def test_public_transport_failures_are_safe_categories(self):
        for error, reason in ((TimeoutError("PRIVATE"), "timeout"), (socket.gaierror("PRIVATE"), "dns"),
                              (ssl.SSLError("PRIVATE"), "tls"), (OSError("PRIVATE"), "network"),
                              (http.client.BadStatusLine("PRIVATE"), "network")):
            with self.subTest(reason=reason):
                def fetch(page):
                    raise error
                result = monitor.public_probe(fetch)
                self.assertEqual({"ok": False, "reason": reason}, result)
                self.assertNotIn("PRIVATE", json.dumps(result))

    def test_heartbeat_post_has_no_body_or_redirect_and_validates_tls(self):
        for status in (200, 302, 500):
            client = Connection(Response(status=status))
            def factory(host, **kwargs):
                self.assertEqual("hc-ping.com", host)
                self.assertTrue(kwargs["context"].check_hostname)
                return client
            self.assertEqual(status == 200, monitor.ping(self.secret, "down", factory))
            args, kwargs = client.calls[0]
            self.assertEqual("POST", args[0])
            self.assertTrue(args[1].endswith("/fail"))
            self.assertEqual(b"", kwargs["body"])
            self.assertEqual([], client.response.reads)
            self.assertTrue(client.closed)

    def test_worker_deadline_covers_dns_and_transport_without_secret_arguments(self):
        for kind, expected in (("probe", {"ok": False, "reason": "timeout"}), ("ping", False)):
            def run(args, **kwargs):
                self.assertNotIn(URL, " ".join(args))
                self.assertNotIn("env", kwargs)
                self.assertEqual(monitor.PROBE_BUDGET if kind == "probe" else monitor.PING_BUDGET, kwargs["timeout"])
                raise subprocess.TimeoutExpired("synthetic", kwargs["timeout"])
            self.assertEqual(expected, monitor.worker(kind, self.secret, "up", run))

    def test_broken_or_untrusted_worker_cannot_claim_success(self):
        for output in (b"not json", b'{}', b'{"ok":true,"reason":"http"}',
                       json.dumps(dict(GOOD, private=URL)).encode(), b"true"):
            def run(*a, **k):
                return subprocess.CompletedProcess([], 0, output, b"PRIVATE")
            with self.subTest(length=len(output)), self.assertRaises(monitor.MonitorError):
                monitor.worker("probe", run=run)

    def test_real_child_timeout_is_reaped_without_a_success_signal(self):
        def delayed_worker(args, **kwargs):
            kwargs["timeout"] = 0.1
            return subprocess.run([sys.executable, "-I", "-c", "import time; time.sleep(30)"], **kwargs)
        self.assertEqual({"ok": False, "reason": "timeout"}, monitor.worker("probe", run=delayed_worker))

    def test_command_error_output_does_not_expose_credential_contents(self):
        secret = self.secret_file("bad.url", "PRIVATE_SENTINEL_NOT_A_URL")
        result = subprocess.run([sys.executable, "-I", "-B", str(Path(monitor.__file__).resolve()),
                                 "--state-directory", str(self.state), "--credential-file", str(secret)],
                                capture_output=True, timeout=5,
                                creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0) if os.name == "nt" else 0)
        self.assertEqual(1, result.returncode)
        self.assertNotIn(b"PRIVATE_SENTINEL", result.stdout + result.stderr)
        self.assertNotIn(b"Traceback", result.stderr)

    def test_public_probe_worker_needs_no_secret(self):
        output = io.StringIO()
        with patch.object(monitor, "public_probe", return_value=GOOD), contextlib.redirect_stdout(output):
            self.assertEqual(0, monitor.main(["--worker", "probe"]))
        self.assertEqual(GOOD, json.loads(output.getvalue()))

    def test_expected_application_failure_does_not_fail_agent_command(self):
        with patch.object(monitor, "cycle", return_value={"status": "down", "delivery": "sent"}), contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(0, monitor.main(["--state-directory", str(self.state), "--credential-file", str(self.secret)]))

    def test_temporary_notification_test_refuses_live_check_before_network(self):
        with patch.object(acceptance.monitor, "worker") as execute, self.assertRaises(acceptance.monitor.MonitorError):
            acceptance.acceptance(self.secret, self.secret, [], "down", execute)
        execute.assert_not_called()
        temporary = self.secret_file("acceptance.url", OTHER)
        protected = self.secret_file("backup.url", OTHER)
        with self.assertRaises(acceptance.monitor.MonitorError):
            acceptance.acceptance(temporary, self.secret, [protected], "up", lambda *a: self.fail("Protected check used"))

    def test_temporary_notification_test_is_explicitly_not_app_acceptance(self):
        temporary = self.secret_file("acceptance.url", OTHER)
        calls = []
        result = acceptance.acceptance(temporary, self.secret, [], "down", lambda *args: calls.append(args) or True)
        self.assertFalse(result["application_availability_tested"])
        self.assertEqual(("ping", temporary, "down"), calls[0])

    def test_systemd_units_isolate_credentials_and_leave_other_services_alone(self):
        root = Path(__file__).resolve().parents[1]
        unit = (root / "ops/availability/vampire-availability.service").read_text()
        timer = (root / "ops/availability/vampire-availability.timer").read_text()
        for expected in ("DynamicUser=yes", "StateDirectoryMode=0700", "LoadCredential=healthchecks.url:",
                         "NoNewPrivileges=yes", "ProtectSystem=strict", "ProtectHome=yes", "TimeoutStartSec=40s",
                         "CapabilityBoundingSet=", "KillMode=control-group", "InaccessiblePaths="):
            self.assertIn(expected, unit)
        for forbidden in ("SupplementaryGroups=docker", "Requires=docker", "EnvironmentFile=", "Restart=always",
                          "recover-api", "--apply", "https://hc-ping.com/"):
            self.assertNotIn(forbidden, unit)
        self.assertIn("OnUnitActiveSec=60s", timer)
        self.assertNotIn("RemainAfterExit=yes", unit)


if __name__ == "__main__":
    unittest.main()
