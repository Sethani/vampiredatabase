"""Manually signal ONLY a separate temporary Healthchecks notification test.

This never represents an application observation. Live use requires owner approval.
Private URLs are read from protected files and never supplied as arguments.
"""
import argparse
import importlib.util
from pathlib import Path
import sys

spec = importlib.util.spec_from_file_location("availability", Path(__file__).with_name("availability_monitor.py"))
monitor = importlib.util.module_from_spec(spec)
spec.loader.exec_module(monitor)


def acceptance(temporary, production, protected, signal, execute=monitor.worker):
    wanted = monitor.credential(temporary)
    denied = [monitor.credential(path) for path in [production, *protected]]
    if wanted in denied:
        raise monitor.MonitorError("Refusing a production check")
    if not execute("ping", temporary, signal):
        raise monitor.MonitorError("Acceptance delivery failed")
    return {"temporary_notification_signal_delivered": True, "application_availability_tested": False}


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--temporary-credential-file", type=Path, required=True)
    parser.add_argument("--production-credential-file", type=Path, required=True)
    parser.add_argument("--protected-credential-file", type=Path, action="append", default=[])
    parser.add_argument("--signal", choices=("up", "down"), required=True)
    args = parser.parse_args(argv)
    acceptance(args.temporary_credential_file, args.production_credential_file,
               args.protected_credential_file, args.signal)
    print("Temporary notification signal delivered; no Production observation or heartbeat was made.")


if __name__ == "__main__":
    try:
        main()
    except Exception:
        print("Temporary notification test refused or failed; no diagnostic contents exported.", file=sys.stderr)
        raise SystemExit(1) from None
