"""
Publishes a built module to a module repo (a folder that's a clone of e.g. pastaboard-modules).

  python tools/package_module.py modules/share-pastaboard  ../pastaboard-modules

Reads <module>/module.json and <module>/build/module/<id>.jar (build it first with
./gradlew :modules:<id>:dexModule), copies the jar to <repo>/modules/<id>/<id>-<version>.jar,
and adds or replaces the module's entry in <repo>/index.json with its SHA-256 and date.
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

entry = dict(manifest)
entry["file"] = rel
entry["sha256"] = hashlib.sha256(data).hexdigest()
entry["updated"] = datetime.date.today().isoformat()

index_path = os.path.join(repo_dir, "index.json")
index = json.load(open(index_path, encoding="utf-8")) if os.path.exists(index_path) else {
    "name": "Pastaboard modules", "format": 1, "modules": []}
index["modules"] = [m for m in index["modules"] if m["id"] != mid] + [entry]
index["modules"].sort(key=lambda m: m["id"])
open(index_path, "w", encoding="utf-8", newline="\n").write(json.dumps(index, indent=2) + "\n")
print(f"{mid} {version}: {len(data)} bytes, sha256 {entry['sha256'][:16]}… -> {rel}")
