#!/usr/bin/env python3
"""Checks a version file before CI commits it.

  python tools/check_manifest.py --channel stable --apk Pastaboard-2.0.0.apk

Fails (exit 1) if a key is missing, the download URL and file name disagree, or the size and
SHA-256 do not match the APK that was published. A wrong file here would make every phone either
miss an update or reject a good download, so this runs on every release.
"""
import argparse
import hashlib
import json
import os
import re
import sys

FILENAMES = {"stable": "stuff/apks/stable.json", "experimental": "stuff/apks/experimental.json"}
KEYS = ["version", "versionCode", "name", "notes", "apk", "file", "size", "sha256", "published", "page"]


def sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def check(manifest, apk):
    problems = []
    missing = [k for k in KEYS if k not in manifest]
    if missing:
        problems.append("missing keys: %s" % ", ".join(missing))
    apk_url = str(manifest.get("apk", ""))
    file_name = str(manifest.get("file", ""))
    if not apk_url.startswith("https://github.com/"):
        problems.append("apk is not a GitHub download URL: %s" % apk_url)
    if os.path.basename(apk_url) != file_name:
        problems.append("file %r does not match the APK in the URL" % file_name)
    if manifest.get("size") != os.path.getsize(apk):
        problems.append("size %s does not match the APK" % manifest.get("size"))
    if manifest.get("sha256") != sha256(apk):
        problems.append("sha256 does not match the APK")
    if not re.fullmatch(r"[0-9a-f]{64}", str(manifest.get("sha256", ""))):
        problems.append("sha256 is not 64 lowercase hex characters")
    if not str(manifest.get("published", "")).endswith("Z"):
        problems.append("published is not an ISO-8601 UTC time: %r" % manifest.get("published"))
    if not isinstance(manifest.get("versionCode"), int) or manifest["versionCode"] <= 0:
        problems.append("versionCode is not a positive number")
    return problems


def main():
    parser = argparse.ArgumentParser(description="Check the version file the app reads.")
    parser.add_argument("--channel", choices=sorted(FILENAMES), required=True)
    parser.add_argument("--apk", required=True)
    parser.add_argument("--path", help="default: the file for the channel under stuff/apks/")
    args = parser.parse_args()

    path = args.path or FILENAMES[args.channel]
    if not os.path.exists(path):
        sys.exit("No version file at %s" % path)
    with open(path, encoding="utf-8") as f:
        manifest = json.load(f)
    problems = check(manifest, args.apk)
    if problems:
        for problem in problems:
            print("::error::%s: %s" % (path, problem))
        sys.exit(1)
    print("OK %s: version %s, %s bytes, sha256 %s" % (path, manifest["version"], manifest["size"], manifest["sha256"]))


if __name__ == "__main__":
    main()
