"""Inspect built outputs, including nested JARs and every saved image layer; never extract them.

This is a distribution regression guard, not a substitute for the publication history audit.
Diagnostics deliberately omit member names, matched data and credential values.
"""
import argparse
import gzip
import hashlib
import io
import re
from pathlib import Path
import tarfile
import zipfile

MAX_MEMBER = 1_000_000_000
MAX_TOTAL = 3_000_000_000
PRIVATE_KEY = re.compile(rb"-----BEGIN (?:RSA |EC |OPENSSH |ENCRYPTED )?PRIVATE KEY-----\s+[A-Za-z0-9+/=\r\n]{64,}-----END (?:RSA |EC |OPENSSH |ENCRYPTED )?PRIVATE KEY-----")
BCRYPT = re.compile(rb"\$2[aby]\$\d{2}\$[./A-Za-z0-9]{53}")
DENIED_PATHS = ("db/migration/seed/", "db/snapshot/", "sampleusers/dev/", "sampleusers/test/", "private-import/")
# Published Netty TLS capability-probe constant, never an application signing identity.
# Verified against netty-4.1.130.Final/handler/src/main/java/io/netty/handler/ssl/SslUtils.java.
# Also verified the Ubuntu GnuTLS 3.8.3-1.1ubuntu3.5 binary against upstream crypto-selftests-pk.c.
# Exact resource AND complete file digest; dependency/base-image upgrades require reclassification.
PROBE_CLASSES = {
    "usr/lib/x86_64-linux-gnu/libgnutls.so.30.37.1": "b7ae1a5a5702267e1612599335a5ece68093be99c13b394d55f9a782c390413e",
    "io.netty.netty-handler-4.1.130.Final.jar/io/netty/handler/ssl/OpenSsl.class": "71c40bdd0a3129cd75be73a54f1396854f8e95d939128159d7a0c5ad42d50987",
    "io.netty.netty-handler-4.1.130.Final.jar/io/netty/handler/ssl/JdkSslServerContext.class": "2e1dc9ec03df3319f132b3bce617a30ff46ecbb020546b17e8ca21e8fc25cdd5",
    "io.netty.netty-handler-4.1.130.Final.jar/io/netty/handler/ssl/SslUtils.class": "60c37c1acdb2c363a7b4c34f726a2a415746cc1085af9602befbb392fc3b568c",
}


class UnsafeDistribution(ValueError):
    pass


class Inspector:
    def __init__(self):
        self.expanded = 0
        self.members = 0

    def inspect(self, data, name, depth=0):
        self.expanded += len(data)
        self.members += 1
        if depth > 8 or len(data) > MAX_MEMBER or self.expanded > MAX_TOTAL or self.members > 100000:
            raise UnsafeDistribution("Inspection safety limit exceeded")
        normalized = name.replace("\\", "/").lower().lstrip("./")
        if any(part in normalized for part in DENIED_PATHS):
            raise UnsafeDistribution("Private import or local account resource in distribution")
        probe = any(normalized.endswith("/" + suffix.lower()) and hashlib.sha256(data).hexdigest() == digest
                    for suffix, digest in PROBE_CLASSES.items())
        container = data.startswith((b"PK\x03\x04", b"\x1f\x8b")) or data[257:262] == b"ustar"
        if not container and PRIVATE_KEY.search(data) and not probe:
            raise UnsafeDistribution("Private signing material in distribution")
        if data.startswith(b"\x28\xb5\x2f\xfd"):
            raise UnsafeDistribution("Unsupported compressed layer; export gzip or uncompressed layers")
        if normalized.endswith(".sql") and BCRYPT.search(data):
            raise UnsafeDistribution("Password verifier in distributed SQL")
        if data.startswith(b"PK\x03\x04"):
            try:
                with zipfile.ZipFile(io.BytesIO(data)) as archive:
                    self.inspect(archive.comment, normalized + "/archive-comment", depth + 1)
                    for entry in archive.infolist():
                        if entry.is_dir():
                            continue
                        if entry.file_size > MAX_MEMBER:
                            raise UnsafeDistribution("Oversized archive member")
                        self.inspect(entry.comment, normalized + "/member-comment", depth + 1)
                        self.inspect(archive.read(entry), normalized + "/" + entry.filename, depth + 1)
            except (zipfile.BadZipFile, RuntimeError) as error:
                raise UnsafeDistribution("Unreadable application archive") from error
        elif data.startswith(b"\x1f\x8b"):
            with gzip.GzipFile(fileobj=io.BytesIO(data)) as stream:
                expanded = stream.read(MAX_MEMBER + 1)
            self.inspect(expanded, normalized.removesuffix(".gz"), depth + 1)
        elif data[257:262] == b"ustar":
            try:
                with tarfile.open(fileobj=io.BytesIO(data), mode="r:*") as archive:
                    for entry in archive:
                        for value in entry.pax_headers.values():
                            self.inspect(value.encode("utf-8"), normalized + "/pax-metadata", depth + 1)
                        # Links are never followed. Inspect every layer, even files later deleted.
                        if not entry.isfile():
                            continue
                        if entry.size > MAX_MEMBER:
                            raise UnsafeDistribution("Oversized image layer member")
                        with archive.extractfile(entry) as stream:
                            self.inspect(stream.read(MAX_MEMBER + 1), normalized + "/" + entry.name, depth + 1)
            except tarfile.TarError as error:
                raise UnsafeDistribution("Unreadable image archive") from error

    def path(self, path):
        if path.is_symlink():
            raise UnsafeDistribution("Unexpected linked build output")
        if path.is_dir():
            files = sorted(path.rglob("*"))
            if not files:
                raise UnsafeDistribution("Empty build output")
            for file in files:
                if file.is_symlink():
                    raise UnsafeDistribution("Unexpected linked build output")
                if file.is_file():
                    self.path(file)
        elif path.is_file():
            if path.stat().st_size > MAX_MEMBER:
                raise UnsafeDistribution("Oversized build output")
            self.inspect(path.read_bytes(), path.as_posix())
        else:
            raise UnsafeDistribution("Missing build output")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("outputs", nargs="+", type=Path)
    args = parser.parse_args()
    inspector = Inspector()
    try:
        for output in args.outputs:
            inspector.path(output)
    except UnsafeDistribution as error:
        parser.exit(1, "FAIL: " + str(error) + "; no matched contents logged\n")
    except Exception:
        parser.exit(1, "FAIL: distribution is unsafe or could not be fully inspected; no matched contents logged\n")
    print(f"PASS: inspected {inspector.members} distribution members; no unapproved key/import resources or SQL verifiers")


if __name__ == "__main__":
    main()
