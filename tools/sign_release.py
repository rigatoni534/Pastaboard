"""
Signs a release build of Pastaboard with the release key.

  ./gradlew :app:assembleRelease
  python tools/sign_release.py

Pastaboard's betas were signed with a debug key. Version 1.0 moved to a real release key using
APK key rotation: the release key comes with a "lineage" (proof, signed by the old key, that the
new key replaces it), so phones with a beta installed can update in place.

The keys live outside the repo. keystore.properties (repo root, never committed) says where:

  keys.dir=C:/path/to/Pastaboard-keys

That folder holds release.jks + release.pass (the release key and its password),
old-debug.keystore (the beta key) and lineage.bin. Back it up: without it, no future update can
install over this one.
"""
import glob
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def read_props(path):
    props = {}
    for line in open(path, encoding="utf-8"):
        line = line.strip()
        if line and not line.startswith("#") and "=" in line:
            k, v = line.split("=", 1)
            props[k.strip()] = v.strip()
    return props


def sdk_dir():
    props = read_props(os.path.join(ROOT, "local.properties"))
    return props["sdk.dir"].replace("\\:", ":").replace("\\\\", "\\")


def build_tool(name):
    versions = sorted(glob.glob(os.path.join(sdk_dir(), "build-tools", "*")), key=lambda p: [int(x) for x in re.findall(r"\d+", os.path.basename(p))])
    exe = os.path.join(versions[-1], name + (".bat" if name == "apksigner" and os.name == "nt" else ".exe" if os.name == "nt" else ""))
    if not os.path.exists(exe):
        sys.exit(f"Can't find {name} in {versions[-1]}")
    return exe


def run(cmd):
    result = subprocess.run(cmd, capture_output=True, text=True)
    if result.returncode != 0:
        sys.exit(f"Failed: {' '.join(cmd[:2])}\n{result.stdout}\n{result.stderr}")
    return result.stdout


def main():
    keys = read_props(os.path.join(ROOT, "keystore.properties"))["keys.dir"]
    release_ks = os.path.join(keys, "release.jks")
    release_pass = os.path.join(keys, "release.pass")
    old_ks = os.path.join(keys, "old-debug.keystore")
    lineage = os.path.join(keys, "lineage.bin")
    for f in (release_ks, release_pass, old_ks, lineage):
        if not os.path.exists(f):
            sys.exit(f"Missing {f}")

    gradle = open(os.path.join(ROOT, "app", "build.gradle.kts"), encoding="utf-8").read()
    version = re.search(r'versionName = "([^"]+)"', gradle).group(1)
    app_id = re.search(r'applicationId = "([^"]+)"', gradle).group(1)
    # Pastaboard Experimental is its own app and never had a beta key: release key only.
    experimental = app_id.endswith(".experimental")
    out_dir = os.path.join(ROOT, "app", "build", "outputs", "apk", "release")
    unsigned = os.path.join(out_dir, "app-release-unsigned.apk")
    if not os.path.exists(unsigned):
        sys.exit("Build it first: ./gradlew :app:assembleRelease")
    signed = os.path.join(out_dir, f"Pastaboard-Experimental-{version}.apk" if experimental else f"Pastaboard-{version}.apk")

    # Make sure the APK really is this build (a failed build leaves the previous one behind).
    badging = run([build_tool("aapt2"), "dump", "badging", unsigned])
    found = re.search(r"package: name='([^']+)'.*?versionName='([^']*)'", badging)
    if not found or found.group(1) != app_id or found.group(2) != version:
        sys.exit(f"The built APK is {found.groups() if found else '?'}, but build.gradle.kts says {app_id} {version}. Build again.")

    # Gradle already aligns the APK (including 16 KB pages for native libraries); just check.
    run([build_tool("zipalign"), "-c", "-P", "16", "4", unsigned])

    if experimental:
        sign = [
            build_tool("apksigner"), "sign",
            "--ks", release_ks, "--ks-pass", "file:" + release_pass, "--ks-key-alias", "pastaboard",
            "--out", signed, unsigned,
        ]
    else:
        sign = None
    run(sign or [
        build_tool("apksigner"), "sign",
        # Oldest signer first: the beta key, for phones that can't do rotation (Android 8.x).
        "--ks", old_ks, "--ks-pass", "pass:android", "--ks-key-alias", "androiddebugkey", "--key-pass", "pass:android",
        "--next-signer",
        "--ks", release_ks, "--ks-pass", "file:" + release_pass, "--ks-key-alias", "pastaboard",
        "--lineage", lineage,
        # Android 9+ sees the release key.
        "--rotation-min-sdk-version", "28",
        "--out", signed, unsigned,
    ])
    report = run([build_tool("apksigner"), "verify", "-v", "--print-certs", signed])
    if "Verifies" not in report:
        sys.exit(report)
    print(f"Signed: {signed}")
    for line in report.splitlines():
        if line.startswith("Verified using") or "certificate DN" in line:
            print("  " + line)


if __name__ == "__main__":
    main()
