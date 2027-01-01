"""Local Hunters release checks. This cannot determine a Google Play Protect verdict."""
import argparse
import hashlib
import os
from pathlib import Path
import re
import subprocess
from zipfile import ZipFile

PACKAGE = "com.instantaxtion.hunters"
SIGNER = "f607f9fd2bac7f3c3083471b7eddd863da3c45c29cb32052ae9398c31b8db705"
PERMISSIONS = {"android.permission.INTERNET", "android.permission.PACKAGE_USAGE_STATS"}


def check_permissions(report):
    lines = report.splitlines()
    if not lines or lines[0] != "package: " + PACKAGE:
        raise ValueError("Unexpected Android package name")
    for line in lines[1:]:
        match = re.fullmatch(r"uses-permission: name='([^']+)'", line)
        if not match or match[1] not in PERMISSIONS:
            raise ValueError("Unreviewed permission declaration: " + line)


def check_contents(apk):
    with ZipFile(apk) as archive:
        seen = set()
        for entry in archive.infolist():
            name = entry.filename
            if name in seen:
                raise ValueError("Duplicate APK entry: " + name)
            seen.add(name)
            if name.lower().endswith((".apk", ".apks", ".xapk", ".aab")):
                raise ValueError("Bundled Android package: " + name)
            # Hunters ships no nested archives, including in its offline web assets.
            with archive.open(entry) as stream:
                if stream.read(4) == b"PK\x03\x04":
                    raise ValueError("Nested archive: " + name)


def check_signer(report):
    digests = re.findall(r"^Signer #\d+ certificate SHA-256 digest: (.+)$", report, re.M)
    if digests != [SIGNER]:
        raise ValueError("Expected exactly the original Hunters release signer")


def verify(apk, *, unsigned=False):
    tools = Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"
    check_permissions(subprocess.check_output([tools / "aapt", "dump", "permissions", apk], text=True))
    check_contents(apk)
    if not unsigned:
        check_signer(subprocess.check_output(
            [tools / "apksigner", "verify", "--print-certs", apk], text=True))


def check_downloads(apk, legacy, digest):
    data = apk.read_bytes()
    if hashlib.sha256(data).hexdigest() != digest:
        raise ValueError("APK checksum disagrees with latest.json")
    if legacy.read_bytes() != data:
        raise ValueError("The legacy download differs from the reviewed release")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--unsigned", action="store_true", help="Check build contents before signing")
    args = parser.parse_args()
    try:
        verify(args.apk, unsigned=args.unsigned)
    except ValueError as error:
        raise SystemExit(str(error))
    print("Hunters APK checks passed:", args.apk)
