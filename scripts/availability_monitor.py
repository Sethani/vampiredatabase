"""Public database-backed availability observer; no Docker, SQL, SSH or recovery.

Network operations run in bounded child processes. Credentials, response bodies
and raw exceptions must never enter output, state, argv or environment variables.
"""
import argparse
import contextlib
import http.client
import json
import math
import os
from pathlib import Path
import re
import socket
import ssl
import stat
import subprocess
import sys
import tempfile
import time
import uuid

PUBLIC_HOST = "tantalum.sethani.nl"
PROVIDER_HOST = "hc-ping.com"
PAGES = ("global", "login")
MAX_BODY = 1024 * 1024
PROBE_BUDGET = 15
PING_BUDGET = 7
FAILURES = 3
SUCCESSES = 2
MAX_GAP = 150
REASONS = {"ok", "timeout", "dns", "tls", "network", "http", "content_type", "cache", "payload", "worker"}


class MonitorError(ValueError):
    """Only a generic public error is printed at the command boundary."""


def managed_credential(path, info, fd):
    """Accept systemd's root-owned 0440 copy only in its read-only credential mount.

    This does not broaden access: the kernel must already permit this process to
    open the file. Ordinary handoff/state files retain owner-only validation.
    """
    if os.name != "posix" or info.st_uid != 0 or stat.S_IMODE(info.st_mode) != 0o440:
        return False
    directory = Path(os.environ.get("CREDENTIALS_DIRECTORY", ""))
    path = Path(path)
    if (not directory.is_absolute() or path.parent != directory or path.name != "healthchecks.url"
            or directory.parent != Path("/run/credentials")
            or directory.name not in ("vampire-availability.service", "vampire-availability-diagnostic.service")):
        return False
    try:
        if directory.resolve(strict=True) != directory:
            return False
        parent = directory.parent.stat()
        current = directory.stat()
        return (parent.st_uid == 0 and not parent.st_mode & 0o022
                and current.st_uid in (0, os.geteuid()) and not current.st_mode & 0o022
                and bool(os.fstatvfs(fd).f_flag & os.ST_RDONLY))
    except OSError:
        return False


def private_read(path, limit, *, systemd_credential=False):
    original = Path(path).lstat()
    if not stat.S_ISREG(original.st_mode):
        raise MonitorError("Redirected or nonregular input")
    flags = os.O_RDONLY | getattr(os, "O_NOFOLLOW", 0) | getattr(os, "O_NONBLOCK", 0) | getattr(os, "O_BINARY", 0)
    fd = os.open(path, flags)
    with os.fdopen(fd, "rb") as stream:
        info = os.fstat(stream.fileno())
        if (info.st_dev, info.st_ino) != (original.st_dev, original.st_ino):
            raise MonitorError("Input changed during open")
        if not stat.S_ISREG(info.st_mode) or info.st_size > limit:
            raise MonitorError("Unsafe input")
        if (os.name == "posix" and info.st_mode & 0o077
                and not (systemd_credential and managed_credential(path, info, stream.fileno()))):
            raise MonitorError("Input permissions too broad")
        data = stream.read(limit + 1)
    if len(data) > limit:
        raise MonitorError("Oversized input")
    return data


def credential(path):
    value = private_read(path, 256, systemd_credential=True).decode("ascii").strip()
    if not re.fullmatch(r"https://hc-ping\.com/[a-fA-F0-9]{8}(?:-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}", value):
        raise MonitorError("Invalid credential")
    return value.rsplit("/", 1)[1].lower()


def valid_payload(body):
    try:
        rows = json.loads(body.decode("utf-8"))
        return (isinstance(rows, list) and 0 < len(rows) <= 5000
                and all(isinstance(row, dict)
                        and isinstance(row.get("translationKey"), str)
                        and 0 < len(row["translationKey"]) <= 1024
                        and row.get("language") == "EN"
                        and isinstance(row.get("translation"), str)
                        and len(row["translation"]) <= 16384 for row in rows))
    except (ValueError, UnicodeError, RecursionError):
        return False


