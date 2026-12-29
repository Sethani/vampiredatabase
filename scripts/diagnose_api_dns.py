"""Read-only VPS DNS evidence collection; no recovery, secrets or raw journal export.

Run outside the live checkout if this helper has not been released. Sudo permits
namespace/journal inspection; it does not install a service or change any rules.
"""
import argparse
import collections
import datetime as dt
import ipaddress
import json
import os
from pathlib import Path
import re
import shlex
import subprocess
import time

ROLES = ("api", "db", "backup", "web")
DNS = "127.0.0.11"
PATTERNS = {
    "resolver_start_failure": r"resolver.*start.*fail|resolver.*setup.*fail",
    "resolver_timeout": r"resolver.*(?:timed out|i/o timeout)",
    "iptables_failure": r"(?:iptables|ip table rules).*(?:fail|error)",
    "sandbox_failure": r"(?:sandbox|network namespace|endpoint).*(?:fail|error)",
    "conntrack_full": r"conntrack.*(?:full|dropping)",
    "out_of_memory": r"out of memory|oom-kill|killed process",
}
QUERY = """import socket,json,time
query=bytes.fromhex('1370010000010000000000000264620000010001')
start=time.monotonic()
with socket.socket(socket.AF_INET,socket.SOCK_DGRAM) as sock:
 sock.settimeout(3)
 sock.sendto(query,('127.0.0.11',53))
 try:
  data,_=sock.recvfrom(512)
  result={'response':len(data)>=12 and data[:2]==query[:2], 'rcode':data[3]&15 if len(data)>=12 else None}
 except socket.timeout:result={'response':False,'timeout':True}
result['elapsed_ms']=round((time.monotonic()-start)*1000)
print(json.dumps(result))
"""


def command(args):
    try:
        value = subprocess.run(args, capture_output=True, text=True, errors="replace", timeout=20)
        if len(value.stdout) > 8_000_000:
            return {"status": "oversized"}, ""
        return {"status": "ok" if value.returncode == 0 else "unavailable", "exit": value.returncode}, value.stdout
    except subprocess.TimeoutExpired:
        return {"status": "timeout"}, ""
    except OSError:
        return {"status": "unavailable"}, ""


def nat_ports(text):
    result = {"udp": set(), "tcp": set()}
    for line in text.splitlines():
        try:
            parts = shlex.split(line)
        except ValueError:
            continue
        def field(name):
            return parts[parts.index(name) + 1] if name in parts else None
        if (field("-j") != "DNAT" or field("-d") not in (DNS, DNS + "/32")
                or field("--dport") != "53" or field("-p") not in result):
            continue
        match = re.fullmatch(r"127\.0\.0\.11:(\d{1,5})", field("--to-destination") or "")
        if match and 0 < int(match[1]) <= 65535:
            result[field("-p")].add(int(match[1]))
    return {protocol: sorted(ports) for protocol, ports in result.items()}


def listener_ports(text):
    return sorted({int(port) for port in re.findall(r"127\.0\.0\.11:(\d{1,5})\b", text)
                   if 0 < int(port) <= 65535})


def journal_summary(text):
    counts = collections.Counter()
    first, last = None, None
    entries, matched = 0, 0
    for line in text.splitlines():
        entries += 1
        try:
            entry = json.loads(line)
            message = entry.get("MESSAGE", "")
            if not isinstance(message, str):
                continue
            categories = [name for name, pattern in PATTERNS.items() if re.search(pattern, message, re.I)]
            if not categories and str(entry.get("PRIORITY")) in ("0", "1", "2", "3"):
                categories = ["other_error"]
            for category in categories:
                counts[category] += 1
            matched += bool(categories)
            timestamp = entry.get("__REALTIME_TIMESTAMP", "")
            if categories and isinstance(timestamp, str) and timestamp.isdigit():
                value = int(timestamp)
                first, last = min(first or value, value), max(last or value, value)
        except (ValueError, TypeError, AttributeError):
            counts["unreadable_entry"] += 1
    # Never export MESSAGE, command lines, usernames, URLs or arbitrary log fields.
    return {"entries": entries, "matched_entries": matched, "limit_reached": entries >= 5000,
            "categories": dict(counts), "first_event_us": first, "last_event_us": last}


def namespace(pid):
    prefix = ["nsenter", "--target", str(pid), "--net", "--"]
    status, text = command(prefix + ["iptables-save", "-t", "nat"])
    result = {"nat_access": status, "dns_nat_ports": nat_ports(text)}
    result["listeners"] = {}
    for protocol in ("udp", "tcp"):
        access, raw = command(prefix + ["ss", "-H", "-l", "-n", "-u" if protocol == "udp" else "-t"])
        ports = listener_ports(raw)
        expected = result["dns_nat_ports"][protocol]
        result["listeners"][protocol] = {"access": access, "ports": ports,
            "nat_matches_listener": bool(expected) and set(expected).issubset(ports)
            if access["status"] == status["status"] == "ok" else None}
    access, raw = command(prefix + ["/usr/bin/python3", "-c", QUERY])
    result["direct_dns_access"] = access
    result["direct_dns"] = json.loads(raw) if access["status"] == "ok" else None
    return result


