"""
Publishes a built module to a module repo (a folder that's a clone of e.g. pastaboard-modules).

  python tools/package_module.py modules/share-pastaboard  ../pastaboard-modules

Reads <module>/module.json and <module>/build/module/<id>.jar (build it first with
./gradlew :modules:<id>:dexModule), copies the jar to <repo>/modules/<id>/<id>-<version>.jar, and
adds or replaces the module's entry in <repo>/index.json. Older versions stay listed under
"versions" so users can pick one. "changes" in module.json describes this version.
"""
import datetime
import hashlib
import json
import os
import shutil
import sys

module_dir, repo_dir = sys.argv[1], sys.argv[2]
manifest = json.load(open(os.path.join(module_dir, "module.json"), encoding="utf-8"))
mid, version = manifest["id"], manifest["version"]
jar = os.path.join(module_dir, "build", "module", f"{mid}.jar")
data = open(jar, "rb").read()

rel = f"modules/{mid}/{mid}-{version}.jar"
os.makedirs(os.path.join(repo_dir, "modules", mid), exist_ok=True)
shutil.copyfile(jar, os.path.join(repo_dir, rel))
sha = hashlib.sha256(data).hexdigest()
today = datetime.date.today().isoformat()

index_path = os.path.join(repo_dir, "index.json")
index = json.load(open(index_path, encoding="utf-8")) if os.path.exists(index_path) else {
    "name": "Pastaboard modules", "format": 1, "modules": []}
old = next((m for m in index["modules"] if m["id"] == mid), None)

# Version history: keep what was listed before, replace this version if it's being re-published.
history = list(old.get("versions", [])) if old else []
if old and not history:
    history = [{k: old[k] for k in ("version", "file", "sha256", "supports", "api", "updated") if k in old}]
history = [v for v in history if v["version"] != version]
history.append({
    "version": version, "file": rel, "sha256": sha, "supports": manifest.get("supports", {}),
    "api": manifest.get("api", 1), "updated": today, "changes": manifest.get("changes", ""),
})


def version_key(v):
    return [int(p) if p.isdigit() else 0 for p in v["version"].split("-")[0].split(".")]


history.sort(key=version_key, reverse=True)

entry = {k: v for k, v in manifest.items() if k != "changes"}
entry.update({"file": rel, "sha256": sha, "updated": today, "versions": history})

index["modules"] = [m for m in index["modules"] if m["id"] != mid] + [entry]
index["modules"].sort(key=lambda m: m["id"])
open(index_path, "w", encoding="utf-8", newline="\n").write(json.dumps(index, indent=2) + "\n")
print(f"{mid} {version}: {len(data)} bytes, sha256 {sha[:16]}… ({len(history)} version(s)) -> {rel}")