def fetch_page(page, connection=http.client.HTTPSConnection):
    if page not in PAGES:
        raise MonitorError("Unapproved endpoint")
    client = connection(PUBLIC_HOST, timeout=5, context=ssl.create_default_context())
    try:
        client.request("GET", "/api/references/site-elements/translations/" + page
                       + "?language=EN&availability_probe=" + uuid.uuid4().hex,
                       headers={"Accept": "application/json", "Accept-Encoding": "identity",
                                "Cache-Control": "no-cache, no-store", "User-Agent": "VampireDatabase-Availability/1"})
        response = client.getresponse()
        if response.status != 200:
            return {"ok": False, "reason": "http"}
        if response.getheader("Content-Type", "").split(";", 1)[0].strip().lower() != "application/json":
            return {"ok": False, "reason": "content_type"}
        directives = {part.strip().lower() for part in response.getheader("Cache-Control", "").split(",")}
        age = response.getheader("Age", "0").strip()
        if ("no-store" not in directives or not age.isdigit() or len(age) > 12 or int(age) != 0
                or response.getheader("CF-Cache-Status", "").upper() in {"HIT", "STALE", "UPDATING"}):
            return {"ok": False, "reason": "cache"}
        if response.getheader("Content-Encoding", "identity").lower() != "identity":
            return {"ok": False, "reason": "payload"}
        length = response.getheader("Content-Length")
        if length is not None and (not length.isdigit() or len(length) > 10 or int(length) > MAX_BODY):
            return {"ok": False, "reason": "payload"}
        body = response.read(MAX_BODY + 1)
        good = len(body) <= MAX_BODY and valid_payload(body)
        return {"ok": good, "reason": "ok" if good else "payload"}
    finally:
        client.close()


def public_probe(fetch=fetch_page):
    try:
        for page in PAGES:
            result = fetch(page)
            if not result["ok"]:
                return result
        return {"ok": True, "reason": "ok"}
    except (TimeoutError, socket.timeout):
        return {"ok": False, "reason": "timeout"}
    except socket.gaierror:
        return {"ok": False, "reason": "dns"}
    except ssl.SSLError:
        return {"ok": False, "reason": "tls"}
    except (OSError, http.client.HTTPException):
        return {"ok": False, "reason": "network"}


def ping(path, decision, connection=http.client.HTTPSConnection):
    if decision not in ("up", "down"):
        raise MonitorError("Unapproved signal")
    identifier = credential(path)
    client = connection(PROVIDER_HOST, timeout=5, context=ssl.create_default_context())
    try:
        client.request("POST", "/" + identifier + ("/fail" if decision == "down" else ""),
                       body=b"", headers={"Content-Length": "0", "User-Agent": "VampireDatabase-Availability/1"})
        return client.getresponse().status == 200
    except (OSError, http.client.HTTPException):
        return False
    finally:
        client.close()


def worker(kind, credential_file=None, decision=None, run=subprocess.run):
    args = [sys.executable, "-I", "-B", str(Path(__file__).resolve()), "--worker", kind]
    if kind == "ping":
        args += ["--credential-file", str(credential_file), "--decision", decision]
    try:
        result = run(args, capture_output=True, timeout=PROBE_BUDGET if kind == "probe" else PING_BUDGET,
                     creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0) if os.name == "nt" else 0)
        if result.returncode or len(result.stdout) > 1024:
            raise MonitorError("Worker failed")
        value = json.loads(result.stdout)
        if kind == "probe":
            if (not isinstance(value, dict) or type(value.get("ok")) is not bool
                    or value.get("reason") not in REASONS or set(value) != {"ok", "reason"}
                    or value["ok"] != (value["reason"] == "ok")):
                raise MonitorError("Invalid worker result")
        elif type(value) is not bool:
            raise MonitorError("Invalid ping result")
        return value
    except subprocess.TimeoutExpired:
        if kind == "probe":
            return {"ok": False, "reason": "timeout"}
        return False
    except (OSError, ValueError, TypeError):
        # A broken probe worker is an agent fault, never a successful observation.
        if kind == "probe":
            raise MonitorError("Probe worker failed") from None
        return False


def empty_state():
    return {"version": 1, "status": "unknown", "successes": 0, "failures": 0,
            "last_cycle": 0, "last_delivered": None, "pending": None,
            "attempts": 0, "next_retry": 0, "last_reason": "worker"}


def validate_state(value):
    template = empty_state()
    if not isinstance(value, dict) or set(value) != set(template) or type(value["version"]) is not int or value["version"] != 1:
        raise MonitorError("Invalid state")
    if value["status"] not in ("unknown", "up", "down") or value["last_reason"] not in REASONS:
        raise MonitorError("Invalid state")
    for key in ("pending", "last_delivered"):
        if value[key] not in (None, "up", "down"):
            raise MonitorError("Invalid state")
    for key, maximum in (("successes", SUCCESSES), ("failures", FAILURES), ("attempts", 10)):
        if type(value[key]) is not int or not 0 <= value[key] <= maximum:
            raise MonitorError("Invalid state")
    for key in ("last_cycle", "next_retry"):
        if type(value[key]) not in (int, float) or not math.isfinite(value[key]) or value[key] < 0:
            raise MonitorError("Invalid state")
    return value


