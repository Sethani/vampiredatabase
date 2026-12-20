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
# Quarkus 4: also verified 4.2.20.Final against its checksum-verified sources JAR
# and identical upstream tag source. All three matches are the public TLS probe key.
# Also verified the Ubuntu GnuTLS 3.8.3-1.1ubuntu3.5 binary against upstream crypto-selftests-pk.c.
# Exact resource AND complete file digest; dependency/base-image upgrades require reclassification.
PROBE_CLASSES = {
    "usr/lib/x86_64-linux-gnu/libgnutls.so.30.37.1": "b7ae1a5a5702267e1612599335a5ece68093be99c13b394d55f9a782c390413e",
    "io.netty.netty-handler-4.1.130.Final.jar/io/netty/handler/ssl/OpenSsl.class": "71c40bdd0a3129cd75be73a54f1396854f8e95d939128159d7a0c5ad42d50987",
    "io.netty.netty-handler-4.1.130.Final.jar/io/netty/handler/ssl/JdkSslServerContext.class": "2e1dc9ec03df3319f132b3bce617a30ff46ecbb020546b17e8ca21e8fc25cdd5",
    "io.netty.netty-handler-4.1.130.Final.jar/io/netty/handler/ssl/SslUtils.class": "60c37c1acdb2c363a7b4c34f726a2a415746cc1085af9602befbb392fc3b568c",
    "io.netty.netty-handler-4.2.20.Final.jar/io/netty/handler/ssl/JdkSslServerContext.class": "df7257ef515c2ad574a4059a973375429f26976515339c23ecbdbe0962f12de1",
    "io.netty.netty-handler-4.2.20.Final.jar/io/netty/handler/ssl/SslUtils.class": "ac727f21b9e766055e84ea47e6ba1ba4ff3493499e28094613e0c5c68fe6a1a0",
    "io.netty.netty-handler-4.2.20.Final.jar/io/netty/handler/ssl/OpenSsl.class": "37dffa8a07f8788799ce6cb4ebfe6ff29cb66247146717b1d09212c126630048",
}

# Externally stored legacy badge images must never reappear in distributed layers.
PRIVATE_BADGE_SHA256 = {
    "198f16ac4671e446e345d5ce62dfd32a869ebbd64fd566ff99ba10db03ffc4af",
    "d47be7d954bea02c6e3e5c0d8b5ad9e188e96a6c9a09eae7790771cde89a32c9",
    "de6aca4d1db5c36e1a82b48913d35a37211976d4afeeb475cfbe2892325dbcf1",
    "a1b80929d6ca2fef5f5b7678a2716ecbc0445d5662a4ecf95fd4568945cadc41",
    "eb6de2044757f34d62b05075cb2b43a5680f6cc65a069273700515a6776621dd",
    "ecd8676c247b8753f9031aa0429027ed013b8f11481cd7eb7f6a80be9e6f030c",
    "02b7600e608e13eeb93b53ad94baf4a6087c4a3febc4a6a6edabfdad9b2a5c2a",
    "d43db7eedb7dcbb36ef43ae6b7e20936911907b0029c9696d3d35f26592799fe",
    "f78dd47ab440e2a08b42cc6983e8b02fdb9f979c802c108e15507b4a533e9639",
    "608497459dc25d1c5d2f1c368c37b68a4e02dbbf69dfefdb8122cca9b1150ed6",
    "ecaaf3dca6cd6d8e9dd3035d92bc4bce3a2d0167d3a210dae31dd3da35ad6bab",
    "16777c3b912fb645e9e960d2542c9872bd4c99e292f89212506110a41753f19f",
    "7c23a9d5ef1038e2464498e0364df60c5df117894992b6996e84147eb8f70789",
    "d3605dc34d62624b16823729a63f2328259c0a17b9ae64552fbfd279dc7f9b95",
    "436b365c89c30d7010f8bd44d00c67f1b2fbce9dd1cfcd96cac911ee17f82b0a",
    "d14eea83f5f55f1255629e63cc032015a28803778885cf7935267e2332afbea1",
    "2241e3e9d197d81c243722208c273c7e8ba917c592bd268ab0e03f564c7ba14c",
    "9dd5782cd3c2ee45c576a386af10fe69326302f7267b45356f6508f826c81c52",
    "c14a2bd21abfa114d30fc5d6a3b78652a8a45e3294fc90a302e085e0146efbbf",
    "a22c2e4b2d744ed5032ef86591f972927720c8b956ba21d3faca19d1d2fbc4a3",
    "10682cba362118cdc714fcfe8fcd49a9acb139d28a28d0a5af908478819b2c79",
    "2c84febb1b43ea5a1a2b58927bf1590b98888055524c3ebfc487bf72fa2229fa",
    "1a61e9d61af1e05474c5653c1b602c753aaced2dffa24734611f9422f5b72898",
    "8276430786c3e9c4d67defe8ce4a55d8094ce18a99d072256e49989f01deff00",
    "8f3231e30442a5101e37b90c13df55d40741f84ba6af46bfb1225f0bad13527e",
    "1a03abe29299c45ba9e80673a000a9a46ce833847febb8a73a3fde1f39d4b6eb",
    "eb22898e8df5f0e61abad8b8295c589acaaa6507120fe550d8370cce66f6a4f8",
    "8e27afa95d18eb27c68c77342cb832ae1af301e9ac0828453fe5e24e42e72957",
    "6a0eaa611bc539a28ac80657569339b2eaf52e40160f76bd4cd908efb5510109",
    "753459f1c78d2a3d6979ee5b5ea82389255dd6393123ae513a56e47d2c8275d1",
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
        if hashlib.sha256(data).hexdigest() in PRIVATE_BADGE_SHA256:
            raise UnsafeDistribution("Private operational badge image in distribution")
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
    print(f"PASS: inspected {inspector.members} distribution members; no unapproved key/import resources, private badges or SQL verifiers")


if __name__ == "__main__":
    main()
