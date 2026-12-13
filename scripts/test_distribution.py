import importlib.util
import gzip
import hashlib
import io
from pathlib import Path
import tarfile
import unittest
from unittest.mock import patch
import zipfile

spec = importlib.util.spec_from_file_location("distribution", Path(__file__).with_name("check-distribution.py"))
distribution = importlib.util.module_from_spec(spec)
spec.loader.exec_module(distribution)


def jar(name, content):
    stream = io.BytesIO()
    with zipfile.ZipFile(stream, "w", zipfile.ZIP_DEFLATED) as archive:
        archive.writestr(name, content)
    return stream.getvalue()


def tar(entries):
    stream = io.BytesIO()
    with tarfile.open(fileobj=stream, mode="w") as archive:
        for name, data in entries:
            entry = tarfile.TarInfo(name)
            entry.size = len(data)
            archive.addfile(entry, io.BytesIO(data))
    return stream.getvalue()


class DistributionTest(unittest.TestCase):
    def test_private_badge_detected_after_rename_and_in_deleted_image_layer(self):
        synthetic = b"synthetic-private-badge-for-regression-only"
        digest = hashlib.sha256(synthetic).hexdigest()
        with patch.object(distribution, "PRIVATE_BADGE_SHA256", {digest}):
            for value, name in [(synthetic, "renamed.bin"),
                                (jar("renamed.bin", synthetic), "app.jar"),
                                (tar([("first/layer.tar", tar([("html/badge.png", synthetic)])),
                                      ("second/layer.tar", tar([("html/.wh.badge.png", b"")]))]), "image.tar")]:
                with self.subTest(name=name), self.assertRaises(distribution.UnsafeDistribution):
                    distribution.Inspector().inspect(value, name)
            distribution.Inspector().inspect(b"ordinary synthetic public badge", "badges/test.svg")

    def test_clean_nested_jar_and_public_key_are_allowed(self):
        data = jar("lib/app.jar", jar("keys/public.pem", b"-----BEGIN PUBLIC KEY-----\n" + b"A" * 128 + b"\n-----END PUBLIC KEY-----"))
        distribution.Inspector().inspect(data, "app.jar")

    def test_sql_import_and_verifier_in_nested_jar_are_rejected(self):
        for name, data in [
            ("db/migration/seed/V1__import.sql", b"-- synthetic negative case"),
            ("db/migration/schema/V99__unsafe.sql", b"$2a$10$" + b"a" * 53),
        ]:
            with self.assertRaises(distribution.UnsafeDistribution):
                distribution.Inspector().inspect(jar("app.jar", jar(name, data)), "image.jar")

    def test_key_in_deleted_earlier_image_layer_is_rejected(self):
        key = b"-----BEGIN PRIVATE KEY-----\n" + b"A" * 128 + b"\n-----END PRIVATE KEY-----"
        layer = tar([("app/app.jar", jar("renamed-resource.txt", key))])
        image = tar([("blobs/sha256/0123", layer), ("later-layer/layer.tar", tar([("app/.wh.app.jar", b"")]))])
        with self.assertRaises(distribution.UnsafeDistribution):
            distribution.Inspector().inspect(image, "backend.tar")

    def test_oversized_and_unreadable_archives_fail_closed(self):
        with self.assertRaises(distribution.UnsafeDistribution):
            distribution.Inspector().inspect(b"PK\x03\x04invalid", "app.jar")
        inspector = distribution.Inspector()
        inspector.expanded = distribution.MAX_TOTAL
        with self.assertRaises(distribution.UnsafeDistribution):
            inspector.inspect(b"payload", "app.jar")

    def test_exact_reviewed_probe_exception_cannot_allow_renamed_or_modified_keys(self):
        data = b"-----BEGIN PRIVATE KEY-----\n" + b"A" * 128 + b"\n-----END PRIVATE KEY-----"
        suffix = "dependency.jar/Probe.class"
        with patch.dict(distribution.PROBE_CLASSES, {suffix: hashlib.sha256(data).hexdigest()}, clear=True):
            distribution.Inspector().inspect(data, "lib/" + suffix)
            stream = io.BytesIO()
            with zipfile.ZipFile(stream, "w", zipfile.ZIP_STORED) as archive:
                archive.writestr("Probe.class", data)
            distribution.Inspector().inspect(tar([("lib/dependency.jar", stream.getvalue())]), "image.tar")
            for name, value in [("lib/app.pem", data), ("lib/" + suffix, data + b"modified")]:
                with self.assertRaises(distribution.UnsafeDistribution):
                    distribution.Inspector().inspect(value, name)

    def test_compressed_resources_and_image_layers_are_inspected(self):
        distribution.Inspector().inspect(gzip.compress(b"ordinary manual page"), "doc.gz")
        key = b"-----BEGIN PRIVATE KEY-----\n" + b"A" * 128 + b"\n-----END PRIVATE KEY-----"
        with self.assertRaises(distribution.UnsafeDistribution):
            distribution.Inspector().inspect(gzip.compress(tar([("hidden.txt", key)])), "blobs/sha256/0123")


if __name__ == "__main__":
    unittest.main()
