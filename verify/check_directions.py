"""Cross-check 7.0 catalog IDs against both books, inspection output and JVM linkage records."""
from collections import Counter
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
EVIDENCE = ROOT / "evidence" / "core"
GROUPS = {"mob": "M", "world": "W", "network": "N", "foundation": "F"}
SIZES = {"P": 6, "M": 13, "W": 12, "N": 14, "F": 15}
ALL_IDS = {f"{g}{i:02d}" for g, n in SIZES.items() for i in range(1, n + 1)}

EXCLUDED = set("F07 F09 F15 N01 N02 W03 W04 W06 P04".split())
EXPECTED = ALL_IDS - EXCLUDED
PLUGIN = {key for key in EXPECTED if key.startswith("P")}


def read(path):
    return path.read_text(encoding="utf-8-sig")


def check(condition, label):
    if not condition:
        raise ValueError(label)


def main():
    for language, suffix in (("zh-CN", ""), ("en", ".en")):
        for doc in (ROOT / "wiki" / language / "directions.md", ROOT / f"README{suffix}.md"):
            content = read(doc)
            if doc.name.startswith("README"):
                # Other chapters may refer to catalog IDs in their own tables.
                content = content.split('id="pg-directions"', 1)[1].split('id="pg-features"', 1)[0]
            sections = re.split(r"\n#{2,3} ", content)
            check(all(key in sections[-1] for key in EXCLUDED), f"Incomplete exclusions in {doc}")
            content = "\n".join(sections[:-1])
            ids = re.findall(r"^\| ([PMWNF]\d\d) \|", content, re.MULTILINE)
            check(Counter(ids) == Counter(EXPECTED), f"Missing or repeated IDs in {doc}")
    builds = json.loads(read(EVIDENCE / "release-report.json"))["builds"]
    check(len({b["api"] for b in builds}) == len(builds) == 8, "Expected eight Paper builds")
    for build in builds:
        api = build["api"]
        expected = {key for key in ALL_IDS if not key.startswith("P")}
        if not api.startswith(("26.3.", "26.4.")):
            expected.remove("W12")
        if not api.startswith("26.4."):
            expected.remove("N02")
        lines = read(EVIDENCE / f"{api}.txt").splitlines()
        actual, sites, owners = set(), Counter(), set()
        for line in lines:
            owner, group, method, detail = line.split(maxsplit=3)
            owners.add(owner)
            if group in GROUPS:
                check(detail[0] == GROUPS[group], f"Wrong group in {api} {line}")
                sites[group] += 1
                actual.add(detail[:3])
        check(actual == expected, f"{api} incorrect set of Core IDs {actual ^ expected}")
        result = dict(re.findall(r"(\w+)=(\d+)", read(EVIDENCE / f"{api}.check")))
        for key, count in {**sites, "errors": 0, "unavailable": 0,
                           "classes": len(owners), "linked": len(owners)}.items():
            check(result.get(key) == str(count), f"{api} incorrect JVM count for {key}")
        called = set()
        for line in read(EVIDENCE / f"{api}.callers.tsv").splitlines()[1:]:
            key, target, count, sample = line.split("\t")
            check(key in actual and (" -> " in sample) == (int(count) > 0), f"Bad caller row {line}")
            if int(count) > 0:
                called.add(key)
        counted = actual - EXCLUDED
        check(counted <= called, f"{api} no static caller evidence for {counted - called}")
        supported = len(counted) + len(PLUGIN)
        check(supported == (51 if "W12" in actual else 50), f"Unexpected count for {api}")
        print(f"{api}  {len(counted)} Core + {len(PLUGIN)} plugin = {supported}, {len(owners)} linked")
    print("Catalog check passed. The counts describe available paths, not performance.")


if __name__ == "__main__":
    main()
