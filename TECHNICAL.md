# PulseGuard 7.1.0 · 底层原理与验证

[简体中文](TECHNICAL.md) · [English](TECHNICAL.en.md)　/　[Wiki HTML](Wiki.html#zh-CN/core) · [Wiki Markdown](wiki/zh-CN/core.md)

[Paper 服务器性能优化](README.md) · [命令与配置手册](REFERENCE.md) · [服主操作手册](OPERATIONS.md) · [200 项计算接口手册](COMPUTE.md) · [更新记录](CHANGELOG.md)

<a id="pg-toc"></a>

## 本文目录

1. [Core 底层优化](#pg-core)
2. [实体、路径、体素和物品搬运](#pg-mob7)
3. [世界生成、天光与区段处理](#pg-world7)
4. [区块追踪、网络与 NBT](#pg-network7)
5. [空间扫描、计划刻与常用算法](#pg-foundation7)
6. [实体决策与路径回溯](#pg-brainpaths)
7. [碰撞、射线与最近点](#pg-collision)
8. [漏斗与红石粉](#pg-hopperwire)
9. [区块解包、调色板与发包编码](#pg-networkio)
10. [Core 逐方法改写清单](#pg-sites)
11. [兼容性与验证](#pg-compatibility)
12. [性能实验与复现](#pg-performance)
13. [服务器优化研究与取舍](#pg-research)
14. [从源码构建与复核](#pg-build)

<a id="pg-core"></a>

## Core 底层优化

Core 是可选的 Java 启动组件。它使用 [JVM 类转换接口](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/ClassFileTransformer.html)，只在类初次加载时处理内存中的字节码。已编译的 Paper 文件、世界存档与游戏资源不变。建议先在世界副本和原有插件组合上验证。

7.0 新增四组。要排查所有涉及同一子系统的改动，先读[清单](wiki/zh-CN/directions.md)。例如旧的物品感知在 `ai`，新的完整邻居排名在 `mob`。同时排查可用 `-Dpulseguard.core.disable=ai,mob`。旧的整数编码在 `packet`，新视野差集在 `network`。禁用其中一组不会自动禁用另一组。

### 安装与撤销

1. 正常停服。将 `PulseGuard-Core-7.0.0.jar` 放在服务端根目录，和 Paper 的 JAR 同级。普通插件仍留在 `plugins/`。
2. 在现有 Java 启动命令的 `-jar` 前加入下方参数。保留现有内存、GC 和启动选项。示例中的 `paper.jar` 换成自己的服务端文件名。
3. 看启动日志是否出现 `[PulseGuard Core 7.0.0]`，进服后执行 `/pulse core`。如果面板无法编辑 JVM 参数，直接使用普通插件。
4. 回退时停服并移除 `-javaagent` 参数，再正常启动。先去掉参数，再移动文件，否则 JVM 可能因找不到文件而无法启动。插件重载不会卸载已生效的类修改。

~~~sh
java -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

### 按方向单独排除

使用 Core 时，已通过指纹校验的组默认参加转换。排查时只需修改 JVM 参数，保留一份 `settings.yml`。以下例子排除漏斗和红石，再用同一台机器、同一输入比较结果。

~~~sh
java -Dpulseguard.core.disable=hopper,wire -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

| 组名 | 适合单独排查的场景 |
|---|---|
| `ai` | [拾取目标与 Brain 活动条件](#pg-brainpaths) |
| `path` | [路径节点次序和可达性](#pg-brainpaths) |
| `collision` | [射线、扫掠、形状最近点](#pg-collision) |
| `hopper` | [槽位判定和接收容器](#pg-hopperwire) |
| `wire` | [导电判断与粉线连接](#pg-hopperwire) |
| `chunk` | [区段解包和调色板转换](#pg-networkio)，不关闭主插件预生成 |
| `packet` | [变长整数和定宽位集](#pg-networkio)，不修改离线压缩选项 |
| `mob` | [近邻感知、属性、碰撞、寻路与漏斗](#pg-mob7) |
| `world` | [世界生成、天光、区段、流体与结构](#pg-world7) |
| `network` | [视野追踪、发包、NBT 与标识符](#pg-network7)，与普通插件 `network.enabled` 独立 |
| `foundation` | [空间、文本、容器、计划刻、地图与权重](#pg-foundation7) |

用英文逗号分隔，大小写不敏感。排除某组会保留相关类的完整原字节，同类的其他改动也一并撤回，以免提交未经校验的组合。`/pulse core` 将主动排除与指纹不匹配分开报告。拼错组名时本次整个 Core 不注册，普通插件仍可用。删除该属性并重启恢复。`/pulse reload` 无法修改已加载的类。

### 基础优化与适用边界

| 类型 | 原调用中的开销 | 替换后仍执行的工作 |
|---|---|---|
| `enum` 只读枚举 | 每次调用 `values()` 复制数组 | 每个类首次解析一次，之后仍按原顺序逐项执行循环体 |
| `plane` 水平邻居 | 获取水平面的迭代器并反复调用 hasNext 和 next | 首次读取服务端给出的顺序，后续按整数下标遍历，保留跳过与提前结束 |
| `event` 空监听 | 为没有接收者的指定事件准备 Bukkit 包装、位置及事件对象 | 每次读取当前监听表。有监听者时执行原构造和派发 |
| `scalar` 对象哈希 | `Objects.hash` 接收可变参数数组，原始数值可能装箱 | 先读完全部字段，按原顺序计算每一项的哈希与整数溢出 |
| `stream` 顺序短路 | 直接构造 Stream 管线并进行 anyMatch | 已识别的常见列表使用迭代器与原谓词，首个命中即返回。其他列表仍使用原 Stream |

### 枚举与水平邻居

`Direction.values()`、`EquipmentSlot.values()` 等在公开调用中仍返回独立副本。Core 只接受已核对的只读数组循环，拒绝数组外传和临时变量的额外访问。[JVM 动态常量](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/invoke/ConstantBootstraps.html)在首次解析后复用结果。整体思路参考 [Lithium 对枚举数组的讨论](https://github.com/CaffeineMC/lithium/wiki/Configuration-File/de76c83afc3440e38c1573385be69f4a64079bc3)。

水平循环处理另一种开销。通过 [Guava Iterables.toArray](https://guava.dev/releases/33.4.8-jre/api/docs/com/google/common/collect/Iterables.html) 从 `Direction.Plane.HORIZONTAL` 取得当前顺序，避免假定北、南、东、西的次序。替换迭代器局部变量与对应栈映射帧，进入循环体之前递增下标。流体坡度、红石信号、铁轨连接、脚手架支撑、甘蔗与藤蔓检查、部分 AI 和世界生成中的原判断继续运行。26.4.1 #90 检出的 56 次水平迭代器调用有 36 处满足完整条件。

### 哪些事件会跳过构造

| 事件 | 触发场景 | 仍然保留 |
|---|---|---|
| `EntityInsideBlockEvent` | 23 个方块类的实体进入逻辑，含漏斗、蛛网、压力板、气泡柱、铁轨、传送门等 | 原方块效果、传送和伤害等后续流程 |
| `EntityPathfindEvent` | 寻路前检查 | 世界边界与路径算法 |
| `PreCreatureSpawnEvent` | 自然生成预检 | 原始生成前提，监听器仍可取消或中止 |
| `ExperienceOrbMergeEvent` | 经验球尝试合并 | 原数量、合并条件和实际合并 |
| `SheepRegrowWoolEvent` | 羊进食后恢复羊毛 | 原有生长流程 |
| `EntityToggleSitEvent` | 熊猫坐下 | 原坐下状态变化，其他动物分支不改 |

每次读取 `HandlerList.getRegisteredListeners()` 的长度。哪怕仅有一个统计监听器，仍按原逻辑派发。启用农场寻路、生成热点或掉落合并统计会让相应分支失去部分收益。未缓存监听状态。绕过标准监听表观察事件构造的第三方工具可能感知差异。原版漏斗搬运、红石更新、区块刻、刷怪率与 AI 频率均未在此处降频。

### 对象哈希与列表查询

仅替换整个方法恰好等于 `Objects.hash(字段…)` 的已核对形状。先把字段读到局部变量，再从 1 开始逐项乘 31 加字段哈希，保留 null、NaN、正负零与溢出语义。即使某个引用字段的 hashCode 修改后续字段，这次运算也使用调用前读出的值。没有缓存对象哈希。覆盖的类随版本变化，见[全部位置](#pg-sites)。语义依据 [Java Objects](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Objects.html)。

铁傀儡感知、深睡判定、附魔槽位检查只替换直接的 `anyMatch`。保留原 lambda、捕获的槽位参数、比较顺序和短路规则。睡眠人数的 filter 和 count 仍由原方法执行。已知列表包括 ArrayList、Arrays.asList、部分 List.of、Guava 不可变列表和 fastutil ObjectArrayList。列表应在判断期间保持稳定。遇到其他实现会走原有 Stream。

### 指纹、计数与排错

- 内置清单核对完整类名、输入 SHA-256 和输出 SHA-256。初次加载时检查，未知输入或转换异常时返回原类。无动态附加或重转换接口。其他启动组件在之后再次改写的结果超出验证范围。
- `/pulse core` 报告提交的类、各组改写位置数和启动排除情况。实际运行时可能仍有类尚未加载。指纹跳过可以是跨版本同名类，也可能是第三方已修改。计数不等于执行次数或节省时间。
- 开启前后对比相同装置的红石更新顺序、流体扩散、保护插件取消行为、物品与经验数量。出现 VerifyError 或链接异常时移除启动参数重启。参见[验证结果](#pg-compatibility)、[实测方法](#pg-performance)和[常见问题](wiki/zh-CN/faq.md)。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/core.md)

---

<a id="pg-mob7"></a>

## 实体、路径、体素和物品搬运

本页列出 7.0 增加的 13 种机制。它们由 [Core](#pg-core) 的 `mob` 组提供，普通插件无需调整感知、寻路、碰撞或漏斗频率。请对照[原有感知和回溯](#pg-brainpaths)、[碰撞几何](#pg-collision)与[漏斗和红石](#pg-hopperwire)区分生效位置。

### 实体感知与属性

| 编号 | 实际工作 | 保留规则和代价 |
|---|---|---|
| M01 | `Sensing` 内部的可见和不可见 ID 集合从预期 2 项开始分配。目标少时，实体常驻的整数数组和清空范围都变小 | 仍使用两套原生 fastutil 集合，逐刻清理。密集目标首次写入可能触发几次额外扩容。没有延长可见性缓存时间 |
| M02 | `NearestLivingEntitySensor.doTick` 在普通 ArrayList 有 32 至 65,536 项时，为完整生物列表计算一遍距离键，按下标稳定归并，再用置换环重排原列表。已有序时直接结束 | 后续 AI 仍能看到所有候选。相等距离保留遇见次序，按 Double.compare 处理带符号零与 NaN。临时数组最多约 16n 字节加数组头。短列表、自定义列表和过大列表仍使用原排序 |
| M03 | `AttributeInstance.calculateValue` 读出基础值后，若分类修饰表全空，跳过加法、基础乘法和总乘法三轮遍历，直接执行原有属性值校正 | 只在修饰表没有任何分类时采用。分类仍存在但内容被清空时走原路径。属性上限、脏标记、网络同步与修饰顺序不变 |

M02 解决的问题与 6.0 的最近可见物品选择不同。物品感知找到一个可见目标即可结束，生物感知必须把完整、有序的列表写入记忆。大群生物站立有序时需要关注临时数组分配。分支服若在一次排序中修改坐标或让距离函数带有额外行为，需要独立验证。

### 寻路搜索与邻居评估

| 编号 | 生效点 | 省去的工作与约束 |
|---|---|---|
| M04 | `PathFinder.findPath` 选择搜索结果 | 两种没有捕获对象的比较器链各自在首次使用时构建一次。已到达时按长度，未到达时按距目标远近再按长度。保留原比较器和原平局次序，不跨搜索保存节点 |
| M05 | `BinaryHeap.clear` 清空开放堆 | 清除旧活动区间中 1 到 size−1 的节点引用，避免闲置数组持续持有上次搜索分支。保留第 0 格以兼容空堆 peek 的既有返回。需要额外清空写入，且第 0 格或其他结构仍可能持有节点链 |
| M06 | `WalkNodeEvaluator.checkNeighbourBlocks` 分类邻居危险 | 从被核对方法中提取伤害、火、熔岩、水和谨慎通行的映射，以枚举序号查询结果。只缓存种类间的固定关系。保持 24 个邻居的读取次序与首次命中规则。未识别的类保留原逻辑 |
| M07 | `WalkNodeEvaluator.hasCollisions` 计算碰撞缓存缺失项 | 每个评估器绑定一个回调，用 fastutil 传入的查询键取得 AABB。无需为每个候选捕获新的碰撞箱。沿用原始映射和碰撞调用，不跨世界复用判定结果 |

这组优化不调整 A* 的预算、节点代价或路径接纳规则。M05 主要针对内存，需同时观察保留堆和清空耗时。M07 的实际分配收益取决于即时编译器是否已经消除了原闭包。

### 碰撞形状与运动

- **M08　体素范围填充**。`BitSetDiscreteVoxelShape.withFilledBounds` 对合法的整块、完整切片或连续 Z 行使用 BitSet 范围设置。填满 16 × 16 × 16 形状只需一次范围设置，内部仍按机器字写入。保留原始边界字段，非法坐标和索引可能溢出时交回原循环。
- **M09　列首尾查询**。`DiscreteVoxelShape.firstFull` 和 `lastFull` 共用同一种列搜索。对位集形状的 Z 轴使用正向或反向置位搜索，并把结果限制在目标列。空列仍返回深度或零。其他轴、深度小于 8、索引不安全或有可能额外跨过 1,024 位以上的远端稀疏数据时，保留原逐格遍历。
- **M10　向量投影**。`Vec3.projectedOn` 对两个原生 Vec3 只求一次轴长平方，并合并两次缩放的对象构造。仍逐分量先乘点积再乘倒数，避免重组运算造成舍入差异。零轴直接返回原轴对象，子类保留虚方法调用。

### 漏斗与地面物品

- **M11　按槽位区间判断容量**。`HopperBlockEntity.isFullContainer` 对普通容器直接按索引读取，跳过平坦槽位列表的查表、间接寻址和超出槽位缓存范围后的临时数组。带朝向的容器继续调用 `getSlotsForFace`，保留重复下标、面与顺序。达到首个未满槽即按原逻辑返回。
- **M12　吸入口相交**。`HopperBlockEntity.entityInside` 将物品碰撞箱的平移和严格相交判断合在一起。原生箱不创建临时平移箱，接触边界依旧不算进入。自定义箱沿用原始方法。吸入口形状、搬运、冷却与事件入口不变。
- **M13　掉落物合并预筛**。`ItemEntity.areMergable` 先按原方法检查物品类型，类型不同时省去数量和最大堆叠组件读取。同类物品仍按原逻辑检查容量和全部组件，类型判断可能重复。适合混合掉落区，同种物品占多数时应复测。

### 实验与回退

在 1.21.11 #133 和 26.4.1 #90 上独立运行实际 Paper 类和注册表。两端分别比较原版与本组转换，各项结果摘要相同。对照程序 `verify/MobProbe.java` 只初始化注册表。必要时在内存中为四种测试物品补齐堆叠上限，不载入玩家世界。

| 测量 | 原版 | 启用本组 |
|---|---|---|
| 初始可见与不可见集合的整数数组槽位总数 | 66 | 10 |
| 固定输入的 500 项完整排序，距离函数调用 | 7,162 | 500 |
| 512 项开放堆清空后，数组直接保留的节点引用 | 512 | 1 |

每端 101,365 项包括 13 组排列、6 个基础属性、40 个短搜索、5 个堆、1,600 个形状、48,000 次列首尾组合、25,000 组投影、25,000 组吸入口相交、629 组容量和 1,072 组物品合并。排列和吸入口直接调用抽出的计算，搜索只测试结果选择，不代表完整 AI 循环。另用内存测试上下文复核两端各 10,000 组真实邻居评估和 2,000 次碰撞缓存调用。后者十种不同碰撞箱均只触发十次实际回调。操作数量不能直接换算为整服 MSPT。

在[构建环境](#pg-build)中准备 `PAPER_CP`，用同一版本分别运行两个进程。Windows 需改用分号分隔类路径。逐行比较以 `RESULT` 开头的记录，`WORK` 用来比较操作数量。运行时还需检查 `/pulse core` 与[类清单](#pg-sites)。

~~~sh
javac -proc:none --release 21 -cp "$PAPER_CP" -d build/mob-probe verify/MobProbe.java
java -Xverify:all -cp "build/mob-probe:$PAPER_CP" MobProbe false
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "build/mob-probe:$PAPER_CP" MobProbe true
~~~

实服应在同一世界副本检查遮挡、等距目标、附加属性、不同地面危险、漏斗朝向和不同组件的物品合并。需要隔离时，在 `-jar` 前添加 `-Dpulseguard.core.disable=mob` 并重启。涉及该组的整个类均保留原字节，可能同时排除旧组的部分改动。

### 源码对照

- Leaf 的[视线集合过期处理](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0183-Use-direct-iteration-on-Sensing.tick.patch)、[属性更新](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0146-optimize-attribute.patch)及[归档的生物距离排序](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0169-Smart-sort-entities-in-NearestLivingEntitySensor.patch)涉及缓存、脏属性和分组排序。这里保留原过期周期和同步规则，排序使用稳定下标归并。
- Lithium 的[路径评估](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/WalkNodeEvaluatorMixin.java)、[漏斗库存处理](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/HopperBlockEntityMixin.java)和[实验性掉落物合并](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/experimental/entity/item_entity_merging/ItemEntityMixin.java)展示了减少查询候选和重复扫描的不同路线。这里保留世界读取、容器回调与实体选择的原始入口。
- Moonrise 的[形状数据缓存](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/DiscreteVoxelShapeMixin.java)与[位集遍历](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/BitSetDiscreteVoxelShapeMixin.java)展示了形状底层布局。范围填充和列边界搜索直接使用已有位集。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/mob7.md)

---

<a id="pg-world7"></a>

## 世界生成、天光与区段处理

**适用范围**　W03 / W04 / W06 仅作条件路径展示，未计入 51 项。调用入口或触发条件的限制见[排除说明](wiki/zh-CN/directions.md)。

这些算法属于 [Core](#pg-core) 的 `world` 组。安装后按需加载，不要求减少随机刻、流体更新或区块请求。执行 `/pulse core` 检查装载情况。要单独排除这组改动，在 `-jar` 前加 `-Dpulseguard.core.disable=world`，完整重启。排除按整个类生效，共用 `PalettedContainer` 的重编码改动也会随之停用。

### 生物群系与气候

#### W01　八个候选角点共用坐标前缀

`BiomeManager.getBiome` 对最近的八个四分区网格角点计算扰动距离。沿 X 分两组，再按 Y 分四组，每组中两个 Z 候选复用相同的前两步。每次查询调用服务端原有步进函数的次数从 64 降至 54，即 2 次 X 前缀、4 次 XY 前缀和每角点剩余 6 次。没有在不同查询之间保存种子或答案。

仍按原有顺序比较全部八个候选，各轴扰动使用服务器的 `getFiddle`，距离平方仍按 Z、Y、X 顺序求和，相等时先出现者获胜。旧版的方块坐标入口与新版的整数入口分别验证。开发中测试过提前排除远角点，额外分支在本机拖慢循环，最终保留前缀复用。

#### W02　固定七轴气候距离

`Climate.RTree.Node.distance` 评估一个空间节点到目标气候点的距离。将固定七次的循环展开，按原顺序计算每轴的距离，再对七个平方项求和。继续使用该构建的 `Climate.Parameter.distance`，保留版本间端点差异、新版数组长度检查和 long 整数溢出语义。没有修改树结构、候选排序或自定义度量入口。若 JVM 已经展开循环，收益可能有限。

### 天光列

#### W03　把相同高度按整字填充

`ChunkSkyLightSources.fill` 在整片列的天光高度一致时，先构造一个重复的 64 位模式，再逐字写入。以 9 位高度为例，一个字容纳 7 项，256 列只需处理 36 个完整字和 1 个尾字。原有高位空隙与尾字未使用的位逐位保留。只有类型精确匹配 `SimpleBitStorage` 且值可用当前位宽表示时才采用整字写入。

#### W04　直接归约天光列极值

`getHighestLowestSourceY` 只求最高值，按压缩字扫描，无需逐项换算字下标。全零字一次处理，遇到当前位宽能表示的最大值即可结束。只读有效槽位，仍由原始方法处理最低高度与向世界下方延伸的哨兵值。自定义存储继续逐项读写。部分服务端通常调用其他光照路径，实际收益取决于这两个方法的调用频率。

### 区段写入与统计

#### W05　相同状态写回省去计数维护

`LevelChunkSection.setBlockState` 先照常完成调色板写入、加锁和必要扩容。旧状态与新状态是同一非空对象时，省去先减后加的非空方块、随机刻和流体计数。仅适用原回调已明确对相同状态直接返回的类。不同状态仍保留全部回调，包括特殊碰撞和随机刻列表维护。

#### W06　小调色板的局部直方图

`PalettedContainer.count` 对 4,096 项、至多 8 位的标准存储建立临时频次表和首次出现顺序表。每个不同编号只向原哈希表累加一次，再按原表遍历结果回调。两个编号交替时，哈希表更新从 4,096 次变为 2 次。两个数组的元素区最多占 1,280 字节。大编号存储、小容器、第三方实现和单值专用路径保留原算法。

这里统计的是编号出现次数。[区块重编码](#pg-networkio)解决的是变更调色板后如何换算编号。两项使用不同的输入条件与输出。

### 流体和方块属性

#### W07　一次流体扩散内记录附近落水口

`FlowingFluid.SpreadContext.isHole` 将中心附近 5 × 5 个水平位置的未知、否、是三种状态放进一个 long 的 50 位中。首次查询调用原方法计算，已知位置不再构造捕获参数的回调或探测哈希表。外部位置继续使用原缓存。键仍来自服务端自己的相对坐标函数，记录随本轮扩散上下文释放，不跨刻复用。每个上下文额外持有一个 long，原远处缓存仍存在。

#### W08　沿属性内部索引寻找下一值

`StateHolder.cycle` 对标准整数、枚举属性先读内部编号，确认编号在范围内且确实指向当前值后，按原列表取下一个值，末尾回到开头。避免从头逐项比较。布尔、自定义属性或编号不符时使用原列表查找。年龄、朝向仍按服务器的顺序循环，状态切换继续经过 `setValue`。

### 结构生成与查询

#### W09　不可变结构件列表的点包含查询

`PiecesContainer.isInsidePiece` 的列表在构造时经 `List.copyOf` 固定。按下标访问结构件，省去为每个查询创建列表迭代器。每一步仍读取当前包围盒并测试目标，首个命中即结束。结构移动后不会读到先前包围盒。

#### W10　单次扫描合并结构包围盒

`calculateBoundingBox` 复制首个包围盒，再逐件扩展新的结果，绕开流、映射和收集过程。不会覆盖原件。首个包围盒若为子类，使用原合并入口复制，避免依赖可能被重写的坐标访问器。可为空的旧版容器仍走原空集合处理。

#### W11　结构模板的已命中分类直接返回

模板 `StructureTemplate.Palette.blocks` 按方块查缓存。已有列表直接返回同一个对象，省去为命中构造计算回调。未命中仍通过原并发映射的 `computeIfAbsent` 原子建立列表。首次请求多做一次查表，重复模板或拼图块较多时更值得测量。

### 生成高度图

#### W12　用位掩码记录当前列还缺哪些高度

针对核对过的 26.3 及以后构建的 `Heightmap.primeHeightmaps`。对于包含 1–31 项的 `EnumSet`，按枚举顺序建立一次高度图数组，每列用整数位记录仍待处理的图。按最低有效位顺序访问谓词，命中就清位，不再为每列复制、删除和搬移列表项。最后一项完成后进入下一列。较早构建初始化与遍历结构不同，保留原函数。空集合和其他集合实现也保留原路径。

### 研究依据与验证

- [C2ME 的角点精度检查](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/src/jmh/java/natives/accuracy/BiomeAccessAccuracy.java)提供了逐次比较坐标结果的例子。[C2ME 访问层](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-opts-natives-math/src/main/java/com/ishland/c2me/opts/natives_math/mixin/MixinBiomeAccess.java)中有关替换的片段在该提交中被注释掉了。[Leaf 归档补丁](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/removed/1.21.3/server/0063-Moonrise-Optimise-BiomeManager-getFiddle.patch)研究的是单次扰动值计算。W01 复用的是多个候选共享的中间计算。
- [Moonrise 区段统计](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/block_counting/BitStorageMixin.java)还需保存随机刻方块的位置。W06 仅替换只需要频次的计数入口，保留 Moonrise 的坐标统计。[Lithium 高度图更新](https://github.com/CaffeineMC/lithium/blob/fbfec7183add28abc45f90f8a28e3685ca8c72ec/common/src/main/java/net/caffeinemc/mods/lithium/common/world/chunk/heightmap/CombinedHeightmapUpdate.java)按条件缩小待更新集合。W12 对应批量初始化场景，保留原谓词顺序。

| 对照项目 | 每个端点的记录 | 验证范围 |
|---|---|---|
| W01、W02 | 80,000 个坐标，10,000 个气候距离 | 代理采样器记录最终坐标，气候使用固定节点和不同输入 |
| W03、W04 | 1,800 组整字，3,600 个极值 | 九种世界高度，随机高位和尾字 |
| W05、W06 | 16,384 次区段写入，891 条统计回调 | 原状态、随机刻标志与回调顺序 |
| W07、W08 | 2,250 次落水口检查，256 次属性组合 | 水、岩浆、内存邻接读取次数、作物年龄与箱子朝向 |
| W09–W11 | 4,000 个点，20 个包围盒，80 次缓存命中 | 矿井房间和空模板的重复访问 |
| W12 | 47 份高度图 | 一个区段的内存原型区块。旧端保留原方法 |

源码包的 `verify/ProbeWorld.java` 使用实际 Paper 类和内存测试数据。在 1.21.11 #133 与 26.4.1 #90 分别比较原类和启用本组改写的输出，同一版本的 12 组摘要均相同。复验时按[构建说明](#pg-build)准备对应实现类和依赖，分别在独立 JVM 中运行 `ProbeWorld`，逐行对照 `RESULT`。仅初始化注册表，未运行服务端主程序。实服验收仍需用同一世界种子比较地形、群系、结构边界、作物与液体装置，并测量生成耗时和分配率。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/world7.md)

---

<a id="pg-network7"></a>

## 区块追踪、网络与 NBT

**适用范围**　N01 / N02 仅作条件路径展示，未计入 51 项。调用入口或触发条件的限制见[排除说明](wiki/zh-CN/directions.md)。

这组优化面向区块可见性计算、出站字段、NBT 数据与资源标识符。安装 [Core](#pg-core) 并重启后，执行 `/pulse core` 检查 `network` 组。基础插件可以独立运行。6.0 的区段和变长整数改动仍归 [chunk 与 packet](#pg-networkio)。每个编号表示独立的计算或存储方式，同一方式应用到不同数组类型仍共用一个编号。

### 区块追踪

#### N01 按列计算视野差集

玩家切换区块时，`ChunkTrackingView.difference` 要按顺序告诉调用方哪些坐标开始进入视野、哪些离开。原实现对相交视野的联合包围矩形逐格检查两次。对于标准 `Positioned` 视野，固定 X 后，满足距离条件的 Z 必为一个连续区间。Core 计算新旧区间的两个端点，按坐标顺序只发出两者不重叠的部分。半径为 d 时使用 `d² − 1` 处理严格小于号，同时保留两格边距与原 X、Z 遍历顺序。

| 相同视距，向东移动一个区块 | 原逐格包含判断次数 | 新算法处理列数 | 两者相同的增减回调数 |
|---|---|---|---|
| 8 | 760 | 20 | 38 |
| 16 | 2,520 | 36 | 70 |
| 32 | 9,112 | 68 | 134 |

这是指定几何输入的操作数。仍需计算每列的范围和执行全部增减回调。只处理 1 到 128 的视距、中心各轴绝对值不超过 2,000,000 且包围框相交的标准视野。其他情况回原方法。小半径和大幅跳跃的收益可能很小。

#### N02 用最近点判断矩形邻域

当 `containsChunkAround` 查询一个矩形内是否至少有一个可见区块时，将视野中心的两轴分别夹到矩形边界内。可见性随每轴距离单调变化，所以只需调用一次原始 `contains`。例如完全位于视野外的 9×9 区域从 81 次检查减少到 1 次。已核对的构建中，仅 26.4 #71、26.4.1 #74 与 #90 有这个入口。非标准视野、负数扩展、超过 1,024 格的单侧扩展或异常坐标仍按原逻辑处理。

两项都保留发送目标、可见半径和回调顺序，不更改区块票据、模拟距离与地形生成。部分 Paper 路径通过 Moonrise 维护区块，可能不会进入这两个方法。核对是否适用时可从 [Paper 的 ChunkMap 接入点](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/server/level/ChunkMap.java.patch#L72-L94) 与当前负载调用栈开始。

### 出站编码

#### N03 短 ASCII 文本直接写入

`Utf8String.write` 原先申请临时 ByteBuf，编码后再复制进目标缓冲区。纯 ASCII 的 UTF-8 字节数等于字符串长度。对于长度不超过 4,096 的不可变 String，在字符限制和 UTF-8 字节限制均满足、目标可写且至少有长度加 5 的可用空间时，直接写 VarInt 长度和 ASCII 数据。中文、表情、可变字符序列、过长输入、只读或紧边界缓冲区仍由原编码器处理。用额外的字符判定换取一次临时缓冲区申请与复制的消除。

#### N04 枚举集合直接生成掩码

`FriendlyByteBuf.writeEnumSet` 仍按枚举声明顺序测试成员。直接向最终字节数组的相应位写 1，避免创建 BitSet、其内部 long 数组及后续转换。首个枚举占第一字节的最低位，最后一个字节多余的高位保持为零。仅对标准 FriendlyByteBuf 和 RegistryFriendlyByteBuf 启用，其他子类继续调用原来的可覆盖方法。

[Velocity 的出站字符串](https://github.com/PaperMC/Velocity/blob/e91d99da3b8f62f3e668799ea81037338589d08a/proxy/src/main/java/com/velocitypowered/proxy/protocol/ProtocolUtils.java#L317-L321) 展示了先得到长度再写入的方式。这里没有改动帧边界、压缩阈值、加密流程、入站检查或跨玩家共享数据。两项都只减少构造数据包的 CPU 和临时内存，网络字节数保持不变。

### NBT 容器

#### N05 复用单次遍历的键值游标

`CompoundTag.sizeInBytes` 和普通 `write(DataOutput)` 对实际类型恰为 fastutil Object2ObjectOpenHashMap 的表使用可复用游标。大小统计无需每项创建独立条目，写入时直接得到值，消除逐键再查表。游标在下一项前消费完毕，保留顺序、按名称写入与结束标记。普通 Map 和子类保留其原遍历。参见 [Paper 的复制路径](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/nbt/CompoundTag.java.patch#L27-L35) 和 [Moonrise 的写入路径](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/nbt_rw/CompoundTagMixin.java#L38-L65)。

#### N06 不可变标量列表整批复制

`ListTag.copy` 检查底层恰为 ArrayList、长度至少 8 的列表。若全部元素实际类型相同，且为 IntTag、ByteTag、LongTag 或 StringTag，逐项调用 `copy` 只会返回原对象。直接复制引用数组，返回独立可修改的新列表。检查类型仍需线性时间，省去逐项复制调用与逐次追加。含可变数组、嵌套容器、空引用或混合元素的列表保留深复制。

#### N07 直接取得指定类型的子容器

`getCompoundOrEmpty` 和 `getListOrEmpty` 在原表查询后直接检查实际类型，命中返回该子容器本身。原先成功路径要先构造 Optional 再解包。缺失或类型错误时仍创建全新的空容器。不会把多个调用的默认值合并到同一个对象。

### SNBT 与二进制数据

#### N08 单次扫描判断键名是否需要引号

`StringTagVisitor` 处理键名时，保留原始 true 与 false 的大小写检查，将已核对的固定 ASCII 正则替换成一次字符扫描。首字符只允许英文字母、点和下划线，后续额外允许数字、加号和减号。省去每个键的 Matcher 分配。空键、非 ASCII 键和特殊符号仍会进入转义流程。

#### N09 将字符串直接追加到输出

`StringTagVisitor.visitString` 直接把输出构建器交给 `StringTag.quoteAndEscape`。无控制字符、引号和反斜线的普通文本一次追加整个字符串，避免中间构建器和字符串。转义字符仍按原有引号选择和编码方式处理。若特殊字符接近结尾，预检查本身也有成本。

#### N10 按绝对位置读取字节缓冲区

`NbtOps.createByteList` 读取的是完整容量。若 limit 已等于 capacity，按绝对下标直接读入新数组，省去 duplicate 视图。limit 较小时仍复制视图后清除该视图的限制。保留原缓冲区的位置、标记和限制，返回数组继续独立持有数据。

### 资源标识符

#### N11 复用短标识符文本

`Identifier.toString` 对长度不超过 128 的 `namespace:path` 延迟保存一次拼接结果，后续可直接返回。标识符本身不可变。增加一个实例引用字段，短文本可能保留到标识符回收。没有全局缓存，多个线程首次访问时允许重复计算。对照 [Leaf 标识符补丁](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0272-Cache-identifier-toString-and-hash.patch#L27-L38)，这里只保留短文本，不缓存哈希。

#### N12 合并本地化键拼接

带前缀或前后缀的 `Identifier.toLanguageKey` 从两层字符串拼接改为单次拼接，直接使用命名空间和路径。保留点号和空值转换语义。避免创建中间的 `namespace.path`，无需保留任何语言或玩家状态。只改写符合预期分隔符和参数签名的调用。

### 列表写出与数组编辑

#### N13 内联混合列表的匿名复合标签

普通 `ListTag.write(DataOutput)` 在混合列表中用空键复合标签包装非复合元素。现在按相同次序直接写类型、空键、值和结束标记，省去临时 CompoundTag 和单条目 Map。已有空键包装的元素仍再包一层，普通复合标签直接传递。参照 [Moonrise 的列表写出](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/nbt_rw/ListTagMixin.java#L65-L89)。已走 Moonrise 专用写入的路径不会重复经过这项优化。

#### N14 直接搬移原始数组切片

删除 ByteArrayTag、IntArrayTag 或 LongArrayTag 中的一项时，在原先取出该项并完成下标检查后，直接建立已知类型的目标数组，复制前后两段有效数据。省去通用数组删除工具的类型分派。仍需分配新数组并搬移其余元素，删除顺序、返回值及原数组持有者看到的数据保持不变。

### 复核与回退

- `NetworkPassTest` 对照逐格视野算法、矩形边界、所有 UTF-16 单元作为首字符和后续字符的键名、转义、缓冲区标记、容器回退与数组删除顺序。
- 使用 1.21.11 #133 和 26.4.1 #90 的实际类，分别比较未修改与改写后的结果。每端 2,048 组视野差分、195 组 UTF-8 输入、17 个枚举的全部 131,072 个子集、512 轮 NBT 与标识符组合。26.4.1 另测 65,536 个矩形。各版本前后结果文件逐字节一致。
- `verify/NetworkProbe.java` 需要与构建匹配的实现类和运行依赖。按[复核步骤](#pg-build)编译，传一个输出文件名。测试只引导注册表，不启动服务器主程序。分别加和不加 Core 参数运行，比较二进制文件，检查日志中 `transformed` 是否从 false 变为 true。
- 在服务器副本测试跨区块移动、传送、物品存档、计分板和协议转换。需排除该组时在 `-jar` 前加 `-Dpulseguard.core.disable=network` 并重启。按类整体保留，可能连带排除 FriendlyByteBuf 中的其他改动。实服吞吐量、MSPT 和带宽仍需在相同负载下独立测量。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/network7.md)

---

<a id="pg-foundation7"></a>

## 空间扫描、计划刻与常用算法

**适用范围**　F07 / F09 / F15 仅作条件路径展示，未计入 51 项。调用入口或触发条件的限制见[排除说明](wiki/zh-CN/directions.md)。

本页 15 项属于 `foundation` 组。前提是装有匹配的 [Core](#pg-core)。在服务端启动行加入 `-Dpulseguard.core.disable=foundation` 并重启可撤回这一组。改动只作用于列出的内部方法。建议用 [spark](https://docs.papermc.io/paper/profiling/) 先确认对应路径是否占用 CPU 或分配内存。

### 从方块扫描到坐标转换

| 编号 | 原理 | 需要核对的边界 |
|---|---|---|
| F01 | `Cursor3D.advance` 逐格沿 X 前进，到行尾才向 Y 进位，平面结束再向 Z 进位。原先每个位置都要做两次整数除法和两次取余 | 扫描次序、边角分类与终止位置不变。宽高异常或计数溢出时回到原路径 |
| F02 | `SectionPos.blockToSection` 直接保留高 22 位 X，将 Z 的有效位组整体移到目标位置，单独扩展带符号的 Y | 负高度必须保留符号。测试覆盖全部 4,096 种打包高度和随机水平坐标 |
| F03 | `Mth.wrapDegrees` 输入在左闭右开区间 [-180,180) 内时直接返回，省去浮点余数运算 | 180 仍归一为 -180。负零、无穷和 NaN 与原实现对照，不降低角度精度 |
| F04 | `Mth` 用前导零计数求整数位宽。向上取整使用 n−1 的位宽。向下取整直接取最高有效位 | 非正数的对数交给原方法，容量上界保留 32 位溢出规则。三个相关入口归为同一项 |
| F05 | `ARGB.average` 保留两个颜色共同的位，只将不同位向右移动，并屏蔽四个通道的最低位 | 等于分别对四个通道求整数平均，包含透明度。不使用近似色表 |

### 纯文本、换行与过滤

- **F06 格式码预检**。`StringUtil.stripColor` 用字符串搜索定位格式引导符。找不到时直接返回，有标记时保留 Paper 的完整正则替换。包含大量样式的文本可能需要额外搜索。
- **F07 换行语法**。行数扫描将 CRLF 合作一次，保留单独的 CR、LF、垂直制表、换页、NEL 与两个 Unicode 分隔符。判尾只看最后一个字符。空字符串仍为零行。
- **F08 文本过滤**。逐字符调用相同的字符许可方法，遇到第一个被剔除字符才建立构建器，随后整段追加有效内容。保留允许换行参数以及 UTF-16 代理项，不绕过聊天验证或协议长度检查。

### 容器和队列

- **F09 动态列表清空**。仅限实际类型为 `NonNullList`、底层为普通 `ArrayList` 且没有默认值的动态列表。直接清空底层数组，省去逐个从头删除产生的搬移。固定槽位、子类、自定义后端走原方法。不能据此推断所有箱子的清空都加速。
- **F10 环形队列**。`ArrayListDeque` 常见下标用一次范围检查或减法处理回绕，超出范围仍取余。扩容时从队头开始按最多两段拷贝。队头可能超过数组长度，先归一化再计算分段。自定义子类保留逐项读取。
- **F11 计划刻查询**。`LevelChunkTicks` 的位置集合为空且位置恰好为普通 `BlockPos` 时直接返回 false。可变坐标和子类仍会执行原有坐标复制，避免漏掉定制行为。非空索引仍执行完整查询。
- **F12 计划刻保存**。零个或一个活动条目时，先复制待恢复记录，然后按需转换唯一条目。保留 `lastSaved`、相对延迟和原队列内容。多个活动条目仍使用该构建自己的顺序。与 [Lithium 调度索引](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/tick_scheduler/LevelChunkTicksMixin.java) 和 [Moonrise 脏状态](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/chunk_system/LevelChunkTicksMixin.java) 相比，本组不更换队列和存档协议。

### 地图、抽样与实体分类

- **F13 地图像素**。服务端为一个观察者构造变更矩形时，在当前像素缓冲区按行复制，整宽矩形一次复制，单列直接跨行读取。仍创建独立结果，保留每名玩家自己的渲染结果。与 [Paper 地图补丁](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/world/level/saveddata/maps/MapItemSavedData.java.patch) 和 [Lithium 展示框地图](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/entity/framed_maps/MapItemSavedData$HoldingPlayerMixin.java) 对照后，没有共享最终地图包。自动化测试覆盖 3,000 个矩形，未模拟自定义地图渲染插件。
- **F14 大型权重表**。`WeightedList.Compact` 在构造时为至少 128 项的合法权重建立累计上界，每项多用一个 int。抽中第一项时直接返回，否则二分找第一个严格大于票号的上界。保留零权重、随机调用次数与票号对应关系。小表、异常权重和越界票号沿用原始循环。[Paper 选择器](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/util/random/WeightedList.java.patch) 和 [Leaf 成员查询](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0239-Use-HashedList-on-WeightedList.patch) 展示了不同的使用场景。新索引适用于大量重复抽取，构造一次只抽一次时可能不划算。
- **F15 实体分类桶**。只有基础类型桶时，`ClassInstanceMultiMap` 直接检查基础类型并修改原列表。创建第二种索引后恢复通用更新流程，保留每个桶的内容和次序。对照 [Lithium 实体分类](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/chunk/entity_class_groups/ClassInstanceMultiMapMixin.java)，本版不持久缓存世界实体。

### 复验

在[构建环境](#pg-build)中使用 `verify/FoundationProbe.java`，命令与 `CodecProbe` 相同，替换类名和输出文件名即可。两端分别覆盖 945 个扫描范围、15 万组数值与坐标、1 万组文本、5,000 次环形操作和 5,806 个抽取票号。另校验动态列表、固定列表、分类索引及计划刻。探针载入 20 个改写位置，地图像素独立通过 `FoundationTest` 测试。计时详见[性能实验](#pg-performance)。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/foundation7.md)

---

<a id="pg-brainpaths"></a>

## 实体决策与路径回溯

6.0 的这三项优化随[可选 Core](#pg-core)在匹配的 Paper 类首次载入时生效。使用 `/pulse core` 检查是否已加载，按[构建与方法](#pg-sites)核对具体位置。它们不读取农场密度，不需要打开 `farm.enabled` 或 `limits.idle-path-gap`。测量时应先关闭会主动减少寻路和生成的选项。

### 物品感知按需选择

`NearestItemSensor.doTick` 需要找到距离最近、可拾取且视线可达的物品。Paper 先根据范围和拾取条件过滤，再对全部候选按距离稳定排序，按序检查视线，首个命中后更新记忆。新实现保留原版查询框、拾取判定、感知频率和最终记忆写入。

| 候选情况 | 执行方式 | 保留的规则 |
|---|---|---|
| 普通 ArrayList，0 或 1 个候选 | 直接返回空或检查唯一候选的视线 | 空列表仍清空对应记忆 |
| 普通 ArrayList，2–11 个候选 | 继续使用稳定排序 | 小列表不创建堆数组 |
| 普通 ArrayList，至少 12 个候选 | 每项只计算一次距离平方，将原列表下标建成小顶堆 | 距离用 Double.compare 比较，相等时原序号小的先检查 |
| 自定义列表或 ArrayList 子类 | 保留该列表的 sort 和迭代器 | 避免绕过自定义排序 |

假设有 n 个候选，前 k 个可见性检查中出现首个命中。建堆和按需弹出合计约为 O(n + k log n)，其余物品无需排成完整顺序。视线被墙遮住时，取出下一个最近候选重新检查，严禁直接选择墙后物品。

**代价与边界。** 本次感知会新建两个长度为 n 的临时数组，元素区合计约 12n 字节。原数组已近乎有序或大多数候选都被遮挡时，完整排序与堆的耗时差异需要实测。算法假定一次同步筛选内坐标与候选列表稳定，距离函数无副作用。会自定义距离判定或在感知中途改变位置的分支和模组需要另验。没有跨 tick 保存实体或可见性结论。

### Brain 活动条件单次查询

`Brain.activityRequirementsAreMet` 原先先问 HashMap 是否包含活动，再读出需求集合。已登记活动会查两次。新实现使用一次 `getOrDefault`，约定仅对缺失项返回一个不可能成为需求集合的内部标识。活动缺失仍返回 false，空需求集合仍通过，显式 null 仍保留原异常。需求中的每一项依旧按原顺序调用 checkMemory，缺失或变更的记忆在下一次查询就会生效。

这项改动只节省约束表的重复查找。活动切换、记忆到期、村民作息、传感器周期和行为启动次序没有被重排。

### 路径回溯改为线性工作

`PathFinder.reconstructPath` 在搜索完成后从终点沿 cameFrom 链回到起点。原先每走一步就向 ArrayList 头部插入，长度为 n 的路径需要移动 n(n−1)/2 个已有引用。新实现向尾部追加，最后原地翻转一次，再交给原 Path 构造器。长度为 128 时，原来的 8,128 个头插搬移变成 128 次追加和 64 次交换，另有正常的列表扩容成本。

改动仅发生在回溯阶段。寻路目标、节点访问预算、地形代价、邻居展开、路径端点、节点身份和 reached 标志都保留。未改变 A* 搜索顺序或线程模型。多数开销发生在搜索阶段或只有短路径的服务器可能看不到明显收益。

### 复现与验收

- 在源码包运行 `gradle test --tests io.pulseguard.core.BrainPathsTest`。测试加载原始和改写的模拟类，核对视线调用次序、等距、空列表、特殊浮点值、自定义列表、活动要求变化以及最长 2,048 个节点的回溯结果。
- 固定测试用第 i 项的距离键为 `(i × 97) % 256`，共 256 项。第四个视线候选命中。JDK 25 的完整排序调用距离函数 3,514 次，索引堆 256 次。两者检查顺序均为 0、161、66、227。这是给定输入下的函数调用次数，不能推算真实 MSPT。
- 此外，在 Paper 1.21.11 #133 和 26.4.1 #90 的真实 PathFinder 类上分别执行独立回溯测试。每版启用和关闭 Core 时各检验 12 项组合，涵盖 1、2、127、128、1,024 和 2,048 个节点及可达与不可达标志。所有条件下的节点顺序、对象身份、目标和可达性都符合预期。此实验没有启动世界或模拟生物移动。
- 复制同一世界，比较原服和启用 Core 后的拾取目标、首个命中时间、工作站切换、绕墙路径、不可达目标与每秒完成的寻路数。分别测试近处可见、近处遮挡、全部遮挡和等距物品。记录相关调用栈、分配率、P99 和每轮产出。
- 若目标或行为发生变化，停服后移除 Core 启动参数再启动，保留场景和插件列表。`/pulse mode observe` 只约束自动干预。它不会还原已加载的类。

### GitHub 研究与取舍

- [Leaf 的物品智能排序补丁（归档）](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0235-Smart-sort-items-in-NearestItemSensor.patch#L23-L36)展示了替换全量比较排序的思路。此处改用距离与序号联合排序的局部堆，保持首个可见候选的次序。
- [Lithium 的行为条件失效机制](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/task/memory_changes/BehaviorMixin.java)、[行为启动索引](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/task/launch/BrainMixin.java)和 [Leaf 的记忆改动计数器](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0305-Lithium-Reduce-Brain-memories-lookup.patch)需要覆盖所有记忆写入与失效路径。这里仅合并同一调用内的重复查表，不长期缓存活动决策。
- [Leaf 的异步寻路改动](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0091-Petal-Async-Pathfinding.patch)涉及路径结果回传、等待与多处 AI 接入。这里保留原线程中的同步搜索，只改搜索结束后的结果构建。
- [Lithium 的次要兴趣点传感器](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/sensor/secondary_poi/SecondaryPoiSensorMixin.java)与 [Leaf 的同类处理](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0049-Skip-secondary-POI-sensor-if-absent.patch)依靠职业是否需要次要兴趣点来省去扫描。此版本未跳过该传感器。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/brainpaths.md)

---

<a id="pg-collision"></a>

## 碰撞、射线与最近点

碰撞开销来自多个阶段。先筛出附近可能碰撞的物体，再判断给定的线段、移动或点落在哪里。6.0 处理第二阶段的三类几何问题。实体数量、碰撞名单、推挤规则、伤害与红石触发规则继续由原服处理。若性能分析显示耗时主要在查找附近实体，这些改动的收益可能很小。

### 启用、识别与回退

按 [Core 安装说明](#pg-core) 在启动命令的 `-jar` 前加入 `-javaagent:PulseGuard-Core-7.0.0.jar`。这组改动依赖 Core，无需启用农场或机器干预。检查 `/pulse core` 和[位置清单](#pg-sites)。完整覆盖需要 `AABB` 和 `VoxelShape` 两个类分别通过输入及输出指纹检查并加载。计数代表类加载时的处理，无法表明某个服务器经常走到这些方法。

回退时先停服，移除启动参数并重启。`/pulse mode observe` 和 `/pulse reload` 都无法撤销启动期的类变更。其他修改命中判定或空间计算的代理需要独立做兼容性验证。

### 三种减少计算或分配的方法

#### 射线与面相交时按需投影

`AABB.clipPoint` 先算出射线到候选面的参数 `t`。原逻辑在检查 `t` 之前还会把交点投影到另外两条轴。现在只在 `0 < t < 当前最近值` 时计算第一条投影，并在其进入合法范围后再计算第二条投影。背向射线、落在线段之外或已经有更近交点时，省去两次乘法与两次加法。第一条投影越界时还可省去后一条。候选面次序、严格比较、原来的 `1.0E-7` 容差与写回最近距离的条件都保留。

#### 移动碰撞只判断是否相交

`AABB.collidedAlongVector` 只需要是或否。原有的碰撞箱膨胀、两个端点是否在箱内的检查和候选列表顺序照常执行。端点都在外面时，专用判断按 X、Y、Z 顺序检查移动方向对应的面，第一张符合条件的面即可确认命中。省去继续找最近交点、用于保存距离的单元素数组、命中向量和 Optional 的构造。该替换只覆盖调用 `clip(...).isPresent()` 的布尔分支。

若箱体或任一端点属于子类，保留原虚调用。要求返回真实坐标或方向的射线仍会找最近的交点。很小的位移、仅触及端点和从内部出发等情况仍由原来的不等式与端点判断区分。

#### 复杂形状只创建最后一个最近点

`VoxelShape.closestPointTo` 继续从现有形状获得包围盒列表，按原顺序限制点的 X、Y、Z 分量并比较距离平方。每次出现更好的候选时，只保留三个 double 分量。遍历结束才创建结果向量。若连续五次找到更近点，构造向量的机会从五次降至一次。实际堆分配仍受 JIT 影响。

每个版本保留自己的 `Mth.clamp` 或 `Math.clamp` 实现。距离相同保留最早的候选，空形状或没有距离严格小于 Double.MAX_VALUE 的候选时返回空值。不在不同世界、时间或实体之间共享结果。

### 与插件和服务端源码的对照

| GitHub 实例 | 处理范围 | 对本版的影响 |
|---|---|---|
| [Moonrise 的 VoxelShapeMixin](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/VoxelShapeMixin.java#L871-L897) | 利用形状已有的包围盒结果，遍历求最近点 | 目标 Paper 中已能复用形状数据，继续沿用，只推迟结果向量构造 |
| [Leaf 的 EntityCollisionCache](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/src/main/java/org/dreeam/leaf/world/EntityCollisionCache.java#L7-L21) | 把候选形状和实体包围盒列表放在可清空的容器中 | 复用列表需要验证重入和失效。本版只用方法内的局部变量 |
| [TAB 的 CollisionManager](https://github.com/NEZNAMY/TAB/blob/399eb4f4178d1fcd52ae08457fe03222c38f52a8/shared/src/main/java/me/neznamy/tab/shared/features/nametags/CollisionManager.java#L60-L111) | 比较碰撞规则，仅在需要时更新观察者记分板队伍 | 这是规则与同步层的处理。为保留玩法，本版未切换任何玩家队伍的碰撞规则 |

### 实际类对照实验

使用 JDK 25，在 Paper 1.21.11 #133 和 26.4.1 #90 的实际运行类上，分别对改写前与只启用碰撞改写的类执行 `GeometryProbe`。每版 100,000 组输入同时检查射线结果、扫掠命中和复合形状最近点。前 2,197 组起点使用正负零、容差及相邻浮点值、无穷、NaN 等 13 个分量值的笛卡尔积。每组记录布尔结果，并以原始双精度位保存存在的向量分量。

| 构建 | 射线命中 | 移动碰撞 | 有最近点 | 同版两个结果文件 |
|---|---|---|---|---|
| 1.21.11 #133 | 4,357 | 8,354 | 98,803 | 逐字节一致 |
| 26.4.1 #90 | 4,357 | 8,354 | 98,803 | 逐字节一致 |

仅比较同一构建的结果。不同构建可能因底层算法不同出现不同字节。实验没有启动 Paper 世界，也没有测量玩家移动时的 TPS。JUnit 另检查首次等距优先、子类分派、无效输入和最优候选只创建一次结果向量。

#### 使用源码包复核

先[构建源码](#pg-build)。在源码根目录将 `PAPER_CP` 配置成同一构建的已生成服务端核心、Paper API 与完整运行依赖的类路径。以下 Bash 命令对比原始类与整套 Core，使用独立临时目录防止覆盖之前的实验。Windows 上使用对应环境变量语法和分号类路径分隔符，并可用 PowerShell 的 Get-FileHash 比较摘要。

~~~sh
probe_dir=$(mktemp -d)
javac -proc:none -cp "$PAPER_CP" -d "$probe_dir" verify/GeometryProbe.java
java -Xverify:all -cp "$probe_dir:$PAPER_CP" GeometryProbe "$probe_dir/base.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" GeometryProbe "$probe_dir/core.bin"
cmp "$probe_dir/base.bin" "$probe_dir/core.bin"
~~~

确认 Core 的类指纹与对应构建匹配。没有发生转换时输出也可能相同。若报找不到类，检查是否只提供了启动器或缺少运行依赖。原始结果摘要见源码中的 `evidence/core/6.0.0/geometry-summary.txt`。

### 实服如何验收

1. 在相同世界副本和插件组合中，对比只装主插件和额外启用 Core。用台阶、栅栏、活板门和墙角组成固定路线，重复沿边移动、跨越边缘和贴墙射击。
2. 同时检查投射物命中侧、船和矿车通过边缘时的位置、保护与反作弊插件判定。确认激活压力板与红石的时序。性能记录应包含 P95、P99、几何调用栈占比和分配率。
3. 找不到对应方法的热点时，不要从实验中的命中数量推算收益。发生穿墙、射线选错方块或回弹增加时，先回退并保留坐标、速度、方块朝向与复现步骤。参见[服主实操](wiki/zh-CN/fieldguide.md)。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/collision.md)

---

<a id="pg-hopperwire"></a>

## 漏斗与红石粉

适合有分类机、集中仓库、大量红石粉线路的服务器。四项改动都在一次方法调用内完成，不留跨刻的库存、坐标或信号缓存。漏斗仍按服务器原有冷却和传输数量运行，红石仍由服务器选择的实现安排传播顺序。

### 启用和确认

按 [Core 安装说明](#pg-core) 把 `-javaagent:PulseGuard-Core-7.0.0.jar` 放在 `-jar` 前，完整重启。普通插件单独安装时不会改动这些内部方法。先让漏斗实际搬运物品，再放置和通电红石粉，执行 `/pulse core` 查看 Core 状态。下表中的名称可在[改写位置清单](#pg-sites)和验证结果里查找。不同版本或服务端分支可能绕过某个方法，匹配到方法也不能说明它在当前负载下很热。

| 改写标识 | 省掉的工作 | 容易触发的场景 |
| --- | --- | --- |
| `hopper getFullState mixedSlots` | 扫描结果确定后不再检查剩下的槽位 | 第一格满，第二格空 |
| `hopper tryMoveInItem receiverScan` | 避免为漏斗冷却检查而扫描普通接收容器 | 漏斗向空箱子或前几格为空的木桶投料 |
| `wire getIncomingWireSignal conductorDecision` | 每个方向只判定一次相邻方块是否导电，按需构造上方坐标 | 平地线路、台阶和顶部被封住的线路 |
| `wire getConnectionState isolatedDot` | 复用已算出的四向连接，推迟旧形状判定 | 铺线、拆线或改变邻接方块使粉线重连 |

### 漏斗

#### 已有物品且未满时结束扫描

Paper 把状态分为空、已有物品但未满、全满。它在空槽后遇到物品时已有提前返回分支。Core 补齐相反顺序。在看到满堆后第一次遇到空槽时，两个条件已经成立，直接使用现有的中间状态返回路径。以最大堆叠数为 64 的物品为例，`[64, 0, 0, 0, 0]` 的判空次数从 5 次变为 2 次。全空和全满仍要检查到最后一格。原有战利品解包、每件物品的堆叠上限和实际选槽过程保持原样。

#### 只在需要时扫描接收容器

`tryMoveInItem` 先取得目标原来是否为空。匹配到的代码里，这个布尔值仅在目标也是方块漏斗时影响冷却。Core 检查该值是否只有这一个用途，并检查使用前目标变量是否被重新赋值。只有能确认用途且目标的实际类正好是单箱、陷阱箱、木桶、潜影盒、发射器或投掷器，并且无待生成的战利品表时，才省去该次 `Container.isEmpty()`。不会全局修改容器的判空结果。

漏斗接收端、双箱组合容器、矿车、自定义容器、子类及仍带战利品表的容器走原方法。允许插入检查、物品复制、放入或合并、冷却设置、容器变脏通知和 Bukkit 事件仍在原处。物品集中在第一格时原判空很快，额外类型检查的开销可能抵消收益。此时应按实测结果判断。

### 红石粉

#### 按导电性选择上行或下行

对每个水平方向，先保留同高度信号检查。相邻方块不导电时直接走原有下方检查，跳过重复的导电判定和中心上方坐标构造。相邻方块导电时才构造中心上方坐标，若上方被挡，就结束该方向的检查。上方通畅时照常检查邻块上方的红石粉。四周都不导电时，测试样例中相邻方块的导电判定从 8 次降到 4 次，中心上方坐标构造从 4 次降到 0 次。

依赖 Paper 在同一方向计算中对同一方块状态、世界和位置的导电判定稳定。保留四向迭代、世界读取顺序、信号衰减和最大值比较。在区块边界也不因达到 15 就直接跳过后续世界读取。切换为其他红石实现时，若其独立计算信号，这个方法可能很少运行。

#### 仅在孤立时检查原来的点状形态

保留原始状态引用，先让服务器计算上下坡和四周的连接。南北、东西两个轴都无连接时，才需要知道原状态是否为点。这样可以沿用服务器已有的两个判断，省掉对更新后状态再做一次 `isDot` 的检查。孤立的点仍是点，孤立的十字仍走原补线逻辑。直线、拐角和爬墙保留原 `SIDE`、`UP` 语义。只有孤立粉点的场景收益有限。

### 验证与回退

自动化测试在小型 Java 样例中执行改写前后的逻辑，覆盖 1,024 种五槽组合、256 种新旧连接掩码组合、32 种导电分布和接收容器回退路径。连接掩码只表示有无连接，无法单独证明每种爬墙状态或插件事件都一致。上述次数来自这些样例，实际 MSPT 需在服务器上对照测量。

1. 复制同一存档，固定 Paper 构建、插件、红石实现、漏斗设置和玩家位置。分别用不带 Core 和带 Core 的启动命令预热，在相同时间窗口记录 spark 主线程采样、MSPT 分布和搬运总量。
2. 测试满堆接空槽、不同堆叠上限、双箱、漏斗串联、未开过的战利品箱和带过滤规则的自定义容器。记录每刻进出数量、漏斗冷却、比较器输出。若原服务器开启搬运事件，用监听器取消一次搬运并核对两侧数量和事件顺序。
3. 对同一条线路切换点与十字，加入拐角、上坡、封顶、下坡和跨区块段。用中继器和观察者记录每刻电平与脉冲，比较四向连接和更新次序。若另一个代理替换了导电判定或标准容器实现，要单独复测。
4. 如果结果不同，停服并移除 `-javaagent` 参数后重启，保留最小复现存档、构建号和两个配置。插件热重载不会恢复已加载的类。

### 研究依据

- [Paper 的漏斗补丁](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0031-Optimize-Hoppers.patch#L119-L160) 展示三态分类的原有提前返回条件，可直接核对满堆在前、空槽在后的路径。
- [Lithium 的容器假设](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/README.md#L2-L16) 说明单件插入测试、修改计数和缓存失效的要求。这里保留 Paper 现有的物品副本和插入测试，避免依赖外部插件同步更新计数。
- [WildChests 的容器实现](https://github.com/BG-Software-LLC/WildChests/blob/b9befa1711482e5fb379008923c73583462ae73c/src/main/java/com/bgsoftware/wildchests/objects/chests/WChest.java#L339-L357) 有按配方过滤和跨页槽位。自定义容器应继续调用自己的逻辑，不能仅凭外观是箱子就套用普通箱子的判断。
- [Lithium 的红石计算](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/block/redstone/RedstoneWirePowerCalculations.java#L139-L184) 按相邻块导电性分派上下行路径。这里沿用 Paper 读取世界的方式，仅复用单次判定。
- [Paper 的 Eigencraft 补丁](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0012-Eigencraft-redstone-implementation.patch) 展示另一套传播实现。测试时应固定原服务器的红石设置，分开观察信号计算和形状更新。

### 真实方法对照范围

在 Paper 1.21.11 #133 和 26.4.1 #90 分别用原实现和发布的 Core JAR 启动独立进程。每个构建检查 1,024 种五槽组合、六类容器各四次插入，以及 1,296 种初始粉线状态与 16 种水平邻接的 20,736 个组合。每项按顺序记录结果，两个构建各自的三份摘要全部一致。详见[重放命令](#pg-build)。

方块读取由内存代理提供。26.4.1 的夹具还在内存中补齐石头堆叠上限。实测覆盖 `getFullState`、`tryMoveInItem` 和 `getConnectionState`。`getIncomingWireSignal` 的导电分支以合成测试验证。没有实际加载玩家世界或触发第三方搬运事件。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/hopperwire.md)

---

<a id="pg-networkio"></a>

## 区块解包、调色板与发包编码

开新区时先分清等待磁盘、生成地形、转换区段和发送网络包这四段时间。前两段可用[预生成与断点](wiki/zh-CN/chunks.md)或[合并读取](wiki/zh-CN/travel.md)减少重复请求。以下两组 Core 改动只针对转换和编码。启用方法见 [Core](#pg-core)，执行 `/pulse core` 核对 `chunk`、`packet` 组。

### 区段如何少算一次

方块状态有两层编号。区段内的小编号指向调色板，调色板再给出方块状态对象。换调色板时，原来的 7 可能变成 2。把上一次遇到的编号记下来，对连续相同的方块很有效。花纹地面和相互交错的方块常常会让这种办法失效。

| 环节 | 进入条件 | 减少的工作与代价 |
|---|---|---|
| `SimpleBitStorage.unpack` | 每个值占 4 到 16 位 | 一个完整的 64 位字只读一次，按固定位移及掩码拆开，减少循环控制和依赖前一次移位的计算。增加方法体积 |
| 尾字与其他位宽 | 剩余不足一个字，或位宽不在上面范围 | 在有效长度内按通用逻辑读取。保留每个字末尾的空位规则，不碰目标数组多余部分 |
| `PalettedContainer.reencodeContents` | 4,096 项且前 64 项至少切换编号 12 次 | 每次转换临时分配 256 个 int，约 1 KiB，记录已换算的 0–255 编号。首次遇到时才调用原调色板，保留首次登记顺序 |
| 其他调色板 | 大编号、连续段多、小区段或特殊实现 | 大编号不进表，稀疏输入和未知调色板只记住紧邻的上一个编号。不会跨区段共享映射 |

例如 4,096 格按 A、B 交替且目标编号互换时，单测中的来源读取与目标查找各从 4,096 次下降到 2 次。额外表只用于不同的、类型精确匹配的来源 `LinearPalette / HashMapPalette` 和目标 `HashMapPalette / GlobalPalette`。没有拦截磁盘读写或直接改动存档。已使用其他区段序列化逻辑的版本可能不会经过这个方法。

### 写入网络缓冲区

| 数据 | 做法 | 保留的规则 |
|---|---|---|
| VarInt 与 VarLong | 将连续的七位载荷与续位组合成宽写入。保留当前 Paper 对一字节和两字节 VarInt 的处理 | 仅在大端视图、可写空间分别至少为 5 或 10 字节时使用批量写入。空间不足或小端视图仍按字节写入 |
| VarLong 长度 | 用最高有效位换算需要多少组七位数据 | 零占一字节，负数仍占十字节 |
| 定长 BitSet | `toByteArray` 返回的新数组已经等宽时直接交给写入方法 | 仍执行原长度校验，缺位补零，保留空位集处理 |

大端缓冲区空间充足时，写入 -1 的 VarInt 从五次写入变成两次，VarLong 从十次变成三次。这里统计 ByteBuf 方法调用。线上仍是 5 和 10 字节。这个过程不会合并网络包、改变可见实体、压缩阈值、发送顺序或刷新时机。带宽饱和时另查[原生传输、压缩与发送距离](wiki/zh-CN/tools.md)。

### 哪些思路来自研究

- [Lithium 的区段压实](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/chunk/serialization/SimpleBitStorageMixin.java)在一次转换中复用编号映射。[旧 Moonrise 补丁](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/removed/1.21.3/server/0060-Moonrise-Bitstorage-optimisations.patch)展示了位存储的其他改法。这里保留服务端的存储对象和字段，只改变解包与特定重编码计算。
- 对照 [Paper 的 VarInt 分支](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/network/VarInt.java.patch)、[Leaf 的批量写入](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0072-Optimize-VarInt-write-and-VarLong-write.patch)和 [Velocity 的入站帧解析](https://github.com/PaperMC/Velocity/blob/e91d99da3b8f62f3e668799ea81037338589d08a/proxy/src/main/java/com/velocitypowered/proxy/protocol/netty/MinecraftVarintFrameDecoder.java)，把本次改动限制在出站数据编码。帧长解析、登录状态和加密管线保持原样。
- [Paper 反矿透](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0024-Anti-Xray.patch)会依照发送环境处理方块数据。[ProtocolLib](https://github.com/dmulloy2/ProtocolLib/blob/239f6b4ce3d1bfb4092c3cc2dce01bf095109ed7/src/main/java/com/comphenix/protocol/injector/packet/internal/IdCodecWrapper.java) 和 [PacketEvents](https://github.com/retrooper/packetevents/blob/cad88330864c6bd5c3a96f56d8bd7588afaa21d8/api/src/main/java/com/github/retrooper/packetevents/util/PacketEventsImplHelper.java) 也提供协议处理入口。不同玩家看到的最终内容可能不同，因此没有按坐标复用整份发包数据。
- [Chunky 的几何选区](https://github.com/pop4959/Chunky/blob/91637c389a84057752bd74c29731c5975ec74d6a/common/src/main/java/org/popcraft/chunky/shape/Circle.java)用于对照预生成范围。[ViewDistanceTweaks](https://github.com/froobynooby/ViewDistanceTweaks/blob/4612810a458b388626b7d4de5af2994ea11a798b/src/main/java/com/froobworld/viewdistancetweaks/util/ChunkCounter.java)关注视距覆盖。显式外圈补图不会自动改变玩家视距。

### 复验和排查

1. 在同一个 Paper 构建上比较有无 Core 的结果。`verify/CodecProbe.java` 覆盖堆缓冲区、直接缓冲区、小端视图、越界时的部分写入、零与负数、固定位宽、尾部边界及调色板对象身份。
2. 1.21.11 #133 和 26.4.1 #90 各比较 600,022 个整数编码、513 个位集、320 组数组和 8 组各 4,096 项的调色板。每个版本前后输出摘要一致。实测耗时见[性能实验](#pg-performance)。
3. 在世界副本上检查负坐标、跨区块传送、反矿透、不同客户端协议和带插件改包的登录。发现异常时停服，在 `-jar` 前加 `-Dpulseguard.core.disable=packet` 或 `-Dpulseguard.core.disable=chunk`，重启单独复查。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/networkio.md)

---

<a id="pg-sites"></a>

## Core 逐方法改写清单

本页是发布 JAR 的逐方法审计记录。功能请看[按机制归类的清单](wiki/zh-CN/directions.md)。同一算法出现在多个方法或多个构建时仍共用一个编号。通用位置和 6.0 七组改动计入既有位置。

### 先确定构建

| 编号 | Paper 构建 | 目标类 | 既有位置 | 本次位置 | 全部位置 | 额外跳过类 |
|---|---|---|---|---|---|---|
| A | [1.21.11 #133](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/133) stable | 139 | 120 | 65 | 185 | 1 |
| B | [26.1.1 #29](https://fill.papermc.io/v3/projects/paper/versions/26.1.1/builds/29) alpha | 139 | 120 | 65 | 185 | 1 |
| C | [26.1.2 #74](https://fill.papermc.io/v3/projects/paper/versions/26.1.2/builds/74) stable | 139 | 120 | 65 | 185 | 1 |
| D | [26.2 #135](https://fill.papermc.io/v3/projects/paper/versions/26.2/builds/135) stable | 140 | 121 | 65 | 186 | 0 |
| E | [26.3 #278](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/278) stable | 142 | 123 | 66 | 189 | 1 |
| F | [26.4 #71](https://fill.papermc.io/v3/projects/paper/versions/26.4/builds/71) alpha | 143 | 126 | 67 | 193 | 1 |
| G | [26.4.1 #74](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/74) alpha | 143 | 126 | 67 | 193 | 1 |
| H | [26.4.1 #90](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/90) beta | 143 | 126 | 67 | 193 | 1 |

构建链接指向 Paper 元数据。先找到完整版本和构建号，再按编号在下方查找。`A–H` 表示包含两端的八个构建。类名省略了 `net.minecraft.` 前缀。相同类、方法和目标的重复记录合并在一行，最后一列是单个构建内的替换次数。`writeOld` 和 `writeSlow` 等跨版改名分别列出。

`/pulse core` 显示已加载且通过输入、输出指纹校验的改写。排除某组会保留涉及该组的整个原始类。例如在 H 上排除 `wire`，红石粉相关的两个类会保留原样。其中 `RedstoneWireBlock` 的两处枚举和四处水平遍历，以及 `RedstoneWireEvaluator` 的一处水平遍历也随之保留。详见[安装与排除](#pg-core)和[验证范围](#pg-compatibility)。

### 按通用改写类型核对

| 编号 | 枚举 | 水平遍历 | 事件 | 哈希 | 短路 | 通用合计 |
|---|---|---|---|---|---|---|
| A | 36 | 32 | 28 | 5 | 3 | 104 |
| B | 36 | 32 | 28 | 5 | 3 | 104 |
| C | 36 | 32 | 28 | 5 | 3 | 104 |
| D | 36 | 32 | 28 | 6 | 3 | 105 |
| E | 37 | 33 | 28 | 6 | 3 | 107 |
| F | 37 | 36 | 28 | 6 | 3 | 110 |
| G | 37 | 36 | 28 | 6 | 3 | 110 |
| H | 37 | 36 | 28 | 6 | 3 | 110 |

### 实体 AI · ai

活动条件查询复用记忆查找结果，物品感知按候选数选择稳定排序或堆。参见[实体决策](#pg-brainpaths)。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `world.entity.ai.Brain.activityRequirementsAreMet` | `oneLookup` | A–H | 1 |
| `world.entity.ai.sensing.NearestItemSensor.doTick` | `stableNearestItem` | A–H | 1 |

### 寻路回溯 · path

沿父节点链尾插，最后反转路径，减少数组搬移。参见[路径回溯](#pg-brainpaths)。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `world.level.pathfinder.PathFinder.reconstructPath` | `appendThenReverse` | A–H | 1 |

### 碰撞几何 · collision

按需投影、布尔扫掠检测和最近点向量构造分别作用于不同查询。参见[碰撞算法与复测](#pg-collision)。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `world.phys.AABB.clipPoint` | `deferred-projections` | A–H | 1 |
| `world.phys.AABB.collidedAlongVector` | `boolean-sweep` | A–H | 1 |
| `world.phys.shapes.VoxelShape.closestPointTo` | `final-vector-only` | A–H | 1 |

### 漏斗传输 · hopper

在满空状态确定后结束槽位扫描，按接收方类型减少冷却判定开销。参见[漏斗与红石](#pg-hopperwire)。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `world.level.block.entity.HopperBlockEntity.getFullState` | `mixedSlots` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.tryMoveInItem` | `receiverScan` | A–H | 1 |

### 红石粉 · wire

复用导电和连接判定。两种方块类名的大小写随版本而异。参见[漏斗与红石](#pg-hopperwire)。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `world.level.block.RedStoneWireBlock.getConnectionState` | `isolatedDot` | A–D | 1 |
| `world.level.block.RedstoneWireBlock.getConnectionState` | `isolatedDot` | E–H | 1 |
| `world.level.redstone.RedstoneWireEvaluator.getIncomingWireSignal` | `conductorDecision` | A–H | 1 |

### 区块存储 · chunk

降低位压缩数组解包和调色板重编码的计算开销。参见[编解码](#pg-networkio)。插件的[区块加载调度](wiki/zh-CN/chunks.md)另行配置。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `util.SimpleBitStorage.unpack` | `Packed.constantShifts` | A–H | 1 |
| `world.level.chunk.PalettedContainer.reencodeContents` | `Palette.translation` | A–H | 1 |

### 网络写入 · packet

改写可变长整数编码、长度计算和固定位集写入，保留协议格式。参见[网络编码](#pg-networkio)。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `network.FriendlyByteBuf.writeFixedBitSet` | `BitSet.exactWidth` | A–H | 1 |
| `network.VarInt.writeOld` | `VarInt.batch` | A | 1 |
| `network.VarInt.writeSlow` | `VarInt.batch` | B–H | 1 |
| `network.VarLong.getByteSize` | `VarLong.leadingZeros` | A–H | 1 |
| `network.VarLong.write` | `VarLong.batch` | A–H | 1 |

### 只读枚举循环 · enum

在已核对的只读循环中复用枚举数组，避免反复克隆。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `world.entity.ai.goal.BegGoal.playerHoldingInteresting` | `InteractionHand` | A–H | 1 |
| `world.entity.monster.Ghast$RandomFloatAroundGoal.isGoodTarget` | `Direction` | A–H | 1 |
| `world.entity.monster.Shulker.findAttachableSurface` | `Direction` | A–H | 1 |
| `world.level.biome.MobSpawnSettings.lambda$static$0` | `MobCategory` | E–H | 1 |
| `world.level.block.BaseCoralPlantTypeBlock.scanForWater` | `Direction` | A–H | 1 |
| `world.level.block.BaseFireBlock.isPortal` | `Direction` | E–H | 1 |
| `world.level.block.ConcretePowderBlock.touchesLiquid` | `Direction` | A–H | 1 |
| `world.level.block.CoralBlock.scanForWater` | `Direction` | A–H | 1 |
| `world.level.block.CrackingIceBlock.propagateMelting` | `Direction` | F–H | 1 |
| `world.level.block.CreakingHeartBlock.isSurroundedByLogs` | `Direction` | A–H | 1 |
| `world.level.block.DiodeBlock.neighborChanged` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.getIgniteOdds` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.getStateForPlacement` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.isValidFireLocation` | `Direction` | A–H | 1 |
| `world.level.block.FrostedIceBlock.fewerNeigboursThan` | `Direction` | A–H | 1 |
| `world.level.block.FrostedIceBlock.tick` | `Direction` | A–E | 1 |
| `world.level.block.LeavesBlock.updateDistance` | `Direction` | A–H | 1 |
| `world.level.block.MultifaceBlock.availableFaces` | `Direction` | A–H | 1 |
| `world.level.block.MultifaceBlock.unpack` | `Direction` | A–H | 1 |
| `world.level.block.RedStoneOreBlock.spawnParticles` | `Direction` | A–H | 1 |
| `world.level.block.RedStoneWireBlock.affectNeighborsAfterRemoval` | `Direction` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.checkCornerChangeAt` | `Direction` | A–D | 1 |
| `world.level.block.RedstoneTorchBlock.notifyNeighbors` | `Direction` | A–H | 1 |
| `world.level.block.RedstoneWireBlock.affectNeighborsAfterRemoval` | `Direction` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.checkCornerChangeAt` | `Direction` | E–H | 1 |
| `world.level.block.SculkSensorBlock.tryResonateVibration` | `Direction` | A–H | 1 |
| `world.level.block.entity.TheEndGatewayBlockEntity.getParticleAmount` | `Direction` | A–H | 1 |
| `world.level.block.piston.PistonStructureResolver.addBranchingBlocks` | `Direction` | A–H | 1 |
| `world.level.block.state.pattern.BlockPattern.find` | `Direction` | A–H | 2 |
| `world.level.gameevent.vibrations.VibrationSystem$Listener.isOccluded` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.AbstractOreFeature.checkNeighbors` | `Direction` | E–H | 1 |
| `world.level.levelgen.feature.BlueIceFeature.place` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.Feature.checkNeighbors` | `Direction` | A–D | 1 |
| `world.level.levelgen.feature.GlowstoneFeature.place` | `Direction` | A–D | 1 |
| `world.level.levelgen.feature.VinesFeature.place` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.treedecorators.CreakingHeartDecorator.lambda$place$0` | `Direction` | B–H | 1 |
| `world.level.levelgen.feature.treedecorators.CreakingHeartDecorator.lambda$place$2` | `Direction` | A | 1 |
| `world.level.levelgen.structure.structures.BuriedTreasurePieces$BuriedTreasurePiece.postProcess` | `Direction` | A–H | 1 |
| `world.level.levelgen.structure.structures.MineshaftPieces$MineShaftCorridor.hasSturdyNeighbours` | `Direction` | A–H | 1 |
| `world.level.material.LavaFluid.hasFlammableNeighbours` | `Direction` | A–H | 1 |
| `world.level.pathfinder.AmphibiousNodeEvaluator.getPathType` | `Direction` | A–H | 1 |
| `world.level.saveddata.maps.MapItemSavedData.hasMapInvisibilityItemEquipped` | `EquipmentSlot` | A–H | 1 |

### 水平方向遍历 · plane

按原顺序遍历四个水平方向，减少迭代器分配。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `world.entity.ai.behavior.TryFindLandNearLiquid.lambda$create$4` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.entity.ai.behavior.TryFindLandNearWater.lambda$create$0` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.entity.ai.behavior.TryFindLandNearWater.lambda$create$2` | `Direction$Plane.HORIZONTAL` | B–D | 1 |
| `world.entity.ai.behavior.TryLaySpawnOnFluidNearLand.lambda$create$2` | `Direction$Plane.HORIZONTAL` | B–H | 1 |
| `world.entity.ai.behavior.TryLaySpawnOnWaterNearLand.lambda$create$0` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.entity.projectile.throwableitemprojectile.AbstractThrownPotion.extinguishFires` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.entity.projectile.throwableitemprojectile.AbstractThrownPotion.onHitBlock` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.Level.updateNeighbourForOutputSignal` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusFlowerBlock.allNeighborsEmpty` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusFlowerBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusPlantBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.MossyCarpetBlock.createTopperWithSideChance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.MossyCarpetBlock.getUpdatedState` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.RailState.countPotentialConnections` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.RedStoneWireBlock.animateTick` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.getMissingConnections` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.updateIndirectNeighbourShapes` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.updatesOnShapeChange` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedstoneWireBlock.animateTick` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.getMissingConnections` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.updateIndirectNeighbourShapes` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.updatesOnShapeChange` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.ScaffoldingBlock.getDistance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.SugarCaneBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.VineBlock.copyRandomFaces` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.VineBlock.getUpdatedState` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.sounds.AmbientDesertBlockSoundsPlayer.shouldPlayAmbientSandSound` | `Direction$Plane.HORIZONTAL` | A–E | 1 |
| `world.level.block.sounds.AmbientLeavesBlockSoundPlayer.playAmbientLeavesSounds` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.levelgen.feature.BonusChestFeature.place` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.CoralFeature.placeCoralBlock` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.levelgen.feature.CrevasseFeature.hasSteepNeighbor` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.removeDisconnectedColumns` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.sealExternalSides` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.wouldExposeSideLiquid` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.DripstoneClusterFeature.canPlacePool` | `Direction$Plane.HORIZONTAL` | A–C | 1 |
| `world.level.levelgen.feature.MonsterRoomFeature.place` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.PointedDripstoneFeature.createPatchOfDripstoneBlocks` | `Direction$Plane.HORIZONTAL` | A–C | 1 |
| `world.level.levelgen.feature.SpeleothemClusterFeature.canPlacePool` | `Direction$Plane.HORIZONTAL` | D–H | 1 |
| `world.level.levelgen.feature.SpeleothemFeature.createPatchOfBaseBlocks` | `Direction$Plane.HORIZONTAL` | D–H | 1 |
| `world.level.levelgen.feature.UnderwaterMagmaFeature.isValidPlacement` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.foliageplacers.FoliagePlacer.placeLeavesRowWithHangingLeavesBelow` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.treedecorators.CocoaDecorator.lambda$place$1` | `Direction$Plane.HORIZONTAL` | B–H | 1 |
| `world.level.levelgen.feature.treedecorators.CocoaDecorator.lambda$place$2` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.level.levelgen.feature.treedecorators.ShelfMushroomDecorator.hasHorizontallyAdjacentShelfMushroom` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.levelgen.structure.structures.WoodlandMansionPieces$MansionGrid.get1x2RoomDirection` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.getSlopeDistance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.getSpread` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.sourceNeighborCount` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.redstone.RedstoneWireEvaluator.getIncomingWireSignal` | `Direction$Plane.HORIZONTAL` | A–H | 1 |

### 空监听事件分支 · event

每个构建 28 处，其中 23 处检查 `EntityInsideBlockEvent`。有监听器时保留事件路径。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `world.entity.ExperienceOrb.merge` | `ExperienceOrbMergeEvent` | A–H | 1 |
| `world.entity.ai.navigation.PathNavigation.createPath` | `EntityPathfindEvent` | A–H | 1 |
| `world.entity.animal.panda.Panda.sit` | `EntityToggleSitEvent` | A–H | 1 |
| `world.entity.animal.sheep.Sheep.ate` | `SheepRegrowWoolEvent` | A–H | 1 |
| `world.level.NaturalSpawner.isValidSpawnPostitionForType` | `PreCreatureSpawnEvent` | A–H | 1 |
| `world.level.block.BaseFireBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BasePressurePlateBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BigDripleafBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BubbleColumnBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.ButtonBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CactusBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CampfireBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CropBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.DetectorRailBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EndGatewayBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EndPortalBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EyeblossomBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.FrogspawnBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.HoneyBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.HopperBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LavaCauldronBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LayeredCauldronBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LilyPadBlock.entityInside` | `EntityInsideBlockEvent` | B–H | 1 |
| `world.level.block.NetherPortalBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.PitcherCropBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.SweetBerryBushBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.WaterlilyBlock.entityInside` | `EntityInsideBlockEvent` | A | 1 |
| `world.level.block.WebBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.WitherRoseBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |

### 对象哈希 · scalar

按字段计算哈希，省去可变参数数组。分配实验见[性能验证](#pg-performance)。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `network.chat.Style.hashCode` | `Objects.hash` | A–H | 1 |
| `network.chat.TextColor.hashCode` | `Objects.hash` | A–H | 1 |
| `server.level.TicketType.hashCode` | `Objects.hash` | A–H | 1 |
| `world.level.chunk.status.ChunkStep.hashCode` | `Objects.hash` | A–H | 1 |
| `world.level.levelgen.structure.BoundingBox.hashCode` | `Objects.hash` | A–H | 1 |
| `world.phys.Vec2.hashCode` | `Objects.hash` | D–H | 1 |

### 短路查询 · stream

将选定的流查询转换为可提前结束的循环。通用改写边界见[底层原理](#pg-core)。

| 类与方法 | 目标 | 构建 | 每版位置 |
|---|---|---|---|
| `server.players.SleepStatus.areEnoughDeepSleeping` | `Stream.anyMatch` | A–H | 1 |
| `world.entity.ai.sensing.GolemSensor.checkForNearbyGolem` | `Stream.anyMatch` | A–H | 1 |
| `world.item.enchantment.Enchantment.matchingSlot` | `Stream.anyMatch` | A–H | 1 |

源码包 `evidence/core` 中保留了带完整包名的逐构建记录。核对时按上表所列构建号选择对应文件。

### 7.0 · mob

[专题与测试](#pg-mob7)

| 类与方法 | 机制 | 构建 | 每版位置 |
|---|---|---|---|
| `world.entity.ai.sensing.Sensing.<init>` | `M01.sightCapacity` | A–H | 1 |
| `world.entity.ai.sensing.NearestLivingEntitySensor.doTick` | `M02.stableRanking` | A–H | 1 |
| `world.entity.ai.attributes.AttributeInstance.calculateValue` | `M03.unmodified` | A–H | 1 |
| `world.level.pathfinder.PathFinder.findPath` | `M04.pathOrdering` | A–H | 1 |
| `world.level.pathfinder.BinaryHeap.clear` | `M05.releaseHeap` | A–H | 1 |
| `world.level.pathfinder.WalkNodeEvaluator.checkNeighbourBlocks` | `M06.hazardTable` | A–H | 1 |
| `world.level.pathfinder.WalkNodeEvaluator.hasCollisions` | `M07.collisionFunction` | A–H | 1 |
| `world.phys.shapes.BitSetDiscreteVoxelShape.withFilledBounds` | `M08.voxelRanges` | A–H | 1 |
| `world.phys.shapes.DiscreteVoxelShape.firstFull` | `M09.columnBits` | A–H | 1 |
| `world.phys.shapes.DiscreteVoxelShape.lastFull` | `M09.columnBits` | A–H | 1 |
| `world.phys.Vec3.projectedOn` | `M10.scalarProjection` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.isFullContainer` | `M11.linearSlots` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.entityInside` | `M12.intakeOverlap` | A–H | 1 |
| `world.entity.item.ItemEntity.areMergable` | `M13.itemPrefilter` | A–H | 1 |

### 7.0 · world

[专题与测试](#pg-world7)

| 类与方法 | 机制 | 构建 | 每版位置 |
|---|---|---|---|
| `world.level.biome.BiomeManager.getBiome` | `W01.cornerPrefix` | A–H | 1 |
| `world.level.biome.Climate$RTree$Node.distance` | `W02.sevenAxes` | A–H | 1 |
| `world.level.lighting.ChunkSkyLightSources.fill` | `W03.replicatedLightFill` | A–H | 1 |
| `world.level.lighting.ChunkSkyLightSources.getHighestLowestSourceY` | `W04.packedLightMaximum` | A–H | 1 |
| `world.level.chunk.LevelChunkSection.setBlockState` | `W05.identicalSectionWrite` | A–H | 1 |
| `world.level.chunk.PalettedContainer.count` | `W06.paletteHistogram` | A–H | 1 |
| `world.level.material.FlowingFluid$SpreadContext.isHole` | `W07.fluidHoleBits` | A–H | 1 |
| `world.level.block.state.StateHolder.cycle` | `W08.propertySuccessor` | A–H | 1 |
| `world.level.levelgen.structure.pieces.PiecesContainer.isInsidePiece` | `W09.pieceMembership` | A–H | 1 |
| `world.level.levelgen.structure.pieces.PiecesContainer.calculateBoundingBox` | `W10.pieceEnvelope` | A–H | 1 |
| `world.level.levelgen.structure.templatesystem.StructureTemplate$Palette.blocks` | `W11.templateHit` | A–H | 1 |
| `world.level.levelgen.Heightmap.primeHeightmaps` | `W12.heightmapMask` | E–H | 1 |

### 7.0 · network

[专题与测试](#pg-network7)

| 类与方法 | 机制 | 构建 | 每版位置 |
|---|---|---|---|
| `server.level.ChunkTrackingView.difference` | `N01.columns` | A–H | 1 |
| `server.level.ChunkTrackingView.containsChunkAround` | `N02.nearest` | F–H | 1 |
| `network.Utf8String.write` | `N03.ascii` | A–H | 1 |
| `network.FriendlyByteBuf.writeEnumSet` | `N04.enumMask` | A–H | 1 |
| `nbt.CompoundTag.sizeInBytes` | `N05.entryCursor` | A–H | 1 |
| `nbt.CompoundTag.write` | `N05.entryCursor` | A–H | 1 |
| `nbt.ListTag.copy` | `N06.bulkScalarCopy` | A–H | 1 |
| `nbt.CompoundTag.getCompoundOrEmpty` | `N07.typedLookup` | A–H | 1 |
| `nbt.CompoundTag.getListOrEmpty` | `N07.typedLookup` | A–H | 1 |
| `nbt.StringTagVisitor.handleKeyEscape` | `N08.keyGrammar` | A–H | 1 |
| `nbt.StringTag.quoteAndEscape` | `N09.directQuote` | A–H | 1 |
| `nbt.StringTagVisitor.visitString` | `N09.directQuote` | A–H | 1 |
| `nbt.NbtOps.createByteList` | `N10.absoluteRead` | A–H | 1 |
| `resources.Identifier.toString` | `N11.identifierText` | A–H | 1 |
| `resources.Identifier.toLanguageKey` | `N12.fusedKey` | A–H | 2 |
| `nbt.ListTag.write` | `N13.inlineWrapper` | A–H | 1 |
| `nbt.ByteArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |
| `nbt.IntArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |
| `nbt.LongArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |

### 7.0 · foundation

[专题与测试](#pg-foundation7)

| 类与方法 | 机制 | 构建 | 每版位置 |
|---|---|---|---|
| `core.Cursor3D.advance` | `F01-carry` | A–H | 1 |
| `core.SectionPos.blockToSection` | `F02-packedSection` | A–H | 1 |
| `util.Mth.wrapDegrees` | `F03-degreeRange` | A–H | 2 |
| `util.Mth.ceillog2` | `F04-bitLength` | A–H | 1 |
| `util.Mth.log2` | `F04-bitLength` | A–H | 1 |
| `util.Mth.smallestEncompassingPowerOfTwo` | `F04-bitLength` | A–H | 1 |
| `util.ARGB.average` | `F05-colorAverage` | A–H | 1 |
| `util.StringUtil.stripColor` | `F06-formatMarker` | A–H | 1 |
| `util.StringUtil.endsWithNewLine` | `F07-lines` | A–H | 1 |
| `util.StringUtil.lineCount` | `F07-lines` | A–H | 1 |
| `util.StringUtil.filterText` | `F08-cleanRuns` | A–H | 1 |
| `core.NonNullList.clear` | `F09-linearClear` | A–H | 1 |
| `util.ArrayListDeque.copyCount` | `F10-ringSegments` | A–H | 1 |
| `util.ArrayListDeque.getIndex` | `F10-ringSegments` | A–H | 1 |
| `world.ticks.LevelChunkTicks.hasScheduledTick` | `F11-emptyTickIndex` | A–H | 1 |
| `world.ticks.LevelChunkTicks.pack` | `F12-tinyTickSave` | A–H | 1 |
| `world.level.saveddata.maps.MapItemSavedData$HoldingPlayer.createPatch` | `F13-pixelRows` | A–H | 1 |
| `util.random.WeightedList$Compact.get` | `F14-prefixWeights` | A–H | 1 |
| `util.ClassInstanceMultiMap.add` | `F15-baseBucket` | A–H | 1 |
| `util.ClassInstanceMultiMap.remove` | `F15-baseBucket` | A–H | 1 |

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/sites.md)

---

<a id="pg-compatibility"></a>

## 兼容性与验证

7.1 增加了[200 个可调用算法和分项启用说明](wiki/zh-CN/compute.md)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

PulseGuard 7.1.0 用 JDK 25 构建，目标字节码版本为 Java 21。按 [Paper 运行要求](https://docs.papermc.io/paper/getting-started/)，1.21.11 推荐 Java 21，表中的 26.x 使用 Java 25。主插件没有必需的前置插件。可选 [Core](#pg-core) 内含独立命名空间的 ASM 9.9.1。

### 实际核对的构建

| 编号 | Paper 构建 | 目标类 | 既有位置 | 本次位置 | 全部位置 | 额外跳过类 |
|---|---|---|---|---|---|---|
| A | [1.21.11 #133](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/133) stable | 139 | 120 | 65 | 185 | 1 |
| B | [26.1.1 #29](https://fill.papermc.io/v3/projects/paper/versions/26.1.1/builds/29) alpha | 139 | 120 | 65 | 185 | 1 |
| C | [26.1.2 #74](https://fill.papermc.io/v3/projects/paper/versions/26.1.2/builds/74) stable | 139 | 120 | 65 | 185 | 1 |
| D | [26.2 #135](https://fill.papermc.io/v3/projects/paper/versions/26.2/builds/135) stable | 140 | 121 | 65 | 186 | 0 |
| E | [26.3 #278](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/278) stable | 142 | 123 | 66 | 189 | 1 |
| F | [26.4 #71](https://fill.papermc.io/v3/projects/paper/versions/26.4/builds/71) alpha | 143 | 126 | 67 | 193 | 1 |
| G | [26.4.1 #74](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/74) alpha | 143 | 126 | 67 | 193 | 1 |
| H | [26.4.1 #90](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/90) beta | 143 | 126 | 67 | 193 | 1 |

点击版本号可查看 Paper 构建元数据。G 和 H 同属 26.4.1，分属 alpha 与 beta。每行记录一次完整的离线检查，未排除任何组。通用位置包括枚举、水平遍历、事件、对象哈希和短路查询。合计按代码替换位置计数。详见[逐方法清单](#pg-sites)。

### 十一个可排除组

下表列出每个构建可改写的位置，组内有多少种机制见[新增清单](wiki/zh-CN/directions.md)。前七组沿用 6.0。每次只需排除要定位的组，见 [Core 设置](#pg-core)。

| 组 | 每版位置 | 对应操作与说明 |
|---|---|---|
| `ai` | 2 | [实体决策](#pg-brainpaths)中的活动条件检查和最近物品选择 |
| `path` | 1 | [路径回溯](#pg-brainpaths)时组装节点 |
| `collision` | 3 | [碰撞](#pg-collision)中的射线裁剪、布尔扫掠和最近点 |
| `hopper` | 2 | [漏斗](#pg-hopperwire)槽位状态与接收方冷却检查 |
| `wire` | 2 | [红石粉](#pg-hopperwire)连接和相邻导电检查 |
| `chunk` | 2 | [区块存储](#pg-networkio)位解包和调色板重编码 |
| `packet` | 4 | [网络写入](#pg-networkio)的可变长整数、长度计算和固定位集 |
| `mob` | 14 | [实体与寻路](#pg-mob7) |
| `world` | 11–12 | [世界与光照](#pg-world7) |
| `network` | 19–20 | [追踪与协议](#pg-network7) |
| `foundation` | 21 | [基础与调度](#pg-foundation7) |

### 如何理解验证结果

- 主插件用八套 Paper API 独立编译，每套生成的 139 个类均与发布 JAR 逐一匹配。34 组共 244 项 JUnit 测试通过。覆盖配置迁移、监听器重载、事件取消、权限、区块调度与字节码改写等场景。
- 用 JDK 25 加载实际 Core 与每个构建的 Paper 类，再解析目标类的声明方法。A 另用 Java 21 复核。每行成功链接的类数与目标类数一致，转换错误和缺失依赖均为 0。
- A–C 额外加载的 `Vec2` 没有后续版本的 `hashCode` 方法，E–H 额外加载的 `Feature` 缺少早期版本的目标循环。这些类都在对应目标清单之外，按指纹保留原类。D 没有额外跳过。
- A 和 H 各自对照了原始与启用 Core 的 JVM 输出。每版 `GeometryProbe` 检查 100,000 组几何输入。`CodecProbe` 检查 600,022 次整数编码、513 个固定位集、320 组压缩数组及 8 组各 4,096 项调色板映射。两项实验在各自版本内的输出摘要分别一致。复测步骤见[碰撞](#pg-collision)与[编解码](#pg-networkio)。
- 7.0 的 A、H 还分别运行了 `FoundationProbe`、`ProbeWorld`、`MobProbe` 与 `NetworkProbe`。按同版原始类和启用代理后的结果核对。部分测试在内存中模拟状态，范围见[性能实验](#pg-performance)。
- 以上检查未启动 Paper 主程序，也未模拟多人负载。B–G 完成了链接检查，表中的两端样本实验仅覆盖 A 与 H。

### 部署后核对与回退

1. 记录 `/version` 的完整 Paper 构建号。先在相同的世界副本、插件组合和 JVM 配置下，分别测试原始服务端、仅主插件、主插件加 Core。每轮重启预热，再重放同一条操作路线，交替测试顺序。
2. 执行 `/pulse core`。类按需加载，数字可能低于离线表。排除组时保留整个原始类，相关通用改写也会减少。遇到意外跳过或错误时先保存启动日志和构建号，再按[安装说明](#pg-core)停服移除代理参数、重新启动。
3. 用 [Paper spark](https://docs.papermc.io/paper/profiling/) 记录热点，结合分配率、GC、平均与 P99 MSPT 对照[性能实验](#pg-performance)。在相近玩家数下验证寻路终点、碰撞边界、漏斗到货刻、活塞次序、区块内容、客户端解码和事件取消。20 TPS 仍可能对应不同的每刻成本。

### 范围限制

未列出的历史构建和后续构建需单独验证。Folia 不受支持。修改过核心类的服务端分支、其他字节码代理、第三方生成器和各种保护插件的组合仍需在副本中测试。即使 Core 匹配为零，主插件也可以独立工作。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/compatibility.md)

---

<a id="pg-performance"></a>

## 性能实验与复现

7.1 增加了[200 个可调用算法和分项启用说明](wiki/zh-CN/compute.md)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

**适用范围**　F07 / F09 仅作条件路径展示，未计入 51 项。调用入口或触发条件的限制见[排除说明](wiki/zh-CN/directions.md)。

本页把实际 Paper 类的独立实验、模拟调度和实服验收分开记录。尚未运行多人服务器压测。结果只说明指定调用在本机、指定 JVM 和输入下的表现。

### 7.0 的实测结果

使用 Paper 26.4.1 #90 beta 的实际实现类，JDK 25.0.5.1，初始与最大堆各 384 MiB。按原始、Core、Core、原始、原始、Core 的顺序启动六个独立进程。每个进程预热 8 轮，测量 11 轮，先取进程内中位数，再取同一条件下三个进程的中位数。每行的累积校验值在六次运行中都相同。原始读数和输入分别见 `evidence/core/*.cost` 和 `verify/MethodCosts.java`。

| 场景 | 每轮次数 | 原始 ns/次 | Core ns/次 |
|---|---|---|---|
| F01 遍历一个长方体 | 3,000 | 1,293.67 | 755.10 |
| F07 多行文本行数 | 80,000 | 236.82 | 45.60 |
| F09 动态列表填入 1,024 项再清空 | 700 | 127,091.00 | 1,547.29 |
| 8 项权重表，对照 | 120,000 | 6.93 | 3.79 |
| 16 项权重表，对照 | 120,000 | 9.45 | 5.91 |
| F14 从 256 项权重表抽取 | 120,000 | 38.71 | 33.68 |

- F01 每次从 (−2, 2, 3) 遍历到 (X, 8, 10)，X 在 5–15 之间变化。F07 输入包含 CRLF、LF 和 Unicode 行分隔符。
- F09 反复放入同一个对象引用并清空。这里刻意放大了从头部逐项删除的开销。固定大小箱子不走这条路径，不能把表中倍数套到普通箱子。
- F14 使用已建好的等权表和可重复的随机票号，不含建表开销。仅 128 项及以上走二分。8 项和 16 项仍走线性查找，计时差异不能归给二分。小输入、JIT 和系统调度都可能影响结果。
- [邻居排序](#pg-mob7)在 500 个合成候选的固定输入上，测距调用从 7,162 次降到 500 次。[预生成](wiki/zh-CN/features.md)在中心 (0, 0)、半径 128 的方形范围内，66,049 个目标只需单独保存 513 个边缘位置，另有区域目录和共用表。目标数、顺序及检查点保持一致。
- 计时没有启动服务器，没有测量玩家延迟、TPS 或 MSPT。两个端点的实际类对照和合成测试各有范围，详见[构建与复核](#pg-build)。

#### 重放本轮计时

在已构建的源码目录运行。`PAPER_CP` 要包含同一构建的实现类、API 与运行依赖。下例为 Bash。Windows 的类路径分隔符使用分号。先检查校验值，再比较多个独立进程的时间。

~~~sh
javac -proc:none --release 21 -cp "$PAPER_CP" -d build/probe verify/MethodCosts.java
java -Xms384m -Xmx384m -cp "build/probe:$PAPER_CP" MethodCosts
java -Xms384m -Xmx384m -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "build/probe:$PAPER_CP" MethodCosts
~~~

### 6.0 历史记录 · 真实 Paper 方法的独立计时

用 26.4.1 #90 beta 实现类、JDK 25.0.5.1 和固定 384 MiB 堆。每个条件启动三个独立 JVM，执行顺序为原版、Core、Core、原版、原版、Core。每个进程先预热八轮，再取十一轮每次调用耗时的中位数，表格取三个进程中位数的中位数。各项累积校验值均一致。原始记录在源码包 `evidence/core/6.0.0/*.cost`。

| 输入 | 原版 ns/次 | Core ns/次 |
|---|---|---|
| Path 8 | 118.47 | 38.14 |
| Path 128 | 12,644.16 | 371.68 |
| Path 1,024 | 128,916.45 | 2,962.82 |
| Unpack 4 bit | 1,397.02 | 1,005.37 |
| Unpack 8 bit | 1,981.42 | 888.72 |
| Unpack 13 bit | 2,568.85 | 893.80 |
| VarLong 7 bit | 0.59 | 0.59 |
| VarLong 64 bit | 8.26 | 5.24 |

- Path 只调用回溯，输入为已经连好的节点链。8、128 和 1,024 个节点每轮分别调用 60,000、3,750 和 468 次。长路径放大了头插的搬移成本。真实生物可能把大部分时间花在找邻居和地形评估。
- Unpack 每次解包 4,096 项，每轮 4,096 次。第一轮开发测试中 13 位走通用循环比原版慢，最终版使用固定移位，表中均为最终重测结果。未包含磁盘、地形生成和调色板分配。
- VarLong 每轮写 600,000 个数，复用一个 32 字节堆缓冲区。分别使用单字节值和均匀随机 long。前一项没有可见收益，后一项有大量长编码。JIT 能消除测试循环里的部分工作，尤其是单字节情况。该结果不能外推到整条 Netty 管线。
- 复验时在下节命令中把 `Workload.java` 换成 `Costs.java`，类名用 `Costs`，去掉 `color`，堆改为 `-Xms384m -Xmx384m`。种子和批量见源文件。同机调度、JIT 和输入分布会影响结果。

### 语义与调用次数对照

| 场景 | 数据与结果 | 没有验证的部分 |
|---|---|---|
| [感知](#pg-brainpaths) | 合成 256 个候选，距离调用 3,514 → 256，视线访问顺序一致 | 真实插件改动实体位置 |
| [碰撞](#pg-collision) | 两端各 100,000 组真实方法输入，输出逐字节相同 | 整服实体堆叠与移动负载 |
| [漏斗与红石](#pg-hopperwire) | 每端 1,024 组槽位、24 次插入、20,736 组粉线连接摘要一致。内存提供邻接和必要的堆叠属性 | 完整电路和 Bukkit 事件。导电分支仅用合成样例 |
| [选区](wiki/zh-CN/chunks.md) | 半径 8 从方形 289 个目标缩小到圆形 197 个，排除半径 4 后剩 148 个 | 实际磁盘耗时和依赖区块 |
| [网络与区块](#pg-networkio) | 两端同版本原始与变换输出文件 SHA-256 一致 | 真实登录、协议插件、反矿透和吞吐量 |

### 6.0 历史记录 · 实际类的分配实验

使用 Paper 26.4.1 #90 beta 的实际类，JDK 25.0.5.1，每个条件在独立进程运行。堆初始和上限均为 256 MiB，保留默认 JIT。预先生成 4,096 个输入，随机种子 12052026，预热 12 轮各 250,000 次。随后每轮执行 1,000,000 次 hashCode，记录七轮当前线程分配字节的中位数。最终累积哈希写入 volatile 变量并核对。

| 类 | 原始字节 / 百万次 | 启用 Core | 原始与启用后校验值 |
|---|---|---|---|
| `TextColor` | 40,000,000 | 0 | 91,349,474 |
| `Vec2` | 56,000,000 | 0 | -243,965,130 |

两组各自七次读数相同。0 仅表示被测循环内没有观察到新增的线程分配。它不包含预热、输入构建、常量解析、类加载、其他线程或 Minecraft 其余开销。每个调用省下的字节不能换算为服务器每秒收益，实际调用频率和 JIT 优化会改变结果。没有把这组实验推广到其他类。

### 在本地重复实验

源码包的 `verify/Workload.java` 需要有权使用的对应版本运行类和依赖。`PAPER_CP` 指向实际 Paper 核心、匹配 API 及依赖组成的 Java 类路径。以下为 Bash 示例，Windows 将类路径分隔符换为分号并使用相应的环境变量语法。在已构建的源码根目录执行。

~~~sh
javac -proc:none -cp "$PAPER_CP" -d build/probe verify/Workload.java
java -Xms256m -Xmx256m -cp "build/probe:$PAPER_CP" Workload color
java -Xms256m -Xmx256m -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "build/probe:$PAPER_CP" Workload color
~~~

两条 java 命令里的 `color` 都替换为 `vec` 后再试。核对 hash 相同、原始 transformations 为 0、启用后至少为 1。ThreadMXBean 不支持分配计数时实验会停止。源码包 `evidence/core/6.0.0/*.perf` 包含原始七轮读数。

### 行为与调度对照

- `Faces.java` 与 `VerifyFaces.java` 以真实 Paper 方向类和 Guava 运行测试循环，分别加载原始与改写后的测试类。1.21.11 #133 和 26.4.1 #90 各比较 49 组。另有合成循环连续运行 10,000 次只创建一次迭代器，直接向外返回的迭代器仍逐次创建。
- `HotPathsTest` 逐一比较 10,000 组对象字段，包括空值、NaN、符号零和整数边界。另测有副作用的引用字段，保证读取顺序。`StreamsTest` 复核短路次数、自定义列表降级和错误签名。事件测试覆盖动态注册、取消、解除和生成中止。
- `ProbeWindowTest` 用 289 个已完整生成的目标、下一 tick 返回的状态和固定时钟，41 个模拟 tick 内确认全部目标，峰值 8 个状态查询、0 次实际加载请求。`ChunkBrokerTest` 把 64 个同目标的等待者合并到 1 次底层 API 请求。两个数字都没有测量磁盘耗时。

### 判断是否值得上线

1. 各用独立副本比较原 Paper、仅主插件、主插件与 Core。再单独试一项原生设置。固定 JVM、插件、世界、玩家与路线，交换次序复测。
2. 用 [Paper spark](https://docs.papermc.io/paper/profiling/) 查对应方法、每秒分配、GC 时间、P95/P99 和实际产出。Core 计数无法显示运行频率。重启前导出报告，内存中的对照轮次不跨重启保存。
3. 同步验证机器吞吐、事件取消和等待时间。性能差异不大于基线波动时记录为未证实。出现世界行为差异、丢失保护取消或更高尾延迟时回退并保留可复现样例。详见[服主实操](wiki/zh-CN/fieldguide.md)。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/performance.md)

---

<a id="pg-research"></a>

## 服务器优化研究与取舍

7.1 增加了[200 个可调用算法和分项启用说明](wiki/zh-CN/compute.md)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。 参考 [Lithium 漏斗研究](https://github.com/CaffeineMC/lithium/blob/develop/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/README.md)对失败转移和比较器副作用的区分，M005 只复用纯判断。参考方法仅用于说明场景，不代表相应内部方法已被替换。

源码链接锁定到具体提交与行号。不同分支或 Paper 构建可能已有类似处理，服主无需安装这些分支或模组。研究仅查阅公开静态文件及商品说明，没有运行这些第三方插件或取得付费包内部源码。

### 7.0 的代码取舍

新清单 `research.tsv` 收录六个项目的 30 份固定提交文本。服务端补丁通过本地 Paper 实现类重新核对。下表按研究问题列出采用与舍弃的做法。商业资料仍仅使用公开说明。

| 研究问题 | 采用的路径 | 行为边界 |
|---|---|---|
| Leaf、Lithium、Moonrise 的实体处理 | [近邻排名、堆清理和位集](#pg-mob7) | 保留每轮候选顺序、距离并列和碰撞形状 |
| C2ME、Moonrise、Lithium 的地形与区段 | [角点共同计算、天光整字与直方图](#pg-world7) | 不加载外部原生库，不改变种子或随机数调用 |
| Paper、Leaf、Velocity 的数据路径 | [视野差集、缓冲区和标签](#pg-network7) | 比较相同输入时的回调顺序和完整字节 |
| Lithium、Leaf、Paper 的集合、地图与计划刻 | [局部算法替换](#pg-foundation7) | 不交换队列，不跨观察者复用最终像素 |

前一版资料单列在下方，未重复计入新功能。

### 6.0 源码比较与落地

6.0 的补充研究记录在 `research-v6.tsv`，收录 12 个项目的 43 份固定提交文本，含仓库、路径、链接和 SHA-256。5.0 的 7 个项目、40 份文件另存 `research-v5.tsv`。部分项目重叠，两份清单独立统计。下载的优化插件源码与补丁只做静态对照，未执行第三方插件。下文另列四款商业产品的公开机制，无法凭公开介绍确认其内部实现。

| 比较对象 | 可以减少的成本 | 本版选择与原因 |
|---|---|---|
| Leaf、Lithium 的实体和路径补丁 | 整体排序、行为条件反复求值、主线程搜索 | [按需选择、查表和路径构建](#pg-brainpaths)。保留感知周期，不向工作线程传递活动世界对象 |
| Moonrise、Leaf、TAB | 遍历形状、缓存碰撞结果、关闭特定玩家碰撞 | [精简几何运算](#pg-collision)。实体状态、门和活塞会改变可见形状，不持有跨刻答案 |
| Paper、Lithium、WildChests | 大容器反复遍历、失败搬运和自定义库存行为 | [只在能确认结果与容器类型时省去扫描](#pg-hopperwire)。保留冷却及自定义容器入口 |
| [Alternate Current](https://github.com/SpaceWalkerRS/alternate-current/blob/556dff5cf130f35a58d43380b51b42a258fde0e9/README.md)、Eigencraft 与 Lithium | 将粉线视为网络传播，减少重复邻居更新或重复取值 | 彻底改写传播会影响更新顺序。选择[单次查询内的重复判断消除](#pg-hopperwire)，避免改变线路使用的红石引擎 |
| Chunky、ViewDistanceTweaks | 选区外的目标和玩家间重叠的覆盖范围 | [圆形、外圈与按区域遍历](wiki/zh-CN/chunks.md)。预生成显式指定边界，保留日常视距 |
| Paper、Lithium、Leaf | 打包整数、方块编号和区段调色板重复转换 | [固定位移与当次映射](#pg-networkio)。不绕过区段生成、光照、票据和存档流程 |
| Velocity、PacketEvents、ProtocolLib、Paper | 读写协议字段、帧解析、发包拦截和按玩家处理 | [优化写入](#pg-networkio)。保留插件改包及反矿透处理，不跨玩家缓存最终区块包 |

可复核的具体源码链接位于各专题。开发时还读取目标构建的实际方法，逐一核对源码假设。归档补丁只反映指定提交。以下为 5.0 延续的研究，前三个短路案例已在当前 Core 保留。其余方向请以[功能清单](wiki/zh-CN/features.md)为准。

### 已采用的三处短路遍历

`anyMatch` 原本就会在首个匹配处停止。第 3 个候选命中时，两条路径都调用谓词 3 次。改写保留原始 `invokedynamic` 谓词，省去建立顺序流和终止操作的工作。迭代器与捕获变量仍可能分配，JIT 也可能优化原路径，所以不能从改写次数推算每 tick 节省的时间。

#### 铁傀儡感知

`GolemSensor.checkForNearbyGolem` 读取大脑已有的附近生物记忆。发现铁傀儡后停止遍历，由原方法更新记忆。空列表、记忆缺失和无匹配仍走各自的原分支。扫描半径、感知周期和记忆有效期均由服务端决定。 [Leaf 0123 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0123-Remove-stream-in-GolemSensor.patch#L15-L30)

#### 附魔与装备槽位

`Enchantment.matchingSlot` 检查当前附魔定义中的槽位组。保留捕获 `EquipmentSlot` 的原谓词，首次匹配即返回。小列表中建立流的固定成本可能占比较大。没有跨物品或数据包重载保存槽位匹配结果。 [Leaf 0125 L12](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0125-Remove-stream-in-matchingSlot.patch#L12-L24)

#### 深度睡眠检查

Leaf 合并了玩家计数和“至少一人真正熟睡”的检查。PulseGuard 仅改 `SleepStatus.areEnoughDeepSleeping` 的第二次 `anyMatch`。过滤、计数、模拟睡眠规则和百分比判定由原方法执行，保留两次检查的调用顺序。达到人数阈值仍须通过原服的真实睡眠判定。 [Leaf 0118 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0118-Remove-stream-and-double-iteration-in-enough-deep-sl.patch#L15-L35)

**适用边界**　类指纹、方法签名与连续指令都必须匹配。`ArrayList`、指定 JDK 数组和不可变列表实现、两种 Guava 不可变列表及 fastutil `ObjectArrayList` 可走直接迭代。其他列表调用自身的 `stream()`。遍历期间来源需要稳定。测试用独立类加载器比较睡眠检查模拟字节码的两条路径，覆盖空列表、提前返回、未命中、自定义流和异常。村民及附魔场景仍需在目标服复测。

### 方块坐标与碰撞候选

#### 坐标偏移与零距离

固定方向可以直接增减坐标，方向向量的分量也可以预先存下。Moonrise 在零距离时调用 `immutable()`。若传入可变位置，直接返回原对象会让调用者观察到下一次修改。应先核实目标 Paper 是否已有同类算术展开，再比较 JIT 编译后的耗时。 [lithium BlockPosMixin L31](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/math/fast_blockpos/BlockPosMixin.java#L31-L56) · [lithium DirectionMixin L16](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/math/fast_blockpos/DirectionMixin.java#L16-L42) · [Moonrise BlockPosMixin L18](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/BlockPosMixin.java#L18-L46)

#### 随机刻位置的生命周期

Leaf 重用可变坐标并在部分节点缓存写入时转成不可变值。另一补丁直接取内置方块注册表。可变游标只能用于引用不外传的范围。缓存键、延迟任务、插件回调和嵌套随机刻都可能保留引用。替换注册表还需证明各世界使用同一份注册数据。 [Leaf 0259 L12](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0259-Reduce-optimiseRandomTick-new-BlockPos-instance-crea.patch#L12-L59) · [Leaf 0297 L11](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0297-Avoid-registry-access-lookup-on-every-random-tick.patch#L11-L18)

#### 按区段过滤碰撞查询

Lithium 复用当前区块，跳过纯空气区段并检查可能越界的形状。只问是否碰撞时可在首个有效命中处结束。Moonrise 还按查询实体的硬碰撞属性缩小候选集，使用浮点容差。普通插件缺少完整的区段标志和实体索引，贴墙、船只和跨区段移动尤其需要复测。 [lithium ChunkAwareBlockCollisionSweeper L90](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/entity/movement/ChunkAwareBlockCollisionSweeper.java#L90-L138) · [lithium LithiumEntityCollisions L41](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/entity/LithiumEntityCollisions.java#L41-L67) · [Moonrise EntityGetterMixin L33](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/EntityGetterMixin.java#L33-L65) · [Moonrise CollisionUtil L48](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/patches/collisions/CollisionUtil.java#L48-L58)

#### 延迟读取手持物和下降状态

某些碰撞形状完全不询问手持物或下降状态。Lithium 首次询问时才读取并保存在当前碰撞上下文。若期间换手、潜行或触发插件回调，延迟读取可能不同于构造时快照。只有能限定单次查询生命周期时才适用。 [lithium EntityCollisionContextMixin L59](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/shapes/lazy_shape_context/EntityCollisionContextMixin.java#L59-L115)

### 寻路、感知与生物上限

#### 路径类型与邻居危险标记

Lithium 分开记录方块的路径类型与对邻居的影响。邻域全部位于同一区段且能证明区段没有危险时，可以跳过邻居扫描。潜影盒形状可能依赖方块实体，未知就应回退。Purpur 的铁轨与切石机补丁说明分支规则也会影响路径。跨世界只按材料缓存容易误判。 [lithium BlockStatePathingCache L9](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/ai/pathing/BlockStatePathingCache.java#L9-L20) · [lithium BlockStateBaseMixin L33](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/BlockStateBaseMixin.java#L33-L60) · [lithium WalkNodeEvaluatorMixin L36](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/WalkNodeEvaluatorMixin.java#L36-L46) · [lithium PathNodeCache L42](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/ai/pathing/PathNodeCache.java#L42-L97) · [Purpur WalkNodeEvaluator L3](https://github.com/PurpurMC/Purpur/blob/9a2b61991edfb47789868397d590a90e1d587ae5/purpur-server/minecraft-patches/sources/net/minecraft/world/level/pathfinder/WalkNodeEvaluator.java.patch#L3-L23)

#### 最近兴趣点的距离下界

Lithium 为待搜索区段和下一圈区块计算最小可能距离。最优候选严格近于剩余空间的下界时可以提前返回。等距时仍须考虑高度、区块和次序。另一个等距的床或工作站可能改变村民绑定，要求完整索引和占用条件。 [lithium NearbyPointOfInterestStream L42](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L42-L62) · [lithium NearbyPointOfInterestStream L291](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L291-L311) · [lithium NearbyPointOfInterestStream L406](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L406-L423)

#### 何时能停止感知

只问有无目标时，首次匹配即可结束。后续 AI 还会读取完整玩家列表时，必须保留过滤、距离排序和所有符合条件的玩家。Leaf 展示了两种情形。移植时还要检查列表可变性、同距离玩家次序和回调次数。 [Leaf 0122 L25](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0122-Remove-stream-in-PlayerSensor.patch#L25-L58) · [Leaf 0129 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0129-Remove-stream-in-MobSensor.patch#L16-L27)

#### 按玩家刷怪上限与追踪列表

Leaf 在一次生成中复用同世界区块数据，但每个类别仍重读可能被回调替换的玩家追踪器。Moonrise 用对象身份索引，删除时以末尾元素补位，避免搬移尾段。代价是额外索引和顺序变化，固定顺序逻辑不能直接采用。 [Leaf 0315 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0315-Reuse-chunk-data-for-per-player-mob-caps.patch#L15-L45) · [Moonrise ReferenceList L43](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/common/list/ReferenceList.java#L43-L73)

### 物品、配方与对象分配

#### 背包遍历与菜单同步

Leaf 将部分背包扫描改成下标循环，同时让菜单监听和远端同步共享重置后的物品副本供应器。固定长度且支持随机访问的列表适合按下标读。若监听器在回调中再次打开菜单或修改物品，共用供应器可能被覆盖。测试需要同时比较客户端显示、服务端堆栈和插件事件参数。 [Leaf 0166 L31](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0166-Remove-iterators-from-Inventory.patch#L31-L69) · [Leaf 0265 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0265-Reduce-AbstractContainerMenu-allocations.patch#L16-L29)

#### 精确配方匹配与去重

Paper 区分普通物品与精确物品，后者还要比较组件。ModernFix 的旧版 Forge 分支按自定义相等规则合并重复原料值。可借鉴的是先缩小候选再验证。仅用材料名或哈希值直接决定结果，可能让不同组件的物品互相替代。候选索引还要随配方注册、移除和数据包重载失效。 [Paper 0030 L21](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0030-Improve-exact-choice-recipe-ingredients.patch#L21-L77) · [Paper 0030 L389](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0030-Improve-exact-choice-recipe-ingredients.patch#L389-L410) · [ModernFix IngredientValueDeduplicator L46](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/forge/recipe/IngredientValueDeduplicator.java#L46-L110)

#### 空数组、静止向量与爆炸阻力

Leaf 的补丁分别处理重复的零长度数组、静止实体的速度向量以及结果未变化的爆炸阻力包装值。这三种对象的复用条件不同。数组即使为空也可能参与身份比较，浮点运算还要考虑负零和非有限值，爆炸来源的回调必须照常执行。只有能证明没有可观察差异时才适合逐处替换。 [Leaf 0039 L42](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0039-Reduce-array-allocations.patch#L42-L94) · [Leaf 0286 L10](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0286-reduce-computeSpeed-Vec3-allocations.patch#L10-L18) · [Leaf 0041 L35](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0041-Reduce-lambda-and-Optional-allocation-in-EntityBased.patch#L35-L47)

#### 数据升级与报错成本

ModernFix 的延迟数据修复器在无需升级时直接返回，真正升级或查询 schema 才触发初始化。它把部分启动成本推迟到首次使用。另一补丁仅缩短配方重载错误的输出。前者要测试旧存档第一次加载的延迟，后者可能丢失定位问题所需的堆栈，均不能当作正常游戏 tick 的加速。 [ModernFix LazyDataFixer L22](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/dfu/LazyDataFixer.java#L22-L45) · [ModernFix RecipeManagerMixin L8](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/common/mixin/perf/datapack_reload_exceptions/RecipeManagerMixin.java#L8-L15)

### 区块请求、存盘与发包

#### 近期请求与区块票据

Lithium 把位置与请求状态编码成紧凑键，线性检查小型近期缓存，并尝试避免同 tick 重复建立已有足够等级的票据。未加载结果不能直接用于必须创建的请求。还要区分目标状态、线程、世界和票据有效期。普通插件不能用一份跨 tick 的坐标表代替服务端票据系统。 [lithium ServerChunkCacheMixin L21](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/chunk_access/ServerChunkCacheMixin.java#L21-L27) · [lithium ServerChunkCacheMixin L74](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/chunk_access/ServerChunkCacheMixin.java#L74-L116)

#### 高度图与客户端区块包

Leaf 以 `EnumMap` 直接收集客户端需要的高度图，仍然复制底层数组。Paper 发送前还会处理方块实体的 NBT。复制保证构包后世界变化不会污染已有快照。若跨玩家复用完整包，还需区分反矿透视图、接收者权限、光照版本和其他插件的改写。直接共享最终字节可能让客户端看到错误数据。 [Leaf 0308 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0308-Optimize-chunk-packet-construction.patch#L16-L43) · [Paper ClientboundLevelChunkPacketData L12](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/network/protocol/game/ClientboundLevelChunkPacketData.java.patch#L12-L19)

#### 破坏进度包和网络刷新

一次破坏进度更新有多个接收者时，Leaf 复用同一包对象，同时分别判定每个接收者。Paper 的连接层还处理包就绪状态、附加包、发送顺序和刷新合并。共享对象可以少构造包，向每个玩家发送的数据量仍需单独统计。能改写包的监听器可能让前一人的修改影响下一人。 [Leaf 0056 L24](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0056-Reduce-block-destruction-packet-allocations.patch#L24-L46) · [Paper 0005 L57](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0005-Optimize-Connection-and-add-advanced-packet-support.patch#L57-L80) · [Paper 0005 L380](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0005-Optimize-Connection-and-add-advanced-packet-support.patch#L380-L394)

#### 存盘序列化与读回验证

C2ME 预编码常用 NBT 字段名，通过专用写入器管理堆外缓冲区，并提供可选的读回检查。这样可以降低部分堆内分配，同时引入容量增长、释放和异常路径的维护成本。读回成功只说明结构可解析，还要对比方块实体、刻计划和世界版本等语义。此处未替换 Paper 的存盘格式或写入器。 [C2ME-fabric ChunkDataSerializer L88](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/ChunkDataSerializer.java#L88-L113) · [C2ME-fabric NbtWriter L49](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/NbtWriter.java#L49-L65) · [C2ME-fabric NbtWriter L533](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/NbtWriter.java#L533-L544) · [C2ME-fabric ValidationUtils L32](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/utils/ValidationUtils.java#L32-L50)

### 付费与商业产品的公开机制

商品说明能确认厂商描述的处理方式，无法核实内部缓存键、锁策略、兼容性或提速比例。下面四项只用于比较方案，未移植产品代码。

| 产品 | 公开方法 | 原版行为与测量代价 |
|---|---|---|
| [CryoHoppers](https://builtbybit.com/resources/cryohoppers-ultra-fast-hoppers.114141/) | 批量转移，跨越多级漏斗直达末端仓库。 | 能少做中间转移，但比较器、途中分流和物品到达刻都可能变化。要比较每千件耗时与中途各槽状态。 |
| [ProHopper](https://builtbybit.com/resources/prohopper-folia-support.82057/) | 全服调整漏斗的转移周期。 | 周期更短时单位时间内可能执行更多工作。应同时报告每秒吞吐和每件物品的 CPU 成本。 |
| [Custom Hopper](https://builtbybit.com/resources/custom-hopper-next-gen-collection.70524/) | 在整个区块按间隔或即时收集物品。 | 可缩短掉落物存活时间，拾取距离和竞争次序也会改变。要验证水流分类和玩家拾取。 |
| [VisibilityFirewall](https://builtbybit.com/resources/visibilityfirewall-anti-xray-anti-es.142310/) | 根据朝向和遮挡过滤外发世界与实体信息。 | 每个玩家的可见内容可能不同。检查遮挡和重新显示也要 CPU，应分别测量出站流量与服务器耗时。 |

### 如何验证是否真的减少开销

1. 固定 Paper 构建、Java 参数、插件列表与世界副本。两轮只改变待测组件，先预热，再交替重复相同操作。已有 Core 启动时先核对实际命中位置。
2. 村民场景记录感知次数、命中位置和记忆，附魔场景比较每个槽位的返回值，睡眠场景包含真实睡眠、模拟睡眠和混合人数。任一结果改变就先调查行为。
3. 优先比较相同工作量下的线程 CPU 时间、分配字节、GC 暂停和每 tick 耗时的中位数及第 95 百分位。网络还要单列接收者数量、编码字节和实际包数。
4. 将未命中、空列表、列表首尾命中分开统计。若 JIT 已消除原始分配，优化可能没有可测收益。字节码校验通过与服主实测的性能收益是两项独立结论。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/research.md)

---

<a id="pg-build"></a>

## 从源码构建与复核

源码包内的 PulseGuard 目录是工程根目录。使用 JDK 25、Gradle 9.9.4、Python 3.10 或更高版本。测试使用 JUnit 与 MockBukkit。首次构建需要访问 Maven Central 和 PaperMC。日常安装只需要已构建的 JAR。

### 构建命令

~~~sh
gradle clean test jar coreClasses verifyExample
python verify/pack_core.py
python verify/check.py --jar build/libs/PulseGuard-7.1.0.jar
python verify/generate_compute.py --check
python verify/build_compute_pages.py --check
python verify/build_wiki.py wiki Wiki.html
python verify/build_readme.py wiki .
python verify/check_directions.py
~~~

- `build/libs/PulseGuard-7.1.0.jar` 为插件和离线工具。`build/libs/PulseGuard-Core-7.0.0.jar` 为可选组件。打包程序对 Gradle 缓存的 ASM、ASM Tree 和 ASM Analysis 9.9.1 三个 JAR 核对固定摘要，再重定位到私有包名。BSD 许可随 Core 提供。
- `verify/check.py` 校验固定 Paper API 和编译依赖，逐类对照主插件。它不验证运行中的世界。更换编译器或依赖后，类指纹可能变化。
- `verify/build_wiki.py` 从成对的 Markdown 文件生成两种语言共用的 HTML。同一页面的文件名、标题层级和次序须对应。`wiki/order.txt` 定义页面顺序。

### Core 变更审核

`src/core` 保存转换器和输入、输出指纹。`verify/Inspect.java` 用于维护者在审查目标代码后对本地 Paper 核心类做变更点分析，`verify/Linkage.java` 在独立 JVM 里加载列出的类。需使用合法取得、已核对的 Paper 运行类和依赖，不能只传入 API JAR 或启动器。工程未分发 Minecraft、Paper 服务端或其他插件。

`evidence/core` 包含各构建类、方法、枚举或事件类型清单和 JVM 验证结果。审核时应逐一核对控制流、局部变量、异常与栈映射、动态监听器和类加载器，并重新做真实插件组合对照。新增构建不能只更新摘要就视为通过。

### 内容与项目边界

普通插件、Core、离线工具和 Wiki 都可独立检查。使用 [Java Instrumentation](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/package-summary.html)、[Paper API](https://jd.papermc.io/paper/) 及 [ASM](https://asm.ow2.io/)。测试中生成的模拟类不进入发行 JAR。此项目为独立工具，与 Mojang、Microsoft 或 PaperMC 无官方隶属关系。

### 同步 Markdown 与复核清单

以 wiki 子目录中的成对页面为准。运行上述两个文档脚本后，重新检查 README、REFERENCE、OPERATIONS、TECHNICAL、CHANGELOG 和英文副本。主 README 包含所有主题，单册仅选取对应章节。源码中的 evidence/research.tsv 提供文件级研究出处。微基准见[性能实验](#pg-performance)。

### 重放真实类对照

准备与目标版本一致的服务端实际类、API 和运行依赖，将其类路径设为 `PAPER_CP`。下例使用类 Unix shell，在临时目录生成两个二进制结果并逐字节对照。Windows 的类路径分隔符改用分号。请使用同一构建和依赖比较。

~~~sh
probe_dir=$(mktemp -d)
javac -proc:none --release 21 -cp "$PAPER_CP" -d "$probe_dir" verify/CodecProbe.java verify/TestPaths.java
java -Xverify:all -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/plain.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/core.bin"
cmp "$probe_dir/plain.bin" "$probe_dir/core.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" TestPaths
~~~

`CodecProbe` 应从 `packet=0 chunk=0` 变为 `packet=4 chunk=2`，`TestPaths` 对应 12 项检查与一项路径转换。还应去掉启动参数单独运行一次 `TestPaths`。`GeometryProbe` 见[碰撞实验](#pg-collision)，`Costs` 与 `Workload` 见[计时和分配](#pg-performance)。Windows 可运行 `verify/hopperwire/Compare.ps1 -PaperClasspath $env:PAPER_CP -CoreJar build/libs/PulseGuard-Core-7.0.0.jar`。它启动独立进程并比较两份结果摘要，测试中使用内存方块和容器，不加载世界。

源码包 `evidence/core` 中的 `.check` 为类链接结果，`.probe` 为二进制对比摘要，`.paths` 为节点检查，`.cost` 为计时，`*-hopper.compare` 为漏斗与红石夹具结果。测试程序不随插件执行。

### 复核 51 项清单

`verify/check_directions.py` 校验中英文 Wiki 与 README 的 51 个唯一编号，再把各构建的检查清单按编号去重，并与 JVM 类加载记录交叉核对。P01–P03、P05、P06 走普通插件的测试，用例覆盖掉落合并顺序、预生成坐标与断点、共享读取的取消与回收、装饰状态和玩家轮询。此脚本检查记录的一致性，重新验证字节码需要对应服务端类。

| 程序 | 真实实现类的独立对照范围 |
|---|---|
| `MobProbe` | 在两个端点分别对照 101,365 项，具体输入与模拟世界边界见[实体篇](#pg-mob7) |
| `ProbeWorld` | 12 组场景，含 80,000 个生物群系坐标。旧端点没有 W12 转换，见[世界篇](#pg-world7) |
| `NetworkProbe` | 各 2,048 组视野、195 项 ASCII、131,072 项枚举与 512 组 NBT。另对新版检查 65,536 个矩形，见[网络篇](#pg-network7) |
| `FoundationProbe` | 945 个长方体、150,000 组数值和颜色、10,000 组文本、5,000 组队列、5,806 个权重票号等。地图像素依赖模拟测试，见[基础篇](#pg-foundation7) |

核对 `evidence/core/*-MobProbe.compare`、`*-ProbeWorld.compare` 和 `*.probe` 时，除输出相同外还需确认计数器确实记录了转换。真实类对照未运行 Paper 主循环。`MethodCosts` 的参数、预热和原始计时见[性能实验](#pg-performance)。

#### 静态调用复核

使用项目依赖中的 ASM 9.9.1。在 Bash 中将 `ASM_JAR` 设为 asm 核心库，`PAPER_IMPL` 设为已核验的运行实现 JAR，`API_ID` 设为 `evidence/core/release-report.json` 中的 api 字段。程序只解析输入字节，不启动服务器。统计合并了同名重载，可能包含不会实际执行的接口分派，也无法发现反射及外部插件调用。

~~~sh
javac -proc:none --release 21 -cp "$ASM_JAR" -d build/probe verify/Callers.java
java -cp "build/probe:$ASM_JAR" Callers "$PAPER_IMPL" "evidence/core/$API_ID.txt"
~~~

### 7.1 的离线验证

`gradle verifyCompute` 运行四组算法对照。`gradle verifyExample` 编译示例并在 800 份固定输入上比较示例与回退分支。服务测试还覆盖错误参数、版本不匹配、注册、注销和关闭后 200 个入口的拒绝路径。`build/libs/PulseGuard-Checks-7.1.0.jar` 仅供离线使用。可选示例生成在 `build/examples`。不要复制验证器到插件目录。

`evidence/compute/catalog.tsv` 提供 200 个编号、方法、两种语言和参考方法。更新时先改各组算法和测试，运行 `python verify/generate_compute.py` 与 `python verify/build_compute_pages.py`，再构建手册。重新计时可在源码目录运行下面的命令。Windows 类路径改用分号。

~~~sh
java -ea -Xmx384m -jar build/libs/PulseGuard-Checks-7.1.0.jar build/libs/PulseGuard-7.1.0.jar M002,E017,W003,N014
java -ea -Xms384m -Xmx384m -cp "build/libs/PulseGuard-7.1.0.jar:build/libs/PulseGuard-Checks-7.1.0.jar" io.pulseguard.lab.WorldBench
~~~

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/build.md)

---
