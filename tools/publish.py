"""Prepare or publish a signed Hunters release from the pushed main commit."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess

REPO = "InstantAxtion/Hunters-Apps"
APK = "downloads/Hunters-Everything-App.apk"
SIGNER = "f607f9fd2bac7f3c3083471b7eddd863da3c45c29cb32052ae9398c31b8db705"


def output(*command):
    return subprocess.check_output(command, text=True).strip()


def require(ok, message):
    if not ok:
        raise SystemExit(message)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("notes", type=Path, help="Markdown release highlights without the download link")
    parser.add_argument("--publish", action="store_true", help="Publish to GitHub after verification")
    args = parser.parse_args()
    notes = args.notes.read_text().strip()
    os.chdir(Path(__file__).resolve().parents[1])
    tools = Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"
    commit = output("git", "rev-parse", "HEAD")
    require(not output("git", "status", "--porcelain", "--untracked-files=no"), "Commit the release files first.")
    require(output("gh", "api", f"repos/{REPO}/commits/main", "--jq", ".sha") == commit,
            "Push the reviewed release commit to main first.")
    info = json.loads(Path("downloads/latest.json").read_text())
    tag, digest = info["tag"], info["sha256"]
    require(re.fullmatch(r"v\d+\.\d+\.\d+", tag), "Use a numeric release tag.")
    previous = output("gh", "release", "view", "--repo", REPO, "--json", "tagName", "-q", ".tagName")
    require(tuple(map(int, tag[1:].split("."))) > tuple(map(int, previous[1:].split("."))),
            "The release version must increase.")
    certs = output(tools / "apksigner", "verify", "--print-certs", APK)
    require("Signer #1 certificate SHA-256 digest: " + SIGNER in certs, "Unexpected APK signer.")
    package = output(tools / "aapt", "dump", "badging", APK).splitlines()[0]
    require("name='com.instantaxtion.hunters'" in package and
            f"versionCode='{info['versionCode']}'" in package and f"versionName='{tag[1:]}'" in package,
            "The APK and latest.json disagree.")
    previous_apk = Path("build/previous-release.apk")
    subprocess.run(["curl", "-qfsSL", "--retry", "2", "--proto", "=https",
                    f"https://raw.githubusercontent.com/{REPO}/refs/tags/{previous}/{APK}",
                    "-o", previous_apk], check=True)
    old = output(tools / "aapt", "dump", "badging", previous_apk).splitlines()[0]
    require(info["versionCode"] > int(re.search(r"versionCode='(\d+)'", old)[1]),
            "Android versionCode must exceed the last published build.")
    # Older clients use the first recognized link as the cache key. Always use a new commit URL.
    url = f"https://github.com/{REPO}/raw/{commit}/{APK}"
    public = subprocess.check_output(["curl", "-qfsSL", "--retry", "2", "--proto", "=https", url])
    require(public == Path(APK).read_bytes() and hashlib.sha256(public).hexdigest() == digest,
            "The public commit, local APK and release checksum must match.")
    body = f"[Download Hunters-Everything-App.apk]({url})\n\n{notes}\n\nSHA-256\n`{digest}`\n"
    print(body, flush=True)
    if args.publish:
        subprocess.run(["gh", "release", "create", tag, "--repo", REPO, "--target", commit, "--latest",
                        "--title", "Hunters Everything App " + tag[1:], "--notes-file", "-"],
                       text=True, input=body, check=True)
        subprocess.run(["tests/updates.sh", "verify-release"], check=True)


if __name__ == "__main__":
    main()
