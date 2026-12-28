"""Keep ID, usage, and source reference tables in the two languages in lockstep."""
from generate_compute import operations, ROOT
import re, sys

PAGES = {
    "E": ("entityops", "实体、寻路与村庄", "Entities, paths and villages"),
    "W": ("worldops", "区块、地形与光照", "Chunks, terrain and lighting"),
    "N": ("networkops", "发包、NBT 与界面", "Packets, NBT and interfaces"),
    "M": ("machineops", "容器、红石与碰撞", "Inventories, redstone and collisions")
}
ROWS = list(operations())
for lang in ("zh-CN","en"):
    def t(zh,en): return zh if lang == "zh-CN" else en
    for key,(slug,zhTitle,enTitle) in PAGES.items():
        entries = sorted([row for row in ROWS if row[0][0].startswith(key)])
        assert len(entries)==50
        name=entries[0][1]
        page = ["# "+t(zhTitle,enTitle)+" · 50",
                f"[简体中文](../zh-CN/{slug}.md) · [English](../en/{slug}.md)", "",
                t("先读[计算接口与安全边界](compute.md)。本页各项均默认关闭，供其他插件显式调用。只传入稳定快照和符合方法约定的数据。最后一列是核对过名称的 Paper 26.4.1 #90 相关方法，供定位场景。PulseGuard 不会自动改写这些方法。",
                  "Read the [compute service contract](compute.md) first. All operations are off by default and require explicit plugin calls. Supply stable snapshots and follow the per-method contract. The final column points to related method names verified against Paper 26.4.1 #90. These methods are not automatically patched."),"",
                t("实现与参数边界见源码","Implementation and bounds in")+f" §src/main/java/io/pulseguard/lab/{name}.java§"+t("。对应测试为"," and tests in")+f" §verify/lab/{name[:-7]}Check.java§"+t("。","."),"",
                t("各组索引","Browse")+" · "+" · ".join(f"[{t(z,e)}]({s}.md)" for k,(s,z,e) in PAGES.items() if k!=key),""]
        for part in range(0,50,10):
            batch=entries[part:part+10]
            page += [f"## {batch[0][0][0]} – {batch[-1][0][0]}","",
                     t("| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |",
                       "| ID | Operation and method | Work avoided and conditions | Related method |"),
                     "|---|---|---|---|"]
            for (identifier,method,en,zh,cnNotes,enNotes,paper),host,decl,args in batch:
                related=paper.rsplit("/",1)[-1].replace("#",".")
                assert "#" in paper and "/" in paper and "|" not in "".join((cnNotes,enNotes,zh,en))
                page.append(f"| {identifier} | {t(zh,en)} · §{method}§ | {t(cnNotes,enNotes)} | §{related}§ |")
            page += ["",t("### 调用签名","### Call signatures"),"","~~~java"]
            for row,host,decl,args in batch: page.append(f"// {row[0]}\n{decl};")
            page += ["~~~",""]
        text="\n".join(page).replace("§",chr(96))
        path=ROOT/"wiki"/lang/(slug+".md")
        if "--check" in sys.argv:
            assert path.read_text(encoding="utf8")==text, path
        else:path.write_text(text,encoding="utf8",newline="\n")
print("200 API entries and corresponding signatures in each language")
