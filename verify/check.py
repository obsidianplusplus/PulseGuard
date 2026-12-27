"""Compile one plugin independently against seven Paper versions (eight API builds).

Uses javac 25, Python 3.10+ and SHA-256 pinned compile-only dependencies.
Never starts a server or loads plugins. Downloads missing pinned dependencies from Maven Central or PaperMC.
"""
from __future__ import annotations

import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory
from urllib.request import Request, urlopen
from zipfile import ZipFile

HERE = Path(__file__).resolve().parent
GRADLE = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle"))
CACHE = GRADLE / "caches" / "modules-2" / "files-2.1"
ORIGIN = "https://artifactory.papermc.io/artifactory/"
MAVEN = "universe/io/papermc/paper/paper-api/"
BASE = "1.21.11-R0.1-SNAPSHOT"
# Pin files by the official Artifactory api/storage SHA-256 values. Paper's
# timestamped 1.21.11 Maven publication number differs from its server build ID.
MATRIX = {
    BASE: "c577b181c11a8674310e56c92a91e31c010b7f04c9bd10b91c3be18374401070",
    "26.1.1.build.29-alpha": "b6b03d23d2595889825a9b1790e1498d3fbdc474750765b79e3343ac744b5f42",
    "26.1.2.build.74-stable": "66d38ebfcc4fde9241d925f5cf78b68cf39d93ecb9c99c263961ba7485a3c3bf",
    "26.2.build.135-stable": "59aa3e9ef2103b5a0e35022a3877f23088f39d02652078607fbd8c806af64e89",
    "26.3.build.278-stable": "f6fb2faf1d03cbe62b012e278e7d967fe7a480cd109b5499e8d269b4079c888f",
    "26.4.build.71-alpha": "ab16f3a44d8e245fe7a4759699d2c08304ac9891191aa7d38259b74c853a6588",
    "26.4.1.build.74-alpha": "afe265543d4433b96e53c4b32ba85335984b826c8266f1b0bd17eaf3d22c342c",
    "26.4.1.build.90-beta": "1f24b580f227d4d8fd4c5c80534b497ae8c3a45f2c750a110d0850a796f0b2b3",
}


def sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def path_for(version: str) -> str:
    name = "1.21.11-R0.1-20261212.192922-92" if version == BASE else version
    return MAVEN + version + "/paper-api-" + name + ".jar"


def cached(group: str, module: str, version: str) -> list[Path]:
    return sorted((CACHE / group / module / version).glob("*/" + module + "-" + version + ".jar"))


def api_jar(version: str, offline: bool) -> Path:
    path = path_for(version)
    target = HERE / "api" / Path(path).name
    for candidate in [target, *cached("io.papermc.paper", "paper-api", version)]:
        if candidate.is_file() and sha(candidate.read_bytes()) == MATRIX[version]:
            return candidate
    if offline:
        raise FileNotFoundError("Missing verified API for " + version)
    if target.exists():
        raise ValueError("Existing file failed SHA-256, inspect it before retrying: " + str(target))
    request = Request(ORIGIN + path, headers={
        "User-Agent": "PulseGuard/1.0 Paper API verification"
    })
    with urlopen(request, timeout=45) as response:
        data = response.read(8 * 1024 * 1024 + 1)
    if not data.startswith(b"PK") or sha(data) != MATRIX[version]:
        raise ValueError(version + " failed the pinned official SHA-256 check")
    target.parent.mkdir(exist_ok=True)
    with target.open("xb") as out:
        out.write(data)
    return target


def dependencies(version: str, offline: bool) -> list[Path]:
    legacy = version == BASE or version.startswith("26.1.")
    modern = version.startswith(("26.3.", "26.4."))
    adventure = "4.26.1" if legacy else "5.2.0"
    needed = [("com.google.guava", "guava", "33.8.0-jre"),
        ("net.kyori", "adventure-api", adventure),
        ("net.kyori", "adventure-key", adventure),
        ("org.jetbrains", "annotations", "26.0.2-1" if legacy else "26.1.0"),
        ("org.jspecify", "jspecify", "1.0.0"),
        ("org.checkerframework", "checker-qual", "4.2.3" if modern else "3.49.2"),
        ("net.md-5", "bungeecord-chat", "1.21-R0.2-deprecated+build.21"),
        ("org.yaml", "snakeyaml", "2.2"),
        ("org.joml", "joml", "1.10.9" if modern else "1.10.8"),
        ("com.mojang", "brigadier", "1.3.11" if modern else "1.3.10"),
    ]
    if legacy:
        needed += [("net.kyori", "examination-api", "1.3.0"),
                   ("net.kyori", "examination-string", "1.3.0")]

    pins = json.loads((HERE/"deps.json").read_text(encoding="utf8"))
    jars = []
    for group, module, ver in needed:
        name = module+"-"+ver+".jar"
        key = "/".join([group.replace(".","/"),module,ver,name])
        digest=pins[key]
        dest=HERE/"api"/name
        for f in [dest,*cached(group,module,ver)]:
            if f.is_file() and sha(f.read_bytes())==digest:
                jars.append(f)
                break
        else:
            if offline or dest.exists():
                raise ValueError("Missing or invalid dependency "+key)
            for url in ["https://repo.maven.apache.org/maven2/"+key, ORIGIN+"universe/"+key]:
                try:
                    with urlopen(Request(url,headers={"User-Agent":"PulseGuard/1.0 Paper API verification"}),timeout=45) as response:
                        data=response.read(8*1024*1024+1)
                except OSError:
                    continue
                if sha(data)==digest:
                    dest.parent.mkdir(exist_ok=True)
                    with dest.open("xb") as stream:
                        stream.write(data)
                    jars.append(dest)
                    break
            else:
                raise ValueError("Could not obtain SHA-256 verified dependency "+key)
    return jars

