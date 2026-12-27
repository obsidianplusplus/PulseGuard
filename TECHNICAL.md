# PulseGuard 6.0.0 · 底层原理与验证

[简体中文](TECHNICAL.md) · [English](TECHNICAL.en.md)　/　[Wiki HTML](Wiki.html#zh-CN/core) · [Wiki Markdown](wiki/zh-CN/core.md)

[Paper 服务器性能优化](README.md) · [命令与配置手册](REFERENCE.md) · [服主操作手册](OPERATIONS.md) · [更新记录](CHANGELOG.md)

<a id="pg-toc"></a>

## 本文目录

1. [Core 底层优化](#pg-core)
2. [实体决策与路径回溯](#pg-brainpaths)
3. [碰撞、射线与最近点](#pg-collision)
4. [漏斗与红石粉](#pg-hopperwire)
5. [区块解包、调色板与发包编码](#pg-networkio)
6. [Core 逐方法改写清单](#pg-sites)
7. [兼容性与验证](#pg-compatibility)
8. [性能实验与复现](#pg-performance)
9. [服务器优化研究与取舍](#pg-research)
10. [从源码构建与复核](#pg-build)

<a id="pg-core"></a>

## Core 底层优化

Core 是可选的 Java 启动组件。它使用 [JVM 类转换接口](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/ClassFileTransformer.html)，只在类初次加载时处理内存中的字节码。已编译的 Paper 文件、世界存档与游戏资源不变。建议先在世界副本和原有插件组合上验证。

### 安装与撤销

1. 正常停服。将 `PulseGuard-Core-6.0.0.jar` 放在服务端根目录，和 Paper 的 JAR 同级。普通插件仍留在 `plugins/`。
2. 在现有 Java 启动命令的 `-jar` 前加入下方参数。保留现有内存、GC 和启动选项。示例中的 `paper.jar` 换成自己的服务端文件名。
3. 看启动日志是否出现 `[PulseGuard Core 6.0.0]`，进服后执行 `/pulse core`。如果面板无法编辑 JVM 参数，直接使用普通插件。
4. 回退时停服并移除 `-javaagent` 参数，再正常启动。先去掉参数，再移动文件，否则 JVM 可能因找不到文件而无法启动。插件重载不会卸载已生效的类修改。

~~~sh
java -javaagent:PulseGuard-Core-6.0.0.jar -jar paper.jar --nogui
~~~

### 按方向单独排除

使用 Core 时，已通过指纹校验的组默认参加转换。排查时只需修改 JVM 参数，保留一份 `settings.yml`。以下例子排除漏斗和红石，再用同一台机器、同一输入比较结果。

~~~sh
java -Dpulseguard.core.disable=hopper,wire -javaagent:PulseGuard-Core-6.0.0.jar -jar paper.jar --nogui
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

按 [Core 安装说明](#pg-core) 在启动命令的 `-jar` 前加入 `-javaagent:PulseGuard-Core-6.0.0.jar`。这组改动依赖 Core，无需启用农场或机器干预。检查 `/pulse core` 和[位置清单](#pg-sites)。完整覆盖需要 `AABB` 和 `VoxelShape` 两个类分别通过输入及输出指纹检查并加载。计数代表类加载时的处理，无法表明某个服务器经常走到这些方法。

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
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-6.0.0.jar -cp "$probe_dir:$PAPER_CP" GeometryProbe "$probe_dir/core.bin"
cmp "$probe_dir/base.bin" "$probe_dir/core.bin"
~~~

确认 Core 的类指纹与对应构建匹配。没有发生转换时输出也可能相同。若报找不到类，检查是否只提供了启动器或缺少运行依赖。原始结果摘要见源码中的 `evidence/core/geometry-summary.txt`。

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

按 [Core 安装说明](#pg-core) 把 `-javaagent:PulseGuard-Core-6.0.0.jar` 放在 `-jar` 前，完整重启。普通插件单独安装时不会改动这些内部方法。先让漏斗实际搬运物品，再放置和通电红石粉，执行 `/pulse core` 查看 Core 状态。下表中的名称可在[改写位置清单](#pg-sites)和验证结果里查找。不同版本或服务端分支可能绕过某个方法，匹配到方法也不能说明它在当前负载下很热。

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

PulseGuard Core 6.0.0 在每个核对过的构建上新增七组共 16 处改写。下表按 Paper 构建分开统计。一次代码替换计一个位置，同一算法可能用于多个位置。位置数无法反映执行频率、功能数量或省下的时间。

### 先确定构建

| 编号 | Paper 构建 | 目标类 | 通用位置 | 七组位置 | 合计 | 额外跳过类 |
|---|---|---|---|---|---|---|
| A | [1.21.11 #133](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/133) stable | 100 | 104 | 16 | 120 | 0 |
| B | [26.1.1 #29](https://fill.papermc.io/v3/projects/paper/versions/26.1.1/builds/29) alpha | 100 | 104 | 16 | 120 | 0 |
| C | [26.1.2 #74](https://fill.papermc.io/v3/projects/paper/versions/26.1.2/builds/74) stable | 100 | 104 | 16 | 120 | 0 |
| D | [26.2 #135](https://fill.papermc.io/v3/projects/paper/versions/26.2/builds/135) stable | 101 | 105 | 16 | 121 | 0 |
| E | [26.3 #278](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/278) stable | 102 | 107 | 16 | 123 | 1 |
| F | [26.4 #71](https://fill.papermc.io/v3/projects/paper/versions/26.4/builds/71) alpha | 103 | 110 | 16 | 126 | 1 |
| G | [26.4.1 #74](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/74) alpha | 103 | 110 | 16 | 126 | 1 |
| H | [26.4.1 #90](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/90) beta | 103 | 110 | 16 | 126 | 1 |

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

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/sites.md)

---

<a id="pg-compatibility"></a>

## 兼容性与验证

PulseGuard 6.0.0 用 JDK 25 构建，目标字节码版本为 Java 21。按 [Paper 运行要求](https://docs.papermc.io/paper/getting-started/)，1.21.11 推荐 Java 21，表中的 26.x 使用 Java 25。主插件没有必需的前置插件。可选 [Core](#pg-core) 内含独立命名空间的 ASM 9.9.1。

### 实际核对的构建

| 编号 | Paper 构建 | 目标类 | 通用位置 | 七组位置 | 合计 | 额外跳过类 |
|---|---|---|---|---|---|---|
| A | [1.21.11 #133](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/133) stable | 100 | 104 | 16 | 120 | 0 |
| B | [26.1.1 #29](https://fill.papermc.io/v3/projects/paper/versions/26.1.1/builds/29) alpha | 100 | 104 | 16 | 120 | 0 |
| C | [26.1.2 #74](https://fill.papermc.io/v3/projects/paper/versions/26.1.2/builds/74) stable | 100 | 104 | 16 | 120 | 0 |
| D | [26.2 #135](https://fill.papermc.io/v3/projects/paper/versions/26.2/builds/135) stable | 101 | 105 | 16 | 121 | 0 |
| E | [26.3 #278](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/278) stable | 102 | 107 | 16 | 123 | 1 |
| F | [26.4 #71](https://fill.papermc.io/v3/projects/paper/versions/26.4/builds/71) alpha | 103 | 110 | 16 | 126 | 1 |
| G | [26.4.1 #74](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/74) alpha | 103 | 110 | 16 | 126 | 1 |
| H | [26.4.1 #90](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/90) beta | 103 | 110 | 16 | 126 | 1 |

点击版本号可查看 Paper 构建元数据。G 和 H 同属 26.4.1，分属 alpha 与 beta。每行记录一次完整的离线检查，未排除任何组。通用位置包括枚举、水平遍历、事件、对象哈希和短路查询。合计按代码替换位置计数。详见[逐方法清单](#pg-sites)。

### 七组新增改写的覆盖范围

下列七组在 A–H 的每个构建上都有相同数量的改写位置。执行路径取决于实际场景，例如发送数据包时不一定需要编码长整数。使用 `/pulse core` 核对当前已加载的类别。

| 组 | 每版位置 | 对应操作与说明 |
|---|---|---|
| `ai` | 2 | [实体决策](#pg-brainpaths)中的活动条件检查和最近物品选择 |
| `path` | 1 | [路径回溯](#pg-brainpaths)时组装节点 |
| `collision` | 3 | [碰撞](#pg-collision)中的射线裁剪、布尔扫掠和最近点 |
| `hopper` | 2 | [漏斗](#pg-hopperwire)槽位状态与接收方冷却检查 |
| `wire` | 2 | [红石粉](#pg-hopperwire)连接和相邻导电检查 |
| `chunk` | 2 | [区块存储](#pg-networkio)位解包和调色板重编码 |
| `packet` | 4 | [网络写入](#pg-networkio)的可变长整数、长度计算和固定位集 |

### 如何理解验证结果

- 主插件用八套 Paper API 独立编译，每套生成的 104 个类均与发布 JAR 逐一匹配。26 组共 179 项 JUnit 测试通过。覆盖配置迁移、监听器重载、事件取消、权限、区块调度与字节码改写等场景。
- 用 JDK 25 加载实际 Core 与每个构建的 Paper 类，再解析目标类的声明方法。A 另用 Java 21 复核。每行成功链接的类数与目标类数一致，转换错误和缺失依赖均为 0。
- E–H 解析依赖时还加载了 `net.minecraft.world.level.levelgen.feature.Feature`。其字节码与早期版本的已知指纹不一致，Core 保留原类。该类在 E–H 的目标清单之外，因此每行额外跳过 1 类。
- A 和 H 各自对照了原始与启用 Core 的 JVM 输出。每版 `GeometryProbe` 检查 100,000 组几何输入。`CodecProbe` 检查 600,022 次整数编码、513 个固定位集、320 组压缩数组及 8 组各 4,096 项调色板映射。两项实验在各自版本内的输出摘要分别一致。复测步骤见[碰撞](#pg-collision)与[编解码](#pg-networkio)。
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

本页把实际 Paper 类的独立实验、模拟调度和实服验收分开记录。尚未运行多人服务器压测。结果只说明指定调用在本机、指定 JVM 和输入下的表现。

### 真实 Paper 方法的独立计时

用 26.4.1 #90 beta 实现类、JDK 25.0.5.1 和固定 384 MiB 堆。每个条件启动三个独立 JVM，执行顺序为原版、Core、Core、原版、原版、Core。每个进程先预热八轮，再取十一轮每次调用耗时的中位数，表格取三个进程中位数的中位数。各项累积校验值均一致。原始记录在源码包 `evidence/core/*.cost`。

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

### 实际类的分配实验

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
java -Xms256m -Xmx256m -javaagent:build/libs/PulseGuard-Core-6.0.0.jar -cp "build/probe:$PAPER_CP" Workload color
~~~

两条 java 命令里的 `color` 都替换为 `vec` 后再试。核对 hash 相同、原始 transformations 为 0、启用后至少为 1。ThreadMXBean 不支持分配计数时实验会停止。源码包 `evidence/core/*.perf` 包含原始七轮读数。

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

6.0 的补充研究记录在 `research.tsv`，收录 12 个项目的 43 份固定提交文本，含仓库、路径、链接和 SHA-256。5.0 的 7 个项目、40 份文件另存 `research-v5.tsv`。部分项目重叠，两份清单独立统计。下载的优化插件源码与补丁只做静态对照，未执行第三方插件。下文另列四款商业产品的公开机制，无法凭公开介绍确认其内部实现。

源码链接锁定到具体提交与行号。不同分支或 Paper 构建可能已有类似处理，服主无需安装这些分支或模组。研究仅查阅公开静态文件及商品说明，没有运行这些第三方插件或取得付费包内部源码。

### 本轮源码比较与落地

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
gradle clean test jar coreClasses
python verify/pack_core.py
python verify/check.py --jar build/libs/PulseGuard-6.0.0.jar
python verify/build_wiki.py wiki Wiki.html
python verify/build_readme.py wiki .
~~~

- `build/libs/PulseGuard-6.0.0.jar` 为插件和离线工具。`build/libs/PulseGuard-Core-6.0.0.jar` 为可选组件。打包程序对 Gradle 缓存的 ASM、ASM Tree 和 ASM Analysis 9.9.1 三个 JAR 核对固定摘要，再重定位到私有包名。BSD 许可随 Core 提供。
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
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-6.0.0.jar -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/core.bin"
cmp "$probe_dir/plain.bin" "$probe_dir/core.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-6.0.0.jar -cp "$probe_dir:$PAPER_CP" TestPaths
~~~

`CodecProbe` 应从 `packet=0 chunk=0` 变为 `packet=4 chunk=2`，`TestPaths` 对应 12 项检查与一项路径转换。还应去掉启动参数单独运行一次 `TestPaths`。`GeometryProbe` 见[碰撞实验](#pg-collision)，`Costs` 与 `Workload` 见[计时和分配](#pg-performance)。Windows 可运行 `verify/hopperwire/Compare.ps1 -PaperClasspath $env:PAPER_CP -CoreJar build/libs/PulseGuard-Core-6.0.0.jar`。它启动独立进程并比较两份结果摘要，测试中使用内存方块和容器，不加载世界。

源码包 `evidence/core` 中的 `.check` 为类链接结果，`.probe` 为二进制对比摘要，`.paths` 为节点检查，`.cost` 为计时，`hopperwire.txt` 为漏斗与红石夹具结果。测试程序不随插件执行。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/build.md)

---
