import json
import os
from pathlib import Path
import stat
import subprocess
import tempfile
import unittest
from unittest.mock import patch

import diagnose_api_dns as dns


class DiagnosticsTest(unittest.TestCase):
    def test_watch_captures_two_reports_then_stops_without_recovery(self):
        now, reports = [0], []
        def pause(seconds):
            now[0] += seconds
        with patch.object(dns, "collect", return_value={"privileged": True}) as collect, \
             patch.object(dns, "write_report", side_effect=lambda path, value: reports.append((path, dict(value)))), \
             patch.object(dns, "api_resolves", side_effect=[False, False]):
            outcome = dns.watch(Path("/unused"), "test-project", "24 hours ago", Path("capture.json"),
                                30, 10, clock=lambda: now[0], pause=pause)
        self.assertEqual("captured", outcome)
        self.assertEqual(2, collect.call_count)
        self.assertEqual(2, len(reports))
        self.assertEqual(Path("capture.json"), reports[0][0])
        self.assertIn("-dns-failure-", reports[1][0].name)
        self.assertIn("trigger", reports[1][1])

    def test_watch_expires_on_healthy_unknown_or_unconfirmed_failure(self):
        now, reports = [0], []
        with patch.object(dns, "collect", return_value={}) as collect, \
             patch.object(dns, "write_report", side_effect=lambda *args: reports.append(args)), \
             patch.object(dns, "api_resolves", side_effect=[True, None, False, True]):
            outcome = dns.watch(Path("/unused"), "test-project", "24 hours ago", Path("capture.json"),
                                30, 10, clock=lambda: now[0], pause=lambda seconds: now.__setitem__(0, now[0] + seconds))
        self.assertEqual("expired", outcome)
        self.assertEqual(30, now[0])
        self.assertEqual(1, collect.call_count)
        self.assertEqual(1, len(reports))
        with patch.object(dns, "collect") as collect:
            for duration, interval in ((604801, 60), (30, 0), (10, 60)):
                with self.assertRaises(ValueError):
                    dns.watch(Path("/unused"), "test-project", "24 hours ago", Path("capture.json"), duration, interval)
            collect.assert_not_called()

    def test_probe_distinguishes_dns_failure_timeout_and_unavailable_docker(self):
        identifier = "a" * 64
        for result, expected in (({"status": "unavailable", "exit": 2}, False),
                                 ({"status": "timeout"}, False), ({"status": "unavailable", "exit": 1}, None),
                                 ({"status": "ok", "exit": 0}, True)):
            with self.subTest(result=result), patch.object(dns, "command", side_effect=[({"status": "ok"}, identifier), (result, "")]):
                self.assertIs(expected, dns.api_resolves("test-project"))
        with patch.object(dns, "command", return_value=({"status": "unavailable"}, "")):
            self.assertIsNone(dns.api_resolves("test-project"))
        with patch.object(dns.subprocess, "run", side_effect=subprocess.TimeoutExpired("synthetic-command", 20)):
            self.assertEqual(({"status": "timeout"}, ""), dns.command(["synthetic-command"]))

    def test_namespace_rules_only_select_actual_docker_dns_targets(self):
        rules = """-A DOCKER_OUTPUT -d 127.0.0.11/32 -p udp --dport 53 -j DNAT --to-destination 127.0.0.11:40001
-A DOCKER_OUTPUT -d 127.0.0.11/32 -p tcp --dport 53 -j DNAT --to-destination 127.0.0.11:40002
-A OTHER -d 192.0.2.1/32 -p udp --dport 53 -j DNAT --to-destination 127.0.0.11:9000
-A OTHER -d 127.0.0.11/32 -p udp --dport 80 -j DNAT --to-destination 127.0.0.11:9001
-A OTHER -d 127.0.0.11/32 -p udp --dport 53 -j DNAT --to-destination 192.0.2.1:9002
malformed 'line
"""
        self.assertEqual({"udp": [40001], "tcp": [40002]}, dns.nat_ports(rules))
        self.assertEqual([40001], dns.listener_ports("UNCONN 0 0 127.0.0.11:40001 0.0.0.0:*\n127.0.0.1:9000"))

    def test_missing_or_mismatched_listeners_are_explicit_without_changing_rules(self):
        calls = []
        def fake(args):
            calls.append(args)
            if "iptables-save" in args:
                return {"status": "ok"}, "-A DOCKER_OUTPUT -d 127.0.0.11/32 -p udp --dport 53 -j DNAT --to-destination 127.0.0.11:40001"
            if "ss" in args:
                return {"status": "ok"}, "UNCONN 0 0 127.0.0.11:49999 0.0.0.0:*"
            return {"status": "unavailable"}, ""
        with patch.object(dns, "command", side_effect=fake):
            result = dns.namespace(1234)
        self.assertFalse(result["listeners"]["udp"]["nat_matches_listener"])
        self.assertFalse(result["listeners"]["tcp"]["nat_matches_listener"])
        self.assertIsNone(result["direct_dns"])
        self.assertTrue(all(call[:5] == ["nsenter", "--target", "1234", "--net", "--"] for call in calls))
        self.assertTrue(all(call[5] in ("ss", "iptables-save", "/usr/bin/python3") for call in calls))

    def test_journal_export_contains_categories_not_messages_or_private_fields(self):
        rows = [
            {"MESSAGE": "[resolver] i/o timeout private-token=DO_NOT_EXPORT", "__REALTIME_TIMESTAMP": "123", "PRIORITY": "3"},
            {"MESSAGE": "iptables failed for user@example.invalid", "__REALTIME_TIMESTAMP": "456"},
            {"MESSAGE": "unexpected SECRET unrelated failure", "PRIORITY": "3"},
            {"MESSAGE": ["not a string"]},
        ]
        value = dns.journal_summary("\n".join(json.dumps(row) for row in rows) + "\ninvalid JSON")
        self.assertEqual({"resolver_timeout": 1, "iptables_failure": 1, "other_error": 1, "unreadable_entry": 1}, value["categories"])
        self.assertEqual(123, value["first_event_us"])
        self.assertEqual(456, value["last_event_us"])
        for secret in ("DO_NOT_EXPORT", "user@example.invalid", "SECRET", "MESSAGE"):
            self.assertNotIn(secret, json.dumps(value))

    def test_unprivileged_collection_is_bounded_and_excludes_environment_and_commands(self):
        ids = {role: str(index) * 64 for index, role in enumerate(dns.ROLES, 1)}
        calls = []
        def fake(args):
            calls.append(args)
            if args[:2] == ["docker", "ps"]:
                return {"status": "ok"}, ids[args[-1].split("=")[-1]]
            if args[:2] == ["docker", "inspect"]:
                return {"status": "ok"}, json.dumps([{"Id": args[2], "Image": "sha256:" + "a" * 64,
                    "State": {"Pid": 1234, "Running": True, "StartedAt": "2026-12-19T10:00:00Z"}, "RestartCount": 0,
                    "Config": {"Env": ["PASSWORD=DO_NOT_EXPORT"], "Cmd": ["DO_NOT_EXPORT"]}}])
            if args[:2] == ["docker", "exec"]:
                return {"status": "ok"}, "192.0.2.10 db"
            raise AssertionError("Unexpected operation")
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / ".deployed-application.json").write_text(json.dumps({"sha": "a" * 40, "release": {"private": "DO_NOT_EXPORT"}}))
            with patch.object(dns.os, "geteuid", return_value=1000, create=True), patch.object(dns, "command", side_effect=fake):
                result = dns.collect(root, "test-project", "24 hours ago")
        self.assertFalse(result["privileged"])
        self.assertEqual({}, result["journals"])
        self.assertTrue(all(value["namespace"] is None for value in result["roles"].values()))
        self.assertNotIn("DO_NOT_EXPORT", json.dumps(result))
        self.assertTrue(all(call[:2] in (["docker", "ps"], ["docker", "inspect"], ["docker", "exec"]) for call in calls))
        self.assertTrue(all(call[3:5] == ["getent", "hosts"] for call in calls if call[1] == "exec"))

    def test_report_refuses_overwrite_and_symlink_outputs(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "report.json"
            dns.write_report(path, {"test": True})
            before = path.read_bytes()
            with self.assertRaises(FileExistsError):
                dns.write_report(path, {"overwrite": True})
            self.assertEqual(before, path.read_bytes())
            if os.name == "posix":
                self.assertEqual(0o600, stat.S_IMODE(path.stat().st_mode))
                link = Path(directory) / "link.json"
                link.symlink_to(path)
                with self.assertRaises(FileExistsError):
                    dns.write_report(link, {})
                self.assertEqual(before, path.read_bytes())


if __name__ == "__main__":
    unittest.main()
