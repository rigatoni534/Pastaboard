"""
Checks that this branch still follows the Google Play rules it was built around (docs/play-plan.md).
Merging main can quietly bring back code that Play doesn't allow; this fails the build when it does.

  python tools/check_play.py                 checks the source
  python tools/check_play.py app-release.apk also checks a built APK (needs ANDROID_HOME)
"""
import glob
import os
import re
import struct
import subprocess
import sys
import zipfile

APP_ID = "com.rigatoni534.keyboard"
# What the finished app may ask for. INTERNET and ACCESS_NETWORK_STATE come from ML Kit.
PERMISSIONS = {
    "android.permission.VIBRATE",
    "android.permission.RECORD_AUDIO",
    "android.permission.INTERNET",
    "android.permission.ACCESS_NETWORK_STATE",
    f"{APP_ID}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",  # AndroidX's own
}
BANNED = {
    "DexClassLoader": "runs downloaded code",
    "PathClassLoader": "runs downloaded code",
    "InMemoryDexClassLoader": "runs downloaded code",
    "PackageInstaller": "installs apps",
    "REQUEST_INSTALL_PACKAGES": "installs apps",
    "raw.githubusercontent.com": "downloads modules or updates",
    "api.github.com": "looks for updates outside Play",
    "releases/latest": "links to a download outside Play",
    "READ_MEDIA_IMAGES": "reads all photos",
    "READ_EXTERNAL_STORAGE": "reads all files",
}
# Modules that stay out of the Play app.
LEFT_OUT = {"define", "spammer"}
PAGE = 16 * 1024

errors = []


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def check_source():
    gradle = read("app/build.gradle.kts")
    if f'applicationId = "{APP_ID}"' not in gradle:
        errors.append(f"app/build.gradle.kts: the app ID must stay {APP_ID}")
    if 'CHANNEL", "\\"play\\""' not in gradle:
        errors.append('app/build.gradle.kts: CHANNEL must be "play"')
    block = re.search(r"val builtInModules = listOf\((.*?)\)", gradle, re.S)
    modules = re.findall(r'"([a-z-]+)"', block.group(1)) if block else []
    if not modules:
        errors.append("app/build.gradle.kts: couldn't find builtInModules")
    for name in LEFT_OUT & set(modules):
        errors.append(f"app/build.gradle.kts: {name} stays out of the Play app")

    roots = ["app/src/main", "module-api/src/main"] + [f"modules/{m}/src/main" for m in modules]
    for root in roots:
        for path in glob.glob(f"{root}/**/*", recursive=True):
            if not path.endswith((".kt", ".java", ".xml")):
                continue
            for number, line in enumerate(read(path).splitlines(), 1):
                for word, why in BANNED.items():
                    if re.search(r"\b" + re.escape(word), line):
                        errors.append(f"{path}:{number}: {word} ({why})")
    return len(modules)


def load_alignment(data):
    """Smallest alignment of a 64-bit ELF library's LOAD segments."""
    offset, = struct.unpack_from("<Q", data, 0x20)
    size, count = struct.unpack_from("<HH", data, 0x36)
    aligns = []
    for i in range(count):
        at = offset + i * size
        if struct.unpack_from("<I", data, at)[0] == 1:
            aligns.append(struct.unpack_from("<Q", data, at + 48)[0])
    return min(aligns)


def check_apk(apk):
    tools = os.path.join(os.environ["ANDROID_HOME"], "build-tools")
    newest = max(os.listdir(tools), key=lambda v: [int(n) for n in re.findall(r"\d+", v)])
    aapt = os.path.join(tools, newest, "aapt2")
    out = subprocess.run([aapt, "dump", "permissions", apk], check=True, capture_output=True, text=True).stdout
    package = re.search(r"^package: (\S+)", out, re.M)
    if not package or package.group(1) != APP_ID:
        errors.append(f"{apk}: the package is {package.group(1) if package else 'unknown'}, not {APP_ID}")
    asked = set(re.findall(r"uses-permission(?:-sdk-23)?: name='([^']+)'", out))
    if not asked:
        errors.append(f"{apk}: couldn't read the permissions")
    for extra in sorted(asked - PERMISSIONS):
        errors.append(f"{apk}: asks for {extra}")
    with zipfile.ZipFile(apk) as z:
        libs = [n for n in z.namelist() if re.match(r"lib/(arm64-v8a|x86_64)/.*\.so$", n)]
        for name in libs:
            align = load_alignment(z.read(name))
            if align % PAGE:
                errors.append(f"{apk}: {name} is aligned to {align} bytes, not 16 KB")
    print(f"{apk}: {len(asked)} permissions, {len(libs)} 64-bit libraries")


count = check_source()
for path in sys.argv[1:]:
    check_apk(path)
if errors:
    print("\n".join(errors))
    sys.exit(f"{len(errors)} problem(s) for Google Play")
print(f"OK for Google Play: {count} modules built in")