def hash_tree(root: Path, pattern: str) -> tuple[dict[str, str], str]:
    manifest = {file.relative_to(root).as_posix(): sha(file.read_bytes())
                for file in sorted(root.rglob(pattern))}
    return manifest, sha(json.dumps(manifest, sort_keys=True).encode())


def run_compiler(javac: str, arguments: list[str]) -> subprocess.CompletedProcess:
    env = {k: v for k, v in os.environ.items()
           if k.upper() not in {"CLASSPATH", "JDK_JAVAC_OPTIONS", "JAVA_TOOL_OPTIONS",
                                "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS"}}
    return subprocess.run([javac, "-J-Duser.language=en", *arguments], cwd=HERE, env=env,
                          stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                          timeout=120, encoding="utf-8", errors="replace")


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--src", type=Path, default=HERE.parent / "src/main/java")
    p.add_argument("--report-dir", type=Path, default=HERE)
    p.add_argument("--javac", default=shutil.which("javac"))
    p.add_argument("--offline", action="store_true", help="Disallow Paper API downloads")
    p.add_argument("--prepare-only", action="store_true", help="Check the JDK and dependencies")
    p.add_argument("--jar", type=Path, help="Additionally compare the plugin's class files")
    args = p.parse_args()
    if not args.javac:
        p.error("javac 25 not found")
    jdk = run_compiler(args.javac, ["--version"]).stdout.strip()
    if not re.search(r"javac 25\b", jdk):
        p.error("Requires JDK 25. Found " + jdk)
    print(jdk)
    with ThreadPoolExecutor(max_workers=3) as pool:
        paths = dict(zip(MATRIX, pool.map(lambda v: api_jar(v, args.offline), MATRIX)))
    deps = {v: dependencies(v, args.offline) for v in MATRIX}
    for version in paths:
        print("SHA256 OK", version, MATRIX[version])
    if args.prepare_only:
        return 0
    src = args.src.resolve()
    inputs, fingerprint = hash_tree(src, "*.java")
    if not inputs:
        p.error("No plugin sources found in " + str(src))
    args.report_dir.mkdir(parents=True, exist_ok=True)
    flags = ["--release", "21", "-encoding", "UTF-8", "-proc:none", "-implicit:none"]
    results = []
    reference = {}
    report = {"check": "Independent source compilation only. No server or player load test.",
              "compiler": jdk, "flags": flags, "sourceCount": len(inputs),
              "sourceManifestSha256": fingerprint, "builds": results}
    passed = True
    for version, file in paths.items():
        entry = {"api": version, "officialMetadata": ORIGIN + "api/storage/" + path_for(version),
                 "sha256": MATRIX[version], "dependencies": [x.name for x in deps[version]]}
        results.append(entry)
        with TemporaryDirectory(dir=HERE) as tmp:
            folder = Path(tmp)
            cp = os.pathsep.join(map(str, [file, *deps[version]]))
            run = run_compiler(args.javac, [*flags, "-classpath", cp, "-d", tmp,
                                            *[str(src / key) for key in inputs]])
            (args.report_dir / (version + ".log")).write_text(run.stdout, encoding="utf-8")
            classes, digest = hash_tree(folder, "*.class")
            entry["compiled"] = run.returncode == 0 and bool(classes)
            if not entry["compiled"]:
                passed = False
                print("FAILED", version, run.stdout[:3000], flush=True)
                continue
            if version == BASE:
                reference = classes
            entry["classCount"] = len(classes)
            entry["classManifestSha256"] = digest
            entry["identicalToBase"] = classes == reference
            print("COMPILED", version, len(classes), "class files.",
                  "Identical" if classes == reference else "Different", flush=True)
    if hash_tree(src, "*.java")[0] != inputs:
        raise RuntimeError("Sources changed during compilation. Re-run the check.")
    if args.jar:
        with ZipFile(args.jar) as jar:
            classes = {f.filename: sha(jar.read(f)) for f in jar.infolist()
                       if f.filename.endswith(".class")}
        report["pluginJarSha256"] = sha(args.jar.read_bytes())
        report["pluginClassesIdenticalToBase"] = bool(reference) and reference == classes
        passed = passed and report["pluginClassesIdenticalToBase"]
        print("JAR class equality:", report["pluginClassesIdenticalToBase"])
    (args.report_dir / "compatibility.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    return 0 if passed else 1


if __name__ == "__main__":
    sys.exit(main())
