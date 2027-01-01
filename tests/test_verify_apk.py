"""Offline regression tests for the release guard, including the signed checkout."""
import json
from pathlib import Path
import sys
import tempfile
import unittest
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import verify_apk as guard

APK = ROOT / "downloads/Hunters-Everything-App.apk"
LEGACY = ROOT / "downloads/Hunters-All-in-One-App.apk"
DIGEST = json.loads((ROOT / "downloads/latest.json").read_text())["sha256"]


class ReleaseGuardTest(unittest.TestCase):
    def test_checked_in_release(self):
        guard.verify(APK)
        guard.check_downloads(APK, LEGACY, DIGEST)

    def test_identity_and_permissions(self):
        for report in [
            "",
            "package: other.app",
            f"package: {guard.PACKAGE}\nuses-permission: name='android.permission.REQUEST_INSTALL_PACKAGES'",
            f"package: {guard.PACKAGE}\nuses-permission: name='android.permission.READ_CONTACTS'",
            f"package: {guard.PACKAGE}\nuses-permission-sdk-23: name='android.permission.CAMERA'",
        ]:
            with self.subTest(report=report), self.assertRaises(ValueError):
                guard.check_permissions(report)

    def test_wrong_missing_or_extra_signer(self):
        correct = "Signer #1 certificate SHA-256 digest: " + guard.SIGNER
        other = "Signer #1 certificate SHA-256 digest: " + "0" * 64
        for report in ("", other, correct + "\n" + other.replace("#1", "#2")):
            with self.subTest(report=report), self.assertRaises(ValueError):
                guard.check_signer(report)

    def test_bundled_packages_and_archives(self):
        with tempfile.TemporaryDirectory() as folder:
            sample = Path(folder) / "sample.zip"
            for name, data in [("assets/app.APK", b""), ("assets/data", b"PK\x03\x04")]:
                with ZipFile(sample, "w") as archive:
                    archive.writestr(name, data)
                with self.subTest(name=name), self.assertRaises(ValueError):
                    guard.check_contents(sample)

    def test_mismatched_downloads(self):
        with self.assertRaisesRegex(ValueError, "checksum"):
            guard.check_downloads(APK, LEGACY, "0" * 64)
        with self.assertRaisesRegex(ValueError, "legacy"):
            guard.check_downloads(APK, Path(__file__), DIGEST)


if __name__ == "__main__":
    unittest.main()