def observe(previous, result, now):
    value = validate_state(dict(previous))
    if not math.isfinite(now) or now <= 0:
        raise MonitorError("Invalid clock")
    if value["last_cycle"] and (now < value["last_cycle"] or now - value["last_cycle"] > MAX_GAP):
        value.update(successes=0, failures=0, next_retry=0)
        if value["status"] == "up":
            value["status"] = "unknown"
    value.update(last_cycle=now, last_reason=result["reason"])
    if result["ok"]:
        value.update(successes=min(SUCCESSES, value["successes"] + 1), failures=0)
        if value["successes"] == SUCCESSES:
            value["status"] = "up"
    else:
        value.update(failures=min(FAILURES, value["failures"] + 1), successes=0)
        if value["failures"] == FAILURES:
            value["status"] = "down"
    desired = ("up" if result["ok"] and value["status"] == "up"
               else "down" if value["status"] == "down" else None)
    if desired and value["pending"] != desired:
        value.update(pending=desired, attempts=0, next_retry=0)
    if desired == "down" and value["last_delivered"] == "down":
        value.update(pending=None, attempts=0, next_retry=0)
        return value, None
    # Never publish a success signal on a failed or insufficiently stable probe.
    return value, desired if desired and now >= value["next_retry"] else None


def save_state(directory, value):
    validate_state(value)
    target = directory / "state.json"
    if target.is_symlink():
        raise MonitorError("Redirected state")
    fd, name = tempfile.mkstemp(prefix=".state-", dir=directory)
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as stream:
            os.chmod(name, 0o600)
            json.dump(value, stream, sort_keys=True)
            stream.flush()
            os.fsync(stream.fileno())
        os.replace(name, target)
    finally:
        if os.path.exists(name):
            os.unlink(name)


@contextlib.contextmanager
def state_lock(path):
    # systemd may manage a symlink for DynamicUser StateDirectory; validate the
    # resolved directory, not arbitrary ancestors or a different user's files.
    directory = Path(path).resolve(strict=True)
    info = directory.stat()
    if not directory.is_dir() or (os.name == "posix" and (info.st_uid != os.geteuid() or info.st_mode & 0o077)):
        raise MonitorError("Unsafe state directory")
    flags = os.O_RDWR | os.O_CREAT | getattr(os, "O_NOFOLLOW", 0) | getattr(os, "O_BINARY", 0)
    fd = os.open(directory / "lock", flags, 0o600)
    try:
        info = os.fstat(fd)
        if not stat.S_ISREG(info.st_mode) or (os.name == "posix" and (info.st_uid != os.geteuid() or info.st_mode & 0o077)):
            raise MonitorError("Unsafe lock")
        if os.name == "posix":
            import fcntl
            fcntl.flock(fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
        else:
            import msvcrt
            if info.st_size == 0:
                os.write(fd, b"0")
            os.lseek(fd, 0, os.SEEK_SET)
            msvcrt.locking(fd, msvcrt.LK_NBLCK, 1)
        yield directory
    finally:
        os.close(fd)


def cycle(directory, credential_file, *, now=None, execute=worker):
    now = time.time() if now is None else now
    with state_lock(directory) as store:
        path = store / "state.json"
        previous = validate_state(json.loads(private_read(path, 4096))) if path.exists() or path.is_symlink() else empty_state()
        result = execute("probe")
        if (type(result) is not dict or set(result) != {"ok", "reason"} or type(result["ok"]) is not bool
                or result["reason"] not in REASONS or result["ok"] != (result["reason"] == "ok")):
            raise MonitorError("Invalid observation")
        value, decision = observe(previous, result, now)
        delivery = "withheld"
        if decision:
            value["attempts"] = min(10, value["attempts"] + 1)
            value["next_retry"] = now + min(240, 60 * 2 ** min(2, value["attempts"] - 1))
            save_state(store, value)  # Preserve intent before a potentially interrupted POST.
            sent = execute("ping", credential_file, decision)
            delivery = "sent" if sent else "failed"
            if sent:
                value.update(last_delivered=decision, pending=None, attempts=0, next_retry=0)
        save_state(store, value)
        return {"status": value["status"], "observation": result["reason"], "successes": value["successes"],
                "failures": value["failures"], "delivery": delivery}


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--state-directory", type=Path)
    parser.add_argument("--credential-file", type=Path)
    parser.add_argument("--worker", choices=("probe", "ping"), help=argparse.SUPPRESS)
    parser.add_argument("--decision", choices=("up", "down"), help=argparse.SUPPRESS)
    args = parser.parse_args(argv)
    if args.worker == "probe":
        print(json.dumps(public_probe()))
    elif args.worker == "ping":
        if args.credential_file is None or args.decision is None:
            raise MonitorError("Missing ping configuration")
        print(json.dumps(ping(args.credential_file, args.decision)))
    else:
        if args.state_directory is None or args.credential_file is None or args.decision:
            raise MonitorError("Missing state directory")
        credential(args.credential_file)  # Refuse misconfiguration before probing or touching state.
        result = cycle(args.state_directory, args.credential_file)
        print(json.dumps(result, sort_keys=True))
        return 2 if result["delivery"] == "failed" else 0
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception:
        print("Availability monitor agent failed; inspect configuration/state locally. No success signal sent.", file=sys.stderr)
        raise SystemExit(1) from None
