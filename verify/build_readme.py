"""Build complete README and focused Markdown books from the paired wiki pages.
Example: python verify/build_readme.py wiki .
"""
from pathlib import Path
import sys,re
root,out=map(Path,sys.argv[1:3])
out.mkdir(exist_ok=True,parents=True)
order=(root/'order.txt').read_text(encoding='utf8').split()
books={
 'README':('Paper 服务器性能优化','Paper performance toolkit','home compute entityops worldops networkops machineops directions features core mob7 world7 network7 foundation7 brainpaths collision hopperwire networkio sites commands settings tools chunks travel gameplay fieldguide config admin compatibility performance research faq build changelog'),
 'REFERENCE':('命令与配置手册','Command and settings reference','commands settings config'),
 'OPERATIONS':('服主操作手册','Operator handbook','home compute directions features core fieldguide chunks travel tools gameplay admin faq'),
 'TECHNICAL':('底层原理与验证','Technical handbook','core mob7 world7 network7 foundation7 brainpaths collision hopperwire networkio sites compatibility performance research build'),
 'COMPUTE':('200 项计算接口手册','200 compute operations','compute entityops worldops networkops machineops'),
 'CHANGELOG':('更新记录','Release notes','changelog')
}
assert sorted(books['README'][2].split())==sorted(order)
for lang in ['zh-CN','en']:
 def t(a,b):return a if lang=='zh-CN' else b
 def md(book):return book+t('.md','.en.md')
 pages={k:(root/lang/(k+'.md')).read_text(encoding='utf8').strip().splitlines() for k in order}
 for book,(zh,en,keys) in books.items():
  parts=keys.split()
  label=t(zh,en)
  nav='[简体中文]('+book+'.md) · [English]('+book+'.en.md)　/　[Wiki HTML](Wiki.html#'+lang+'/'+parts[0]+') · [Wiki Markdown](wiki/'+lang+'/'+parts[0]+'.md)'
  lines=['# PulseGuard 7.1.0 · '+label,'',nav,'']
  if book=='README':
   lines+=[t('**适用于标准 Paper 1.21.11–26.4.1，已核对 8 个具体构建。** 新装只需要 §plugins/PulseGuard-7.1.0.jar§，使用一份 §settings.yml§。客户端无需安装。可选 Core 需额外启动参数，Folia 不在支持范围内。','**Standard Paper 1.21.11–26.4.1 with eight checked builds.** Fresh installations use §plugins/PulseGuard-7.1.0.jar§ and one §settings.yml§. No client installation. Optional Core needs a startup argument. Folia is unsupported.').replace('§',chr(96)),'',
   t('**[7.1 新增 200 个可调用算法](#pg-compute)**　[实体](#pg-entityops) · [世界](#pg-worldops) · [网络](#pg-networkops) · [机械](#pg-machineops)。默认关闭，离线验证并由调用插件接入后生效。只读示例使用其中 4 项。Core 保持 7.0.0，未新增自动替换游戏方法的补丁。','**[200 callable algorithms in 7.1](#pg-compute)**　[Entities](#pg-entityops) · [Worlds](#pg-worldops) · [Networking](#pg-networkops) · [Machines](#pg-machineops). Disabled by default. Requires offline verification and a consuming plugin. The read-only example uses four. Core stays at 7.0.0 with no new automatic game patches.'),'',
   t('**[7.0 新增 51 项服务端优化](#pg-directions)**　5 项集成在普通插件，46 项使用 Core。八个构建各支持 50 或 51 项。另列 8 项条件改写和 1 项离线优化，不计入总数。可直接查看[实体与寻路](#pg-mob7)、[世界与区块](#pg-world7)、[网络与 NBT](#pg-network7)、[空间与数据结构](#pg-foundation7)，以及之前的[碰撞](#pg-collision)和[漏斗与红石](#pg-hopperwire)。','**[51 server optimizations in 7.0](#pg-directions)**　Five ship in the plugin and 46 use Core. Checked builds support 50 or 51. Eight conditional changes and an offline optimization are listed separately. Jump to [entities and paths](#pg-mob7), [world and chunks](#pg-world7), [network and NBT](#pg-network7), [spatial and data structures](#pg-foundation7), [collisions](#pg-collision) or [hoppers and redstone](#pg-hopperwire).'),'',
   t('**要使用上述底层改动**，把 §PulseGuard-Core-7.0.0.jar§ 放在服务端根目录，启动参数 §-javaagent:PulseGuard-Core-7.0.0.jar§ 加在 §-jar§ 前，重启后执行 §/pulse core§。预生成和共享读取只需普通插件。','**For the internal changes**, put §PulseGuard-Core-7.0.0.jar§ in the server root, insert §-javaagent:PulseGuard-Core-7.0.0.jar§ before §-jar§, restart and run §/pulse core§. Pregeneration and shared reads work with the plugin alone.').replace('§',chr(96)),'',
   t('按[完整功能清单](#pg-features)看适用场景，按[性能实验](#pg-performance)看前后差异。25 个一级命令、98 项设置和 9 项离线选项逐项列出。244 项测试通过。没有多人服 TPS 数据。','Start with the [feature list](#pg-features) and [benchmarks](#pg-performance). This book covers 25 root commands, 98 settings and nine offline options. All 244 tests passed. Multiplayer TPS is unmeasured.'),'']
  lines+=[' · '.join('['+t(a,b)+']('+md(other)+')' for other,(a,b,_) in books.items() if other!=book),'']
  if len(parts)>1:
   lines+=['<a id="pg-toc"></a>','',t('## 本文目录','## Contents'),'']
   for i,k in enumerate(parts,1):
    lines.append(f'{i}. [{pages[k][0][2:]}](#pg-{k})')
   lines+=['']
  for k in parts:
   src=pages[k]
   assert src[0].startswith('# ') and src[1].startswith('[简体中文]'),k
   lines+=['<a id="pg-'+k+'"></a>','','## '+src[0][2:],'']
   fence=False
   for line in src[3:]:
    if line.startswith(('~~~',chr(96)*3)):fence=not fence
    if not fence:
     line=re.sub(r'^(#{2,5}) ',r'#\1 ',line)
     line=re.sub(r'\]\(([a-z0-9_-]+)\.md\)',lambda m:'](' + ('#pg-'+m[1] if m[1] in parts else 'wiki/'+lang+'/'+m[1]+'.md') +')',line)
    lines.append(line)
   assert not fence,k
   if len(parts)>1:lines+=['',t('[回到目录](#pg-toc)','[Contents](#pg-toc)')+' · ['+t('单页阅读','Read this page')+'](wiki/'+lang+'/'+k+'.md)','','---','']
  body='\n'.join(lines).strip()+'\n'
  for anchor in re.findall(r'\]\(#(pg-[a-z0-9_-]+)\)',body):
   assert body.count('id="'+anchor+'"')==1,anchor
  (out/md(book)).write_text(body,encoding='utf8',newline='\n')
  print(md(book),len(parts),'topics',len(body.encode()),'bytes')