def collect(root, project, since):
    if not re.fullmatch(r"[a-z0-9][a-z0-9_-]{0,62}", project):
        raise ValueError("Invalid project")
    marker = json.loads((root / ".deployed-application.json").read_text())
    sha = marker.get("sha", "")
    if not re.fullmatch(r"[a-f0-9]{40}", sha):
        raise ValueError("Invalid successful deployment identity")
    privileged = os.geteuid() == 0
    result = {"version": 1, "collected_at": dt.datetime.now(dt.timezone.utc).isoformat(),
              "privileged": privileged, "successful_sha": sha, "roles": {}}
    for role in ROLES:
        access, ids = command(["docker", "ps", "-aq", "--filter", "label=com.docker.compose.project=" + project,
                               "--filter", "label=com.docker.compose.service=" + role])
        if access["status"] != "ok" or not re.fullmatch(r"[a-f0-9]{12,64}", ids.strip()):
            raise ValueError("Missing or ambiguous project service")
        access, raw = command(["docker", "inspect", ids.strip()])
        if access["status"] != "ok":
            raise ValueError("Cannot inspect service")
        container = json.loads(raw)[0]
        # Deliberately omit Config.Env, command arguments, full labels and mounts.
        value = {"id": container["Id"], "image": container["Image"], "started": container["State"]["StartedAt"],
                 "restarts": container["RestartCount"], "running": container["State"]["Running"],
                 "dns": {}, "namespace": None}
        for host in ("db", "api"):
            status, text = command(["docker", "exec", container["Id"], "getent", "hosts", host])
            addresses = []
            for line in text.splitlines():
                try:
                    addresses.append(str(ipaddress.ip_address(line.split()[0])))
                except (ValueError, IndexError):
                    pass
            value["dns"][host] = {**status, "addresses": sorted(set(addresses))}
        pid = container["State"]["Pid"]
        if privileged and isinstance(pid, int) and pid > 0:
            value["namespace"] = namespace(pid)
        result["roles"][role] = value
    result["journals"] = {}
    if privileged:
        for unit in ("docker", "tailscaled", "kernel"):
            args = ["journalctl", "--since", since, "-n", "5000", "--no-pager", "-o", "json"]
            args += ["-k"] if unit == "kernel" else ["-u", unit]
            access, text = command(args)
            result["journals"][unit] = {"access": access, **journal_summary(text)}
    return result


def write_report(path, report):
    # Refuse overwrites/symlink outputs; reports stay private, not in Actions artifacts.
    flags = os.O_WRONLY | os.O_CREAT | os.O_EXCL | getattr(os, "O_NOFOLLOW", 0)
    fd = os.open(path, flags, 0o600)
    with os.fdopen(fd, "w", encoding="utf-8") as file:
        if (hasattr(os, "fchown") and os.geteuid() == 0
                and all(os.environ.get(key, "").isdigit() for key in ("SUDO_UID", "SUDO_GID"))):
            os.fchown(file.fileno(), int(os.environ["SUDO_UID"]), int(os.environ["SUDO_GID"]))
        json.dump(report, file, indent=2)


def api_resolves(project):
    access, ids = command(["docker", "ps", "-q", "--filter", "label=com.docker.compose.project=" + project,
                           "--filter", "label=com.docker.compose.service=api"])
    if access["status"] != "ok" or not re.fullmatch(r"[a-f0-9]{12,64}", ids.strip()):
        return None  # Docker unavailable/missing API is not evidence of this DNS fault.
    access, _ = command(["docker", "exec", ids.strip(), "getent", "hosts", "db"])
    if access.get("exit") == 2 or access["status"] == "timeout":
        return False  # Preserve failed/timed-out DNS probes; capture is not a diagnosis or recovery.
    return True if access["status"] == "ok" else None


def watch(root, project, since, output, duration, interval, clock=time.monotonic, pause=time.sleep):
    if not 10 <= interval <= 3600 or not interval <= duration <= 604800:
        raise ValueError("Capture is bounded to seven days with a 10–3600 second polling interval")
    if not re.fullmatch(r"[a-z0-9][a-z0-9_-]{0,62}", project):
        raise ValueError("Invalid project")
    output = Path(output)
    deadline = clock() + duration
    write_report(output, collect(root, project, since))
    # At most two private reports: initial baseline and first confirmed DNS failure.
    # This process has no recovery operation and stops after capture or the deadline.
    while clock() < deadline:
        if api_resolves(project) is False:
            pause(min(2, max(0, deadline - clock())))
            if clock() < deadline and api_resolves(project) is False:
                stamp = dt.datetime.now(dt.timezone.utc).strftime("%Y%m%dT%H%M%SZ")
                target = output.with_name(output.stem + "-dns-failure-" + stamp + ".json")
                report = collect(root, project, since)
                report["trigger"] = "Two consecutive API getent db failures/timeouts; snapshot describes state at capture time."
                write_report(target, report)
                return "captured"
        pause(min(interval, max(0, deadline - clock())))
    return "expired"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path("/opt/stacks/vampire-database"))
    parser.add_argument("--project", default="vampiredatabase-prod")
    parser.add_argument("--since", default="24 hours ago")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--watch", action="store_true", help="Capture baseline and first confirmed API DNS failure; never recover")
    parser.add_argument("--duration", type=int, default=604800, help="Maximum watch seconds, at most seven days")
    parser.add_argument("--interval", type=int, default=60, help="Watch polling interval in seconds")
    args = parser.parse_args()
    if args.watch:
        print("Read-only DNS capture finished: " + watch(args.root.resolve(), args.project, args.since, args.output, args.duration, args.interval))
        return
    report = collect(args.root.resolve(), args.project, args.since)
    write_report(args.output, report)
    print("Read-only DNS report saved; privileged diagnostics: " + str(report["privileged"]))


if __name__ == "__main__":
    try:
        main()
    except Exception:
        raise SystemExit("DNS evidence collection failed; no runtime changes were requested") from None
