#!/usr/bin/env python3
"""Writes the version file the app reads from the website.

The file is served by GitHub Pages from stuff/apks/:

  https://rigatoni534.github.io/Pastaboard/stuff/apks/stable.json
  https://rigatoni534.github.io/Pastaboard/stuff/apks/experimental.json

It holds everything the app needs to offer an update without calling the GitHub API. The keys
match the old hand-written file (version, name, notes, apk, page) and add versionCode, file, size,
sha256 and published, so older readers still understand it.

  python tools/update_manifest.py --channel stable --tag v2.0.0 \
      --apk Pastaboard-2.0.0.apk --out stuff/apks/stable.json

Run it from the repo root. It prints the JSON it wrote.
"""
import argparse
import datetime
import hashlib
import json
import os
import re
import sys

CHANNELS = {
    # channel: (tag prefix, JSON file, page)
    "stable": ("v", "stuff/apks/stable.json", "https://rigatoni534.github.io/Pastaboard/"),
    "experimental": ("experimental-v", "stuff/apks/experimental.json", "https://rigatoni534.github.io/Pastaboard/"),
}


def sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def version_code_from_gradle(path):
    if not path or not os.path.exists(path):
        return None
    text = open(path, encoding="utf-8").read()
    found = re.search(r"versionCode\s*=\s*(\d+)", text)
    return int(found.group(1)) if found else None


def build(args):
    prefix, default_out, page = CHANNELS[args.channel]
    if not args.tag.startswith(prefix):
        sys.exit(f"Tag {args.tag} is not a {args.channel} tag (expected {prefix}...)")
    version = args.tag[len(prefix):]
    if args.channel == "stable" and not re.fullmatch(r"\d+\.\d+(\.\d+)?", version):
        sys.exit(f"Tag {args.tag} does not look like a stable version")
    if args.channel == "experimental":
        if not version.isdigit():
            sys.exit(f"Tag {args.tag} does not look like an Experimental version")
        # The app shows and compares Experimental versions as "v25".
        version = "v" + version

    notes = ""
    if args.notes and os.path.exists(args.notes):
        notes = open(args.notes, encoding="utf-8").read().strip()

    name = args.name or ("Pastaboard %s" % version if args.channel == "stable" else "Pastaboard Experimental %s" % version)
    apk_name = os.path.basename(args.apk)
    version_code = args.version_code or version_code_from_gradle(args.gradle)
    published = args.published or datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")

    manifest = {
        "version": version,
        "versionCode": version_code,
        "name": name,
        "notes": notes,
        "apk": "https://github.com/%s/releases/download/%s/%s" % (args.repo, args.tag, apk_name),
        "file": apk_name,
        "size": os.path.getsize(args.apk),
        "sha256": sha256(args.apk),
        "published": published,
        "page": page,
    }
    return manifest, (args.out or default_out)


def main():
    parser = argparse.ArgumentParser(description="Write the app's version file for the website.")
    parser.add_argument("--channel", choices=sorted(CHANNELS), required=True)
    parser.add_argument("--tag", required=True, help="release tag, e.g. v2.0.0 or experimental-v26")
    parser.add_argument("--apk", required=True, help="the signed APK to point at")
    parser.add_argument("--notes", help="release notes Markdown file, e.g. release-notes/v2.0.0.md")
    parser.add_argument("--name", help="release title; defaults from the tag")
    parser.add_argument("--version-code", type=int, help="versionCode; read from --gradle if left out")
    parser.add_argument("--gradle", default="app/build.gradle.kts", help="build.gradle.kts to read versionCode from")
    parser.add_argument("--published", help="ISO-8601 time; defaults to now (UTC)")
    parser.add_argument("--repo", default="rigatoni534/Pastaboard")
    parser.add_argument("--out", help="where to write the JSON")
    args = parser.parse_args()

    manifest, out = build(args)
    os.makedirs(os.path.dirname(out) or ".", exist_ok=True)
    with open(out, "w", encoding="utf-8", newline="\n") as f:
        json.dump(manifest, f, indent=2, ensure_ascii=False)
        f.write("\n")
    sys.stderr.write("Wrote %s\n" % out)
    print(json.dumps(manifest, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
