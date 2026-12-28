# PulseGuard 7.1.0 · Paper 服务器性能优化

[简体中文](README.md) · [English](README.en.md)　/　[Wiki HTML](Wiki.html#zh-CN/home) · [Wiki Markdown](wiki/zh-CN/home.md)

**适用于标准 Paper 1.21.11–26.4.1，已核对 8 个具体构建。** 新装只需要 `plugins/PulseGuard-7.1.0.jar`，使用一份 `settings.yml`。客户端无需安装。可选 Core 需额外启动参数，Folia 不在支持范围内。

**[7.1 新增 200 个可调用算法](#pg-compute)**　[实体](#pg-entityops) · [世界](#pg-worldops) · [网络](#pg-networkops) · [机械](#pg-machineops)。默认关闭，离线验证并由调用插件接入后生效。只读示例使用其中 4 项。Core 保持 7.0.0，未新增自动替换游戏方法的补丁。

**[7.0 新增 51 项服务端优化](#pg-directions)**　5 项集成在普通插件，46 项使用 Core。八个构建各支持 50 或 51 项。另列 8 项条件改写和 1 项离线优化，不计入总数。可直接查看[实体与寻路](#pg-mob7)、[世界与区块](#pg-world7)、[网络与 NBT](#pg-network7)、[空间与数据结构](#pg-foundation7)，以及之前的[碰撞](#pg-collision)和[漏斗与红石](#pg-hopperwire)。

**要使用上述底层改动**，把 `PulseGuard-Core-7.0.0.jar` 放在服务端根目录，启动参数 `-javaagent:PulseGuard-Core-7.0.0.jar` 加在 `-jar` 前，重启后执行 `/pulse core`。预生成和共享读取只需普通插件。

按[完整功能清单](#pg-features)看适用场景，按[性能实验](#pg-performance)看前后差异。25 个一级命令、98 项设置和 9 项离线选项逐项列出。244 项测试通过。没有多人服 TPS 数据。

[命令与配置手册](REFERENCE.md) · [服主操作手册](OPERATIONS.md) · [底层原理与验证](TECHNICAL.md) · [200 项计算接口手册](COMPUTE.md) · [更新记录](CHANGELOG.md)

<a id="pg-toc"></a>

## 本文目录

1. [从这里开始](#pg-home)
2. [7.1 的 200 个计算接口](#pg-compute)
3. [实体、寻路与村庄 · 50](#pg-entityops)
4. [区块、地形与光照 · 50](#pg-worldops)
5. [发包、NBT 与界面 · 50](#pg-networkops)
6. [容器、红石与碰撞 · 50](#pg-machineops)
7. [7.0 新增的 51 项服务端优化](#pg-directions)
8. [完整功能清单](#pg-features)
9. [Core 底层优化](#pg-core)
10. [实体、路径、体素和物品搬运](#pg-mob7)
11. [世界生成、天光与区段处理](#pg-world7)
12. [区块追踪、网络与 NBT](#pg-network7)
13. [空间扫描、计划刻与常用算法](#pg-foundation7)
14. [实体决策与路径回溯](#pg-brainpaths)
15. [碰撞、射线与最近点](#pg-collision)
16. [漏斗与红石粉](#pg-hopperwire)
17. [区块解包、调色板与发包编码](#pg-networkio)
18. [Core 逐方法改写清单](#pg-sites)
19. [管理员命令、权限与面板](#pg-commands)
20. [settings.yml 全部配置项](#pg-settings)
21. [原生配置、区域文件抽样与静态装饰](#pg-tools)
22. [区块预生成](#pg-chunks)
23. [区块准备与传送](#pg-travel)
24. [可选自动调节与原版行为](#pg-gameplay)
25. [服主实操与验收指南](#pg-fieldguide)
26. [一份配置与升级迁移](#pg-config)
27. [服务器管理与性能排查](#pg-admin)
28. [兼容性与验证](#pg-compatibility)
29. [性能实验与复现](#pg-performance)
30. [服务器优化研究与取舍](#pg-research)
31. [常见问题与卸载](#pg-faq)
32. [从源码构建与复核](#pg-build)
33. [版本更新与升级检查](#pg-changelog)

<a id="pg-home"></a>

## 从这里开始

7.1 增加了[200 个可调用算法和分项启用说明](#pg-compute)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

PulseGuard 7.1.0 是面向标准 Paper 的性能插件。普通插件可以按范围补图、跳过已有区块、合并相同目的地的读取。可选 Core 直接改进实体决策、寻路、碰撞、漏斗、红石、区段转换与发包编码。新装保留原版行为频率，不需要挑选运行方案。

从[本版新增的 51 项机制](#pg-directions)开始，查看[实体与寻路](#pg-mob7)、[世界与天光](#pg-world7)、[视野与网络](#pg-network7)或[基础与调度](#pg-foundation7)。只安装普通插件时可以使用 P01–P03、P05、P06，另有 46 项需要单独安装 [Core](#pg-core)。

先读[完整功能清单](#pg-features)，按实际问题查[十二个实操案例](#pg-fieldguide)。精确入口见[命令与权限](#pg-commands)、[全部 98 个配置项](#pg-settings)和[底层修改位置](#pg-sites)。升级前看[更新记录](#pg-changelog)。

### 首次使用

1. 备份世界和配置，正常停服，移出旧版 PulseGuard JAR。只把 `PulseGuard-7.1.0.jar` 放入 `plugins/`。不要把带 Core 字样的文件放进这里。
2. 使用原来的启动方式开服，执行 `/pulse status` 或游戏内 `/pulse panel`。默认保留视距、模拟、刷怪、红石、漏斗和物品行为。
3. 升级后检查 `plugins/PulseGuard/settings.yml`。旧版开关会按原有效值迁移，新安装才使用全新的默认值。参阅[配置与迁移](#pg-config)。
4. 希望减少服务端内部的临时对象时，先在测试服阅读[底层组件](#pg-core)，按说明添加启动参数。基础插件不会自动注入 Core。

### 按问题找功能

| 遇到的情况 | 先采用的做法 | 相关页面 |
|---|---|---|
| 村民和生物面对成堆物品、长距离路径 | 检查感知排序和终点回溯 | [实体 AI 与寻路](#pg-brainpaths) |
| 密集碰撞、形状复杂的方块 | 分辨射线、扫掠和最近点查询 | [碰撞几何](#pg-collision) |
| 分类机与红石台阶 | 保留冷却与更新顺序，减少容器和导电查询 | [漏斗与红石](#pg-hopperwire) |
| 新区加载、区段重编码或发包 CPU 高 | 区分等待 I/O、调色板转换和协议写入 | [区块与网络](#pg-networkio) |
| 大地图补缺或新区开放 | 区域顺序、状态前瞻、断点续作 | [区块预生成](#pg-chunks) |
| 多人同时前往一处 | 共享同一目标的在途读取 | [传送与开发接口](#pg-travel) |
| 存档 CPU 高、爆炸密集、静态展厅 | 逐项验证原生开关或选择性冻结装饰 | [原生工具](#pg-tools) |
| 大量实体、掉落物或机器 | 确认允许改变哪些行为，再开单项功能 | [可选调节](#pg-gameplay) |
| 卡顿来源不清楚 | 看慢帧与调用位置，做相同负载的对照 | [管理与排查](#pg-admin) |

### 支持范围

支持标准 Paper 主线程模型，目标为 1.21.11 到 26.4.1。已检查 7 个版本的 8 个特定构建。其他构建的 Core 会逐类核对指纹。客户端无需安装，Folia 不在支持范围内。完整范围见[兼容性与验证](#pg-compatibility)。

### 使用这份文档

顶部可切换中英文。离线 HTML 还支持搜索、页内目录、深浅主题和代码复制。快捷键 `/` 聚焦搜索，`Esc` 关闭浮层。语言切换仅影响文档，游戏内提示仍为中文。排查安装或回退问题请看[常见问题](#pg-faq)。开发者可查看[构建与复核](#pg-build)。

需要复核效果时可查看[微基准和复现实验](#pg-performance)。[开源和商业方案研究](#pg-research)标明采用、限制和暂未实现的技术。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/home.md)

---

<a id="pg-compute"></a>

## 7.1 的 200 个计算接口

**新装时 200 项全部关闭。** 主插件通过 `ComputeEngine` 提供计算服务。调用插件可将自己的扫描、排序、路径规划或编码交给对应方法。只有安装调用方、通过离线检查并启用相应编号，才会影响这部分工作量。没有调用方的服务器可以保持默认值。此次没有增加自动改写 Paper 的补丁。

| 组别 | 数量 | 典型工作 |
|---|---|---|
| [E001–E050 实体](#pg-entityops) | 50 | 共享路径、记忆筛选、目标选择、村庄与交易 |
| [W001–W050 世界](#pg-worldops) | 50 | 区块需求、生成依赖、调色板、结构与光照预览 |
| [N001–N050 网络](#pg-networkops) | 50 | 编解码、订阅差集、NBT、注册表、配方与界面 |
| [M001–M050 机械](#pg-machineops) | 50 | 容器转移、原料求解、电路稳态、碰撞批处理、流体候选 |

三位数字表示 7.1 接口。两位数字如 M02 仍指 [7.0 已接入的优化](#pg-directions)，分开统计。计算接口不依赖 Core。旧版启动代理维持 7.0.0。各页的参考入口已核对 Paper 26.4.1 #90 类和方法名，仅用于定位相关场景。

### 安全试用四个示例

1. 备份世界、插件和配置，在测试服副本停服升级。替换 `plugins/PulseGuard-7.1.0.jar`。将 `PulseGuard-Checks-7.1.0.jar` 留在服务端根目录。只用可信的本项目文件，验证器会执行指定 JAR 中的代码。
2. 可选装 `examples/PulseGuardComputeExample.jar` 到 `plugins`。玩家管理员命令 `/pgsnapshot` 需要 `pgexample.snapshot` 权限，默认为 OP。先不启用接口，记录同一位置的原始结果。
3. 使用开服所用的 Java，在服务端根目录离线执行下列命令。验证器检查全部 200 项，通过后仅为指定编号打印启动参数。

~~~sh
java -ea -Xmx384m -jar PulseGuard-Checks-7.1.0.jar plugins/PulseGuard-7.1.0.jar M002,E017,W003,N014
~~~

4. 将打印的完整 `-Dpulseguard.compute=…` 放在启动命令的 `-jar` 前，重启后确认日志注册 4 项。固定输入后再次运行示例。M002 计算背包再放入一组物品的空间，E017 按模式找最近玩家，W003 在已加载区块中找完整邻域，N014 筛选附近玩家。示例检查同世界和可见性，不移动物品或强制加载区块。另 196 项需由其他插件显式调用。
5. 参数末尾可换成逗号分隔的大写编号或 `all`。仅选择实际要用的编号。校验值绑定主插件 JAR、Java 主版本及所选编号。任何一项变化都要重新生成。旧参数、重复编号或校验失败时新服务关闭，主插件继续运行。校验值用于防止沿用旧配置，不能代替可信签名。若加载器改写 JAR，需检查实际文件及[映射说明](https://docs.papermc.io/paper/dev/userdev/)。
6. 验证失败时不要使用旧参数。停用时移除该参数并完整重启，旧服务实例也会拒绝后续调用。`/pulse reload` 不切换计算服务。Core 的[停用方法](#pg-core)独立。

### 开发者接入

将主插件作为编译期依赖，声明 `depend: [PulseGuard]`，或像 `examples/ComputeExample.java` 一样隔离可选桥接类。不要把 PulseGuard 服务类打入自己的插件。下例仅适用于双向通行的静态图，阻挡条件改变需重建。

~~~java
ComputeEngine api = Bukkit.getServicesManager().load(ComputeEngine.class);
if (api == null || !api.available("E001")) return fallback.get();
try {
    return api.routeIslands(links);
} catch (IllegalStateException disabled) {
    return fallback.get();
}
~~~

- 在主线程读取服务与世界状态，计算时使用稳定快照。回调保持无副作用。调用方提供输出缓冲，编码完成再提交，避免失败重试造成重复发包。
- 规划模型只接受有限输入。伤害、轨迹、液体、烧炼和电路的预测不能替代真实事件、权限检查和世界更新。执行前再次核验当前状态。限制输入尺寸，禁止直接使用未经检查的玩家数据分配数组或确定搜索上限。
- 业务验证时比较物品数量、事件顺序、发包字节及 P95/P99 MSPT。还没有多人服压力测试。

### 独立计算对照

JDK 25.0.5.1，固定 384 MiB 堆。三个独立进程各预热六轮、交替测量十一轮。表中为三个进程中位数的中位数，包含分配与校验，不含世界快照采集和服务查找。原始读数在 `evidence/compute/world-*.txt`。

| 场景 | 参考 ns/次 | 计算内核 ns/次 |
|---|---|---|
| W001 · 192² 区块，4 个请求 | 101,321.9 | 107,268.8 |
| W001 · 同范围，512 个请求 | 349,903.1 | 85,396.9 |
| W012 · 16,384 条纯快照写入 | 641,516.7 | 67,400.0 |
| W029 · 96² 网格，128 个目标 | 1,612,837.5 | 186,987.5 |

**低密度的 W001 反而更慢**，固定网格扫描成本超过收益。W012 只适合中间状态不可见的计划，禁止借此合并红石事件。另有 197 项尚未逐项计时。见[构建与复测](#pg-build)与[历史实测](#pg-performance)。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/compute.md)

---

<a id="pg-entityops"></a>

## 实体、寻路与村庄 · 50

先读[计算接口与安全边界](#pg-compute)。本页各项均默认关闭，供其他插件显式调用。只传入稳定快照和符合方法约定的数据。最后一列是核对过名称的 Paper 26.4.1 #90 相关方法，供定位场景。PulseGuard 不会自动改写这些方法。

实现与参数边界见源码 `src/main/java/io/pulseguard/lab/EntityKernels.java`。对应测试为 `verify/lab/EntityCheck.java`。

各组索引 · [区块、地形与光照](#pg-worldops) · [发包、NBT 与界面](#pg-networkops) · [容器、红石与碰撞](#pg-machineops)

### E001 – E010

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| E001 | 路径连通分区 · `routeIslands` | 并查集预分双向静态图，跨区请求可立即排除。通行条件变化须重建 | `PathFinder.findPath` |
| E002 | 二值行动成本 · `actionCosts` | 零代价边推入队首、单位代价边推至队尾，替代堆搜索。只适用于非负二值代价 | `PathFinder.distance` |
| E003 | 群体共享下一跳 · `sharedNextHop` | 从多个目标沿反向边一次广搜，为全体起点给出下一跳。只处理等价边并按发现顺序破平局 | `PathNavigation.createPath` |
| E004 | 地标距离下界 · `landmarkBounds` | 由无向静态图中的地标精确距离批量给出可采纳下界。漏项忽略，地形变化即废弃 | `PathFinder.getBestH` |
| E005 | 路径位移游程 · `displacementRuns` | 按连续相等的三轴位移记录端点及原下标，可无损展开。只压缩存储，不跳过执行步骤 | `Path.getNodePos` |
| E006 | 路线最低净宽 · `routeWidths` | 最大堆从同一起点为各终点求路径瓶颈宽度，供多种体型复用。边宽由调用方验证 | `WalkNodeEvaluator.isNeighborValid` |
| E007 | 跨节点短接选择 · `shortcutPlan` | 对已验证前向边按逆序动态规划求最少跳数。短接必须保留交互点和必经动作 | `PathNavigation.followThePath` |
| E008 | 换路重叠区定位 · `routeOverlap` | 前缀失配表在线性时间内查找旧路线尾部与新路线头部的最大重叠，节点编号须包含动作状态 | `Path.sameAs` |
| E009 | 巡逻状态远期查询 · `patrolStates` | 用倍增表批量预测固定后继的远期巡逻状态。仅用于无事件的规划模型 | `Path.advance` |
| E010 | 路线自环消除 · `eraseDetours` | 栈和节点位置表在线性时间消除规划路径回环。仅限重访时状态完全相同且无途中任务的节点 | `PathNavigation.trimPath` |

#### 调用签名

~~~java
// E001
int[] routeIslands(int[][] links);
// E002
int[] actionCosts(int[][] links, int[][] cost, int source);
// E003
int[] sharedNextHop(int[][] incoming, int[] goals);
// E004
int[] landmarkBounds(int nodes, int[][] distances, int goal);
// E005
int[] displacementRuns(int[] x, int[] y, int[] z);
// E006
int[] routeWidths(int[][] links, int[][] widths, int source);
// E007
int[] shortcutPlan(int[][] forward);
// E008
int routeOverlap(int[] previous, int[] next);
// E009
int[] patrolStates(int[] successor, int[] starts, long[] steps);
// E010
int[] eraseDetours(int nodes, int[] walk);
~~~

### E011 – E020

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| E011 | 行为互斥位预留 · `reserveGoals` | 按已给优先序一次合并占用位，最多64种互斥条件。限已满足前提且不抢占的目标 | `GoalSelector.goalContainsAnyFlags` |
| E012 | 并行记忆门槛 · `matchingMemories` | 把同一记忆槽下的个体排成一字，按必有与必无掩码同时筛选64个已注册个体 | `Behavior.hasRequiredMemories` |
| E013 | 记忆存量扫描 · `liveMemories` | 起止时间各自排序，双指针累计各查询时刻有效的记忆量。有效期左闭右开 | `Brain.forgetOutdatedMemories` |
| E014 | 循环日程编译 · `dailySchedule` | 按切换时刻成段填表，重复查询直接按时间片读取。仅处理短周期且无插值的日程 | `Brain.updateActivityFromSchedule` |
| E015 | 无放回行为抽取 · `behaviorDraws` | 树状数组按票号选行为并扣除整项权重。只适用每轮独立提供剩余合法票号的无放回语义 | `ShufflingList.shuffle` |
| E016 | 多请求视线复用 · `firstVisible` | 同一观察者的多条偏好列表按需查询并保存三态结果。每批必须共享不可变视角和判定条件 | `NearestVisibleLivingEntities.findClosest` |
| E017 | 多需求最近目标 · `nearestByNeed` | 扫描候选的置位需求，每个需求保留最短距离首项。最多64种需求，距离须共享同一原点 | `NearestVisibleLivingEntities.findAll` |
| E018 | 威胁前列排名 · `topThreats` | 限长堆保留分数最高的前若干个体，同分按输入先后。适合结果量远小于候选量的整数评分 | `TargetingConditions.test` |
| E019 | 整数视野扇区 · `inSightCone` | 点积和叉积直接判定90度水平扇区，边界包含且排除同格零向量。整数分量绝对值至多十亿 | `LookControl.setLookAt` |
| E020 | 感知记忆区间合并 · `rememberSightings` | 按成功观测的连续游程伸展保留窗口，再合并相交区间。仅适合固定记忆时长的时间线 | `Sensor.rememberPositives` |

#### 调用签名

~~~java
// E011
BitSet reserveGoals(long[] flags, long occupied);
// E012
long matchingMemories(long cohort, long[] present, int[] required, int[] forbidden);
// E013
int[] liveMemories(long[] starts, long[] expiries, long[] samples);
// E014
int[] dailySchedule(int period, int[] keys, int[] activities);
// E015
int[] behaviorDraws(int[] weights, long[] tickets);
// E016
int[] firstVisible(int identities, int[][] priority, IntPredicate visible);
// E017
int[] nearestByNeed(long[] qualified, long[] distanceSquared, int needs);
// E018
int[] topThreats(int[] scores, int limit);
// E019
BitSet inSightCone(int faceX, int faceZ, int[] dx, int[] dz);
// E020
BitSet rememberSightings(BitSet positives, int ticks, int hold);
~~~

### E021 – E030

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| E021 | 无敌帧增量结算 · `immunityDeltas` | 仅记录窗口起点与峰值，单遍得出每次命中增量。限固定窗口内只补高出部分的整数伤害模拟 | `LivingEntity.hurtServer` |
| E022 | 滑动战斗峰值 · `strongestRecentHit` | 单调队列求每条事件前指定时长内的最强命中，同值保留最早项。记录须按时刻排序 | `CombatTracker.recordDamage` |
| E023 | 弹道递推快速预览 · `flightPreview` | 复合仿射变换按二进制步数预测位置，限恒定阻力和加速度的无障碍轨迹。仅作预览，存在浮点误差 | `AbstractArrow.tick` |
| E024 | 穿透命中顺序 · `piercingOrder` | 按给定碰撞次序排除已穿透编号和本轮重复项，遇阻断立即结束。上游须确定阻挡点 | `AbstractArrow.hitTargetsOrDeflectSelf` |
| E025 | 药效接替边界 · `effectFrontier` | 按时长倒序去除始终被压制的效果，得到未来最强项序列。限同类同时生效且无刷新 | `MobEffectInstance.downgradeToHiddenEffect` |
| E026 | 耐久破损批量定位 · `breakEvents` | 累计已结算的损耗并用二分查找多个装备的破损时刻，适用同损耗序列且无修复的场景 | `LivingEntity.handleEquipmentChanges` |
| E027 | 最低存活生命值 · `requiredHealth` | 从最后一次生命变化逆推所需初值，省去逐初值模拟。恢复有固定上限且变化已结算 | `LivingEntity.heal` |
| E028 | 平面拦截瞄准预览 · `aimPreview` | 解二次方程直接求最早非负相遇时间。仅限匀速无重力的可视化，不能替代实际命中判定 | `Projectile.getMovementToShoot` |
| E029 | 连击时间预算表 · `attackBudget` | 动态规划共享各生命阈值的最短累计出招时间。限固定伤害与固定耗时的独立可重复招式 | `Player.attack` |
| E030 | 投射物归属链 · `ultimateOwners` | 迭代回填重复的归属链尾，一次解析整批最终发起者。闭环返回未知，限定静态关系 | `Projectile.getEffectSource` |

#### 调用签名

~~~java
// E021
int[] immunityDeltas(long[] ticks, int[] hits, long period);
// E022
int[] strongestRecentHit(long[] ticks, int[] hits, long duration);
// E023
Motion flightPreview(double position, double velocity, double drag, double impulse, long ticks);
// E024
int[] piercingOrder(int[] contacts, BitSet previous, BitSet blockedAt, int limit);
// E025
int[] effectFrontier(int[] power, long[] ttl);
// E026
int[] breakEvents(int[] wear, int[] durability);
// E027
int requiredHealth(int[] deltas, int maxHealth);
// E028
double aimPreview(double x, double z, double vx, double vz, double speed);
// E029
long[] attackBudget(int[] damage, int[] delay, int maxHealth);
// E030
int[] ultimateOwners(int[] parent);
~~~

### E031 – E040

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| E031 | 骑乘子树区间 · `passengerRanges` | 非递归展开整片骑乘森林，每个载具的全部乘客由一段连续下标定位。循环关系拒绝处理 | `Entity.getIndirectPassengers` |
| E032 | 经验面额分解 · `orbCounts` | 按面额做整除与余数，直接计算贪心拆分的各档数量。面额须严格递减且以一结尾，不合并事件 | `ExperienceOrb.getExperienceValue` |
| E033 | 经验球候选链 · `orbCandidateLinks` | 反向索引经验值和编号余类，按原顺序链接可能匹配的邻居。仍须复查位置、存活与事件 | `ExperienceOrb.scanForMerges` |
| E034 | 刷怪势能提前判定 · `passesSpawnPotential` | 按原顺序累计非负逆距离贡献，超上限后跳过剩余开方。调用方须保证平方距离严格为正且权重非负 | `PotentialCalculator.getPotentialEnergyChange` |
| E035 | 局部刷怪容量推演 · `localSpawnPlan` | 按观察者余量单遍推演同一种类的候选，不重复扣同一玩家。仅用于至少一人有余量即可的离线规则 | `LocalMobCapCalculator.canSpawn` |
| E036 | 刷怪距离有效带 · `spawnBand` | 把玩家球形内外半径投影为扫描线区间，再做位集差。只判断整数坐标到最近观察者的距离 | `NaturalSpawner.isRightDistanceToPlayerAndSpawnPoint` |
| E037 | 呼吸耗尽时刻 · `airHorizon` | 按净变化恒定的时间段跳算，直接定位首次气量为负的时刻。仅限固定回气上限和已知变化率 | `LivingEntity.decreaseAirSupply` |
| E038 | 拾取窗口调度 · `pickupWindows` | 按解锁顺序推进到期堆，一次机会选择最早失效的可拾取项。限单次取一件的规划模型 | `ItemEntity.playerTouch` |
| E039 | 异族繁育配对 · `crossFamilyPairs` | 同族连续分组并错位配对，线性构造最大异族配对集。其他繁殖条件必须预先满足 | `Animal.canMate` |
| E040 | 最近观察者剪枝 · `closestObserver` | 按横坐标二分后向两侧扩展，横距超过已知最短距离即止。单世界整数坐标，输入按横坐标升序 | `Mob.checkDespawn` |

#### 调用签名

~~~java
// E031
MountOrder passengerRanges(int[] vehicle);
// E032
long[] orbCounts(long xp, int[] values);
// E033
int[] orbCandidateLinks(int[] values, int[] ids, int modulus);
// E034
boolean passesSpawnPotential(double[] charges, double[] squared, double cap);
// E035
BitSet localSpawnPlan(int[] room, int[][] players);
// E036
BitSet spawnBand(int size, int[] x, int[] dy, int[] dz, int minRadius, int maxRadius);
// E037
long airHorizon(int air, int maxAir, int[] rates, int[] lengths);
// E038
int[] pickupWindows(long[] unlock, long[] expires, long[] opportunities);
// E039
int[] crossFamilyPairs(int[] family);
// E040
int[] closestObserver(Point[] sorted, Point[] mobs);
~~~

### E041 – E050

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| E041 | 双成本交易查询 · `firstAffordable` | 按第一成本排序，以前缀最小值树批量匹配第二成本。输入须提前核对物品种类和组件，保持原报价次序 | `MerchantOffers.getRecipeFor` |
| E042 | 定价库存采购 · `stockPlan` | 按单价排序并批量扣除剩余额度，给定预算下得到最大件数。仅限同质商品和固定单价 | `MerchantOffer.getUses` |
| E043 | 多日声誉衰减 · `gossipAfterDays` | 先判断各项最迟保留日，再直接跳算剩余值。只处理期间未交换且日损耗固定的记录 | `GossipContainer.decay` |
| E044 | 传闻有序归并 · `mergeRumors` | 按对象和话题组成的唯一键归并两份有序记录。接收端按固定损耗后取较大值，不决定抽样 | `GossipContainer.transferFrom` |
| E045 | 可达床位分配 · `assignBeds` | 按增广路为多名村民寻找最大互异床位分配，避免枚举排列。只处理已核对的可达空床，不写占用票 | `VillagerMakeLove.takeVacantBed` |
| E046 | 集合点最大距离 · `meetingSite` | 预先记录八个方向投影极值，线性选出最坏曼哈顿距离最短的候选。未考虑地形通行性 | `Raid.moveRaidCenterToNearbyVillageSection` |
| E047 | 袭击生命总量增量维护 · `raidHealth` | 固定名单逐次替换成员血量，只累计差值。使用整数单位，离场以零表示 | `Raid.getHealthOfLivingRaiders` |
| E048 | 波次强度分段 · `wavePeak` | 二分搜索可行峰值，以贪心分段验证。仅用于不可换序且强度非负的自定义波次规划 | `Raid.spawnGroup` |
| E049 | 可用站点流式抽样 · `sampleSite` | 蓄水池抽样按记录均匀选取，无需收集全部候选。每个命中消费一次独立随机源，重复记录参与计权 | `PoiManager.getRandom` |
| E050 | 有限食物组合 · `foodTotals` | 按二进制拆分库存，用一字位集并行求可达食物点数。仅支持零至63点，不直接消耗物品 | `Villager.eatUntilFull` |

#### 调用签名

~~~java
// E041
int[] firstAffordable(int[] a, int[] b, int[] hasA, int[] hasB);
// E042
int[] stockPlan(int[] prices, int[] available, long budget);
// E043
int[] gossipAfterDays(int[] levels, int[] loss, int floor, long days);
// E044
Rumor[] mergeRumors(Rumor[] existing, Rumor[] incoming, int cost, int floor);
// E045
int[] assignBeds(int beds, int[][] choices);
// E046
int meetingSite(Point[] residents, Point[] choices);
// E047
long[] raidHealth(int[] initial, int[] member, int[] health);
// E048
long wavePeak(int[] strength, int waves);
// E049
int sampleSite(int[] candidates, IntPredicate usable, IntUnaryOperator nextInt);
// E050
long foodTotals(int[] value, int[] stock);
~~~

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/entityops.md)

---

<a id="pg-worldops"></a>

## 区块、地形与光照 · 50

先读[计算接口与安全边界](#pg-compute)。本页各项均默认关闭，供其他插件显式调用。只传入稳定快照和符合方法约定的数据。最后一列是核对过名称的 Paper 26.4.1 #90 相关方法，供定位场景。PulseGuard 不会自动改写这些方法。

实现与参数边界见源码 `src/main/java/io/pulseguard/lab/WorldKernels.java`。对应测试为 `verify/lab/WorldCheck.java`。

各组索引 · [实体、寻路与村庄](#pg-entityops) · [发包、NBT 与界面](#pg-networkops) · [容器、红石与碰撞](#pg-machineops)

### W001 – W010

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| W001 | 重叠区块请求计数 · `requestCoverage` | 矩形四角记差再按行求和，适合有界密集请求网格。 | `ChunkHolderManager.addTicketAndLoadWithRadius` |
| W002 | 区块票等级传播 · `ticketLevels` | 双向扫描求八邻域最小等级，仅适合无阻隔的快照。 | `ChunkHolderManager.performTicketUpdates` |
| W003 | 相邻区块就绪筛选 · `completeCenters` | 列缺口计数配合滑动窗口检查整圈依赖，边界外视为缺失。 | `ChunkTaskScheduler.checkNeighbour` |
| W004 | 同行区块任务分组 · `stripeLanes` | 按起点排序后复用最早结束的工作组，限同行独立任务。 | `ChunkTaskScheduler.scheduleChunkTask` |
| W005 | 移动窗口快照 · `moveWindow` | 按行搬移重叠数据，只读取新暴露部分，旧区域必须仍有效。 | `RegionizedPlayerChunkLoader.updatePlayer` |
| W006 | 最少定长区块租期 · `leaseStarts` | 按已排序的访问时刻在首个未覆盖点开启租期，求定长租期最少起点。只作规划，不改变票据。 | `ChunkHolderManager.addTicketAtLevel` |
| W007 | 依赖失效传播 · `dirtyDependents` | 位集配合单次入队，沿共享依赖和环路找全受影响项。 | `ChunkHolderManager.addChangedStatuses` |
| W008 | 生成阶段最早启动时间 · `stageStarts` | 拓扑扫描累计关键路径，限无环图和不计工作线程争用的规划估算。 | `ChunkTaskScheduler.scheduleChunkLoad` |
| W009 | 有界磁盘读取合并 · `readExtents` | 在间隙和总跨度上限内合并已排序的独立读区间，仅返回计划。 | `RegionFile.readFully` |
| W010 | 连续空闲扇区查找 · `freeSectorRun` | 按位图跳过占用区并保留两个头扇区，不修改位图或磁盘。 | `RegionBitmap.allocate` |

#### 调用签名

~~~java
// W001
int[] requestCoverage(int w, int h, Rect[] requests);
// W002
int[] ticketLevels(int w, int h, int[] initial);
// W003
BitSet completeCenters(int w, int h, boolean[] present, int radius);
// W004
int[] stripeLanes(int[] from, int[] to);
// W005
int[] moveWindow(int w, int h, int[] old, int dx, int dz, IntBinaryOperator readNew);
// W006
long[] leaseStarts(long[] accesses,long duration);
// W007
BitSet dirtyDependents(int[][] dependents, BitSet changed);
// W008
long[] stageStarts(int[][] dependents, long[] durations);
// W009
Span[] readExtents(Span[] ordered, int maxGap, int maxLength);
// W010
int freeSectorRun(BitSet used, int capacity, int length);
~~~

### W011 – W020

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| W011 | 无引用槽位压实 · `compactPalette` | 一次建立旧槽到新槽的映射，保留槽位次序，限独立调色板副本。 | `PalettedContainer.reencodeContents` |
| W012 | 快照写入去冗余 · `survivingEdits` | 从后向前标记已覆盖位置，只保留每格末次写入。不能用于有事件的世界写入。 | `PalettedContainer.setUnchecked` |
| W013 | 相同区段归并 · `sectionRepresentatives` | 先按内容哈希分组，再逐值排除哈希碰撞，返回首个代表索引。 | `SerializableChunkData.copyOf` |
| W014 | 重复地层编码 · `layerRuns` | 把相邻同值层编码为末端和取值对，适合长连续地层。 | `NoiseBasedChunkGenerator.getBaseColumn` |
| W015 | 同心层稳定排序 · `ringOrder` | 用有界半径计数分配输出位置，同层保留原请求顺序。 | `ChunkPos.getChessboardDistance` |
| W016 | 区域文件分组 · `groupRegions` | 把区块归入对应区域并以连续索引表达各批次，保留负坐标和请求顺序。 | `MoonriseRegionFileIO.loadChunkData` |
| W017 | 区域文件最优复用 · `minimumRegionOpens` | 按未来最远访问淘汰，估算冷启动定容量下最少开文件次数。仅限已知的等成本访问序列，最多 262144 项。 | `RegionFileStorage.getRegionFile` |
| W018 | 最大就绪矩形 · `largestReadyArea` | 用逐行高度和单调栈求完整可用的最大矩形，限固定快照。 | `ChunkGenerator.getWritableArea` |
| W019 | 对齐方形覆盖 · `alignedCover` | 递归归并全部选中的四个子方块，限边长为二次幂的方形选择区。 | `ChunkPos.rangeClosed` |
| W020 | 有序区块清单求交 · `commonChunks` | 两条升序区块清单双指针前进并抑制重复，不创建散列表。 | `ChunkHolderManager.getPluginChunkTickets` |

#### 调用签名

~~~java
// W011
Palette compactPalette(int[] ids, int[] slots);
// W012
int[] survivingEdits(int[] positions, int cells);
// W013
int[] sectionRepresentatives(int[][] sections);
// W014
int[] layerRuns(int[] values);
// W015
int[] ringOrder(int[] dx,int[] dz,int radius);
// W016
RegionGroups groupRegions(int[] cx,int[] cz);
// W017
int minimumRegionOpens(long[] requests,int capacity);
// W018
Rect largestReadyArea(int w,int h,boolean[] present);
// W019
Rect[] alignedCover(int side,boolean[] selected);
// W020
long[] commonChunks(long[] first, long[] second);
~~~

### W021 – W030

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| W021 | 密度格插值 · `interpolateCell` | 按层和行共享三线性插值的中间结果，适用于半开采样网格。 | `DensityFunctions.linearUpscale` |
| W022 | 密度分段定位 · `densityBands` | 二分寻找第一个严格大于样值的阈值，阈值必须非降序。 | `DensityFunctions.intervalSelect` |
| W023 | 有序样条采样 · `splineLine` | 查询点递增时单向移动样条区间游标，限结点内插值。 | `CubicSpline.sample` |
| W024 | 有效噪声层采样 · `sampleOctaves` | 逐层积累，跳过权重为零的整层。采样器须无状态且不消耗随机序列。 | `NormalNoise.buildOctaves` |
| W025 | 地基中位高度 · `foundationMedian` | 按字节筛选带符号高度的下中位数，不排序原始列。 | `NoiseBasedChunkGenerator.getBaseColumn` |
| W026 | 山脊跨度最高点 · `ridgeMaxima` | 固定宽度分块，合并块内前缀和后缀最大值，线性求各窗口的最高点。 | `NoiseChunk.findColumnMaxY` |
| W027 | 悬空地形顶面提取 · `exposedTops` | 跨字移位并组合占用位，找出整列上方为空的固体顶面，须指定上方边界。 | `ChunkAccess.findBlocks` |
| W028 | 地形平滑卷积 · `smoothHeights` | 横纵分离计算整数卷积并只在最后取整，边缘复制端点。限需要平滑的地图。 | `GaussianSampler.sample` |
| W029 | 群系距离场 · `biomeDistances` | 按列构造抛物线下包络，在线性时间求最近匹配群系的距离平方，限二维采样图。 | `BiomeSource.findBiomeHorizontal` |
| W030 | 群系缩略图提取 · `tileBiomes` | 用代次标记复用每片的计数桶，平票取最小编号。仅限整齐分块的采样图。 | `ChunkAccess.collectBiomesInPalette` |

#### 调用签名

~~~java
// W021
double[] interpolateCell(int w,int h,int depth,double[] corners);
// W022
int[] densityBands(double[] values,double[] thresholds);
// W023
double[] splineLine(double[] knots,double[] values,double[] slopes,double[] xs);
// W024
double[] sampleOctaves(int cells,double[] weights,Octave sampler);
// W025
int foundationMedian(int[] heights);
// W026
int[] ridgeMaxima(int[] heights,int width);
// W027
long[] exposedTops(long[] solid,boolean solidAbove);
// W028
int[] smoothHeights(int w,int h,int[] heights);
// W029
long[] biomeDistances(int w,int h,boolean[] matches);
// W030
int[] tileBiomes(int w,int h,int[] ids,int types,int tile);
~~~

### W031 – W040

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| W031 | 稀疏结构候选扫描 · `structureCandidates` | 每个相交布局区域只求一次确定落点，单次最多查询 262144 个区域。 | `RandomSpreadStructurePlacement.getPotentialStructureChunk` |
| W032 | 拼图连接口索引 · `connectorCandidates` | 按名称与方向反查候选，每侧最多 65536 项，总配对不超过 1048576。接合类型与旋转仍须检查。 | `JigsawBlock.canAttach` |
| W033 | 模板批量定向 · `orientTemplate` | 为整批水平坐标预合成镜像和旋转变换，仅变换坐标，不改方块状态。 | `StructureTemplate.transform` |
| W034 | 椭球按行栅格化 · `carveMask` | 由整数椭球截面直接置位行区间，半径限一至五百一十二格，不触碰世界。 | `WorldCarver.carveEllipsoid` |
| W035 | 矿脉冗余球剔除 · `visibleVeinSpheres` | 按半径递减处理整数矿脉球，先按轴排除再判严格包含，相切保留。 | `OreFeature.doPlace` |
| W036 | 房间外壳成批填充 · `roomShell` | 区分边界行与内部行按连续段填充模板数组，不代替事件驱动的放置。 | `StructurePiece.generateBox` |
| W037 | 结构影响核局部累积 · `structureInfluence` | 将有限半径的奇数方核裁剪到目标区域，逐行累积并保留中心顺序。 | `Beardifier.sampleVolume` |
| W038 | 模板对称方向去重 · `footprintSymmetries` | 用位掩码求八种旋转镜像的不同占地形状，限最大八格见方的二值平面，不判方块朝向。 | `StructureTemplate.calculateRelativePosition` |
| W039 | 模板标高可行区间 · `fittingOffsets` | 将各锚点上下限换算为统一偏移约束并求交，要求模板只作垂直平移。 | `JigsawPlacement.isStartTooCloseToWorldHeightLimits` |
| W040 | 地形接缝局部混合 · `seamLine` | 沿接缝移动左右边界，只累积半径内的逆平方权重，输入位置严格递增。 | `Blender.blendOffsetAndFactor` |

#### 调用签名

~~~java
// W031
Cell[] structureCandidates(Rect area,int spacing,CellOffset source);
// W032
int[][] connectorCandidates(int[] targets,int[] facing,int[] names,int[] incoming);
// W033
int[] orientTemplate(int[] xz, int px,int pz,int turns,boolean mirrorX);
// W034
BitSet carveMask(int w,int h,int depth,int cx,int cz,int cy,int rx,int rz,int ry);
// W035
BitSet visibleVeinSpheres(Sphere[] balls);
// W036
int[] roomShell(int w,int h,int depth,int border,int inside);
// W037
double[] structureInfluence(int w,int h,Cell[] centers,int side,double[] kernel);
// W038
int footprintSymmetries(int side,long occupied);
// W039
Optional<HeightRange> fittingOffsets(int[] localY,int[] lower,int[] upper);
// W040
double[] seamLine(int length,int[] positions,double[] heights,int radius,double fallback);
~~~

### W041 – W050

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| W041 | 地形光照地平线扫描 · `sunlightMask` | 用有理斜率投影维护每行最高遮挡线，代替逐点回溯光线，仅用于沿横轴照射的地图绘图。 | `StarLightInterface.getSkyLightValue` |
| W042 | 直射天光衰减 · `skyColumns` | 按列自顶向下计算，光照归零即跳过余下部分。仅用于不含侧向补光的快照。 | `SkyStarLightEngine.tryPropagateSkylight` |
| W043 | 紧凑亮度合成 · `brightness` | 每轮读取两格光照并合并天光扣减与方块光强，不展开整张光照图。 | `StarLightInterface.getRawBrightness` |
| W044 | 跨边接缝候选 · `lightSeams` | 只比较两侧相邻面及各自的光损耗，筛选可能增亮的位置。降光和遮挡另判。 | `StarLightEngine.checkChunkEdge` |
| W045 | 光照变化位定位 · `changedLights` | 利用连续数组差异查找跳过相同字节串，精确标出变化的半字节位置。 | `SWMRNibbleArray.updateVisible` |
| W046 | 风暴时长批量查询 · `stormExposure` | 先把重复天气时段归并为不相交区间，再以累计时长求各查询的交集时长。 | `ServerLevel.prepareWeather` |
| W047 | 降水遮挡批量判定 · `uncoveredSamples` | 按需解析每列最高遮挡位，复用同柱阈值。限六十四层静态遮挡掩码。 | `ServerLevel.tickPrecipitation` |
| W048 | 周期环境刻积分 · `periodicTicks` | 将完整周期和跨界余段分开计算，适合固定循环的环境预览，不预测随机天气。 | `ServerLevel.tickTime` |
| W049 | 积雪变化合成 · `snowHistory` | 把相同降雪与融雪历史合成为一次有界平移，限各列共享增减量的模拟图。 | `SnowAndFreezeFeature.place` |
| W050 | 世界边界路径裁剪 · `borderPaths` | 求线段参数区间并丢弃边界外部分，仅用于地图绘图，闭边界不替代移动判定。 | `WorldBorder.isWithinBounds` |

#### 调用签名

~~~java
// W041
BitSet sunlightMask(int w,int h,int[] heights,int rise,int run);
// W042
byte[] skyColumns(int columns,int depth,byte[] absorption);
// W043
byte[] brightness(byte[] blocks,byte[] sky,int dark);
// W044
BitSet lightSeams(byte[] first,byte[] second,byte[] enterFirst,byte[] enterSecond);
// W045
BitSet changedLights(byte[] before,byte[] after);
// W046
long[] stormExposure(Span[] events,Span[] queries);
// W047
BitSet uncoveredSamples(long[] opaque,int[] columns,int[] y);
// W048
long[] periodicTicks(boolean[] pattern,long[] begins,long[] lengths);
// W049
int[] snowHistory(int[] initial,int[] changes,int maximum);
// W050
Segment[] borderPaths(Segment[] paths,double minX,double minZ,double maxX,double maxZ);
~~~

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/worldops.md)

---

<a id="pg-networkops"></a>

## 发包、NBT 与界面 · 50

先读[计算接口与安全边界](#pg-compute)。本页各项均默认关闭，供其他插件显式调用。只传入稳定快照和符合方法约定的数据。最后一列是核对过名称的 Paper 26.4.1 #90 相关方法，供定位场景。PulseGuard 不会自动改写这些方法。

实现与参数边界见源码 `src/main/java/io/pulseguard/lab/NetworkKernels.java`。对应测试为 `verify/lab/NetworkCheck.java`。

各组索引 · [实体、寻路与村庄](#pg-entityops) · [区块、地形与光照](#pg-worldops) · [容器、红石与碰撞](#pg-machineops)

### N001 – N010

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| N001 | 短变长整数读取 · `readVarInt` | 一到两字节直接解码，偏移与数值合并返回，截断或超长报错 | `VarInt.read` |
| N002 | 连续帧零拷贝分段 · `scanFrames` | 只提交完整非空帧的区间，分片尾部留给下次，并校验长度上限 | `Varint21FrameDecoder.decode` |
| N003 | 文本编码容量预估 · `utf8Length` | 按代理对直接计算标准 UTF-8 所需字节，孤立代理按 JDK 问号替换处理 | `Utf8String.write` |
| N004 | 预留帧头回填 · `prependFrame` | 在调用者预留的三个字节内反向定位长度头，无需搬移已完成的包体 | `Varint21LengthFieldPrepender.encode` |
| N005 | 多段压缩输出 · `deflateSlices` | 将同一消息的多个缓冲区顺序送入专用压缩器，复用有限工作区，不跨消息合并 | `CompressionEncoder.encode` |
| N006 | 追踪订阅变更 · `watcherDelta` | 严格递增的旧新观察者编号线性归并，直接输出离开和加入项 | `ServerEntity.sendPairingData` |
| N007 | 稀疏元数据遍历 · `dirtyMetadata` | 255 个有效字段按位提取脏项，保留协议顺序，不清除原标记 | `SynchedEntityData.packDirty` |
| N008 | 光照切片分类 · `lightMasks` | 区分缺省、全零和有数据的光层，最多处理 64 层已展开快照 | `ClientboundLightUpdatePacketData.prepareSectionData` |
| N009 | 区段局部范围筛选 · `sectionWindow` | 把局部坐标扩为三个隔离字节并行比较边界，保留重复与顺序，只查插件快照，不拦截服务端更新 | `ClientboundSectionBlocksUpdatePacket.runUpdates` |
| N010 | 批量身份标识写入 · `writeUuids` | 直接按大端写入非对齐目标区间，避免逐个构造缓冲视图，长度头由调用方提供 | `FriendlyByteBuf.writeUUID` |

#### 调用签名

~~~java
// N001
long readVarInt(byte[] data, int at, int limit) throws EOFException;
// N002
int scanFrames(byte[] src, int begin, int end, int maxPayload, Slice sink);
// N003
long utf8Length(String text);
// N004
int prependFrame(byte[] output, int body, int length);
// N005
void deflateSlices(ByteBuffer[] slices, Deflater deflater, byte[] scratch, OutputStream out) throws IOException;
// N006
void watcherDelta(int[] oldIds, int[] newIds, IntConsumer removed, IntConsumer added);
// N007
int dirtyMetadata(long[] words, IntConsumer field);
// N008
LightMasks lightMasks(byte[][] layers, long requested);
// N009
int sectionWindow(short[] local, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int[] indices);
// N010
int writeUuids(UUID[] values, byte[] dst, int offset);
~~~

### N011 – N020

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| N011 | 整层半字节打包 · `packLight` | 每八个亮度值一次写入四字节，限定按原顺序展开的 4096 个合法值 | `DataLayer.getData` |
| N012 | 地图像素变更范围 · `mapDamage` | 按行查找首个差异并收缩反向搜索范围，只返回两张 128 方图的最小包围框 | `MapItemSavedData.setColorsDirty` |
| N013 | 相对移动基点 · `movementBase` | 在同一位置基点复用定点坐标，将三轴差值合入长整数，超出短整数时回退绝对移动 | `VecDeltaCodec.tryEncode` |
| N014 | 半径广播范围查找 · `nearbyReceivers` | 在同一世界按 X 排序的快照上二分定位起点，再严格验球距，权限需另行过滤 | `PlayerList.broadcast` |
| N015 | 连续写入分组 · `gatherRanges` | 按字节和向量上限规划相邻缓冲区，保持顺序、刷出边界和超大包完整 | `Connection.flushQueue` |
| N016 | 槽位版本差分 · `slotChanges` | 对不可变内容的精确版本数组跳过稳定区间，只复核变动项，不得使用可能碰撞的哈希 | `AbstractContainerMenu.broadcastChanges` |
| N017 | 按接收上下文复用广播 · `broadcastVariants` | 在单次授权广播中按完整上下文惰性构造不可变负载，严禁跨个性化上下文复用 | `ServerBossEvent.broadcast` |
| N018 | 文本遮罩连续段 · `maskRuns` | 按 UTF-16 遮罩连续段填充替代符，整个消息的阻止策略另行执行 | `FilterMask.apply` |
| N019 | 区段输出布局 · `encodeSections` | 先在上限内求各段偏移，再直接写入最终数组，写入长度不符则拒绝交付 | `ClientboundLevelChunkPacketData.calculateChunkSize` |
| N020 | 多组接收者去重 · `uniqueAudience` | 对已授权且编号稠密的接收者按首见顺序求并集，不能合并独立组事件 | `PlayerList.broadcastAll` |

#### 调用签名

~~~java
// N011
void packLight(byte[] source, byte[] payload, int offset);
// N012
Rectangle mapDamage(byte[] before, byte[] after);
// N013
MovementBase movementBase(double x, double y, double z);
// N014
void nearbyReceivers(double[] xs, double[] ys, double[] zs, double x, double y, double z, double radius, IntConsumer emit);
// N015
void gatherRanges(int[] sizes, BitSet barriers, int bytes, int vectors, Slice emit);
// N016
<T> int slotChanges(long[] previous, long[] current, IntFunction<T> oldValue, IntFunction<T> newValue, BiPredicate<T,T> equivalent, IntConsumer changed);
// N017
<T> void broadcastVariants(int[] variantByViewer, int variants, IntFunction<T> encode, BiConsumer<Integer,T> send);
// N018
String maskRuns(String text, BitSet filter);
// N019
byte[] encodeSections(int count, IntUnaryOperator size, int maxBytes, SectionWriter writer);
// N020
int uniqueAudience(int[][] groups, int[] dst, BitSet marked);
~~~

### N021 – N030

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| N021 | 标签字符串直接编码 · `writeModifiedUtf` | 先检查 65535 字节上限，再向目标数组直接写入修改版 UTF，保留零字符和代理单元 | `StringTag.write` |
| N022 | 有界跳过标签载荷 · `skipTagPayload` | 对已验证快照按宽度跳过数值列表和数组，容器深度受限，不能替代原配额检查 | `TagType.skip` |
| N023 | 整数标签局部读取 · `intArraySlice` | 验证声明长度后批量解码连续窗口，不分配整个整数数组 | `IntArrayTag.getAsIntArray` |
| N024 | 无序标量匹配 · `matchScalars` | 把多个标量条件归入待命中集合，同值可重复满足，不适用于嵌套对象 | `NbtUtils.compareNbt` |
| N025 | 直接标签路径编译 · `directTagPath` | 预编译只含键与正负下标的路径，跳过分支结果列表，复杂谓词仍需完整求值器 | `NbtPathArgument.parse` |
| N026 | 共享未改动标签分支 · `mergeTags` | 不可变无环复合标签只在受影响的分支复制，列表作为整体替换 | `CompoundTag.merge` |
| N027 | 标量列表预分类 · `collectTagList` | 先判断同型字节、整数、长整数，再一次填充目标数组，混合输入维持顺序 | `NbtOps.createList` |
| N028 | 路径键区间扫描 · `unquotedKeyEnd` | 仅为未加引号的键返回结束偏移，避免创建临时子串和游标对象 | `NbtPathArgument.readUnquotedName` |
| N029 | 注册表标签倒排 · `invertTags` | 按持有者编号数两遍构建连续标签区间，输入每组需无重复，重载后重建 | `MappedRegistry.refreshTagsInHolders` |
| N030 | 稀疏编号分页 · `registryPages` | 针对相距很远的非负编号按需分配 256 项页，单个注册表周期内使用 | `IdMapper.byId` |

#### 调用签名

~~~java
// N021
int writeModifiedUtf(String value, byte[] dst, int at) throws UTFDataFormatException;
// N022
int skipTagPayload(byte[] src, int start, int limit, int type, int depthBudget) throws IOException;
// N023
void intArraySlice(byte[] src, int lengthOffset, int first, int count, int[] dst, int out);
// N024
<T> boolean matchScalars(List<T> pattern, List<T> actual);
// N025
Function<Object,Object> directTagPath(Object... steps);
// N026
Map<String,Object> mergeTags(Map<String,Object> base, Map<String,Object> overlay);
// N027
Object collectTagList(Object[] values);
// N028
int unquotedKeyEnd(String input, int from);
// N029
TagRows invertTags(int holders, int[][] membership);
// N030
<T> IntFunction<T> registryPages(int[] ids, T[] values);
~~~

### N031 – N040

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| N031 | 组件查找扁平化 · `componentView` | 将稠密原型和唯一覆盖项编成一份只读快照，空值表示删除，适合多次访问 | `PatchedDataComponentMap.get` |
| N032 | 组件补丁稳定分区 · `patchOrder` | 用有效位数量确定删除区起点，单次填入添加与删除两组源下标，保留组内顺序 | `DataComponentPatch.split` |
| N033 | 已确认资源包筛选 · `registryPayloads` | 只省略客户端确切确认的包载荷，保留所有注册项位置，无包归属时照常编码 | `RegistrySynchronization.packRegistry` |
| N034 | 资源标识符语法扫描 · `identifierBoundary` | 单次检查路径和命名空间字符并返回冒号位置，失败时不产生子串 | `Identifier.tryBySeparator` |
| N035 | 持有者连续区间 · `holderRuns` | 把有序唯一编号压成闭区间并二分判定归属，适合连续片段较长的注册表 | `HolderSet.contains` |
| N036 | 命令图编号 · `commandOrder` | 在已授权的稠密命令图上用线性队列建立双向编号，子节点置于重定向之前 | `ClientboundCommandsPacket.enumerateNodes` |
| N037 | 命令依赖判环 · `acyclicLinks` | 用入度和可复用队列线性判环，子节点与重定向必须分开验证 | `ClientboundCommandsPacket.validateEntries` |
| N038 | 字面命令前缀范围 · `literalRange` | 在已授权、按自然序排序的字面命令表上二分查找精确前缀区间，区分大小写 | `SuggestionBox.fillUsableCommands` |
| N039 | 计分板名次增量索引 · `scoreRanks` | 在预先确定的分值域上用树状数组增量维护并列名次，分值域改变时重建 | `Scoreboard.listPlayerScores` |
| N040 | 初始队伍分组 · `teamRosters` | 从每名玩家的最终队伍一次整理初始成员批次，按首次出现分组，不合并运行中的队伍事件 | `ServerScoreboard.addPlayersToTeam` |

#### 调用签名

~~~java
// N031
<T> IntFunction<T> componentView(T[] prototype, int[] ids, T[] overrides);
// N032
int patchOrder(BitSet present, int count, int[] index);
// N033
<P,T> List<Optional<T>> registryPayloads(List<P> origins, Set<P> confirmed, IntFunction<T> encode);
// N034
int identifierBoundary(String text);
// N035
IntPredicate holderRuns(int[] ids);
// N036
int commandOrder(int[][] links, int root, int[] byNode, int[] byWire);
// N037
boolean acyclicLinks(int[][] edges, int[] degree, int[] queue);
// N038
long literalRange(String[] sorted, String prefix);
// N039
ScoreRanks scoreRanks(int[] possibleScores, int[] playerScores);
// N040
void teamRosters(int[] teamByPlayer, BiConsumer<Integer,List<Integer>> emit);
~~~

### N041 – N050

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| N041 | 配方展示保序复用 · `stableRecipeRows` | 按旧位置求最长递增子序列，复用最多的保序展示行，仅限插件界面中内容不可变且编号唯一的行 | `RecipeManager.listDisplaysForRecipe` |
| N042 | 配方书展示展开 · `recipeDisplays` | 对已按功能筛选的展示表，仅遍历已知配方位，一次读取高亮标记供所有对应展示使用 | `ServerRecipeBook.sendInitialRecipeBook` |
| N043 | 进度条件编译 · `advancementTest` | 将最多 64 个条件编成按组或、组间与的位测试，空条件组始终不满足 | `AdvancementRequirements.test` |
| N044 | 进度祖先合流 · `dirtyAncestors` | 对父节点编号较小的树，到已标记祖先即停止回溯，仍需单独判可见性 | `PlayerAdvancements.markForVisibilityUpdate` |
| N045 | 相邻样式段 · `styleRuns` | 只合并完整解析样式相同的相邻字面内容区间，样式编号包括点击和悬停事件 | `FormattedText.composite` |
| N046 | 反向码点窗口 · `suffixStart` | 从尾部只扫描需要的 Unicode 码点，返回 UTF-16 起点，不解析字素或格式码 | `StringDecomposer.iterateBackwards` |
| N047 | 翻译占位符编译 · `translation` | 预编译普通文本的顺序参数、编号参数和百分号转义，拒绝其他格式及富文本语义 | `TranslatableContents.decomposeTemplate` |
| N048 | 宏参数重复绑定 · `macroArguments` | 对纯快照的同名参数仅查询一次，再按原位置恢复参数，不解析或执行命令 | `MacroFunction.lookupValues` |
| N049 | 书页字面字符串容量检查 · `jsonLiteralFits` | 对指定转义规则的 JSON 字符串提前判超限，不序列化整页，保留完整书籍校验 | `WrittenBookContent.isPageTooLarge` |
| N050 | 有界文本树遍历 · `boundedText` | 按父先子后编号用显式栈遍历纯文本树，达到 UTF-16 上限即停止，不处理富文本样式 | `Component.getString` |

#### 调用签名

~~~java
// N041
int[] stableRecipeRows(int[] previous, int[] desired);
// N042
void recipeDisplays(int[][] byRecipe, BitSet known, BitSet highlights, DisplaySink emit);
// N043
LongPredicate advancementTest(int[][] anyOf);
// N044
BitSet dirtyAncestors(int[] parents, int[] changed);
// N045
void styleRuns(int[] resolvedStyles, Slice consume);
// N046
int suffixStart(String text, int maxCodePoints);
// N047
Function<String[],String> translation(String template);
// N048
Function<Function<String,String>,String[]> macroArguments(String[] placeholders);
// N049
boolean jsonLiteralFits(String text, int bytes);
// N050
String boundedText(String[] text, int[][] children, int root, int maxChars, int[] path, int[] cursor);
~~~

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/networkops.md)

---

<a id="pg-machineops"></a>

## 容器、红石与碰撞 · 50

先读[计算接口与安全边界](#pg-compute)。本页各项均默认关闭，供其他插件显式调用。只传入稳定快照和符合方法约定的数据。最后一列是核对过名称的 Paper 26.4.1 #90 相关方法，供定位场景。PulseGuard 不会自动改写这些方法。

实现与参数边界见源码 `src/main/java/io/pulseguard/lab/MechanicsKernels.java`。对应测试为 `verify/lab/MechanicsCheck.java`。

各组索引 · [实体、寻路与村庄](#pg-entityops) · [区块、地形与光照](#pg-worldops) · [发包、NBT 与界面](#pg-networkops)

### M001 – M010

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| M001 | 漏斗槽位配对 · `firstTransfer` | 按接收位图只访问可提取槽，64 槽内按原顺序选首对。 | `HopperBlockEntity.hopperPush` |
| M002 | 堆叠插入计划 · `planInsertion` | 先补同类栈再填空位，只计算增量。空间与组件等价关系由调用方提供。 | `AbstractContainerMenu.moveItemStackTo` |
| M003 | 批量取料 · `bulkWithdrawal` | 一次扫描扣减密集需求表，缺料丢弃整份计划。 | `Inventory.removeItem` |
| M004 | 比较器后缀重算 · `repairFullness` | 复用首次变更前的库存浮点前缀，按原顺序重算后段。 | `AbstractContainerMenu.getRedstoneSignalFromContainer` |
| M005 | 失败转移判定复用 · `feasibilityRuns` | 仅复用连续同版本的纯失败判断。版本须覆盖两端库存、朝向和规则，禁止跳过事件。 | `HopperBlockEntity.tryMoveItems` |
| M006 | 拖拽均分 · `dragShares` | 只遍历选中位，按上限截断各槽份额并输出稀疏增量。 | `AbstractContainerMenu.clicked` |
| M007 | 合成器分层选槽 · `crafterSlots` | 按堆叠量分层后与准入位图相交，批量查找首个最小栈。 | `CrafterBlockEntity.smallerStackExist` |
| M008 | 配方反向排除 · `recipeCandidates` | 缺失标签的倒排位图批量排除必不匹配项，其余仍需完整判定。 | `RecipeManager.getRecipeFor` |
| M009 | 有序合成朝向 · `shapedMatch` | 裁剪非空包围框，一次同时检查正向和镜像图案。 | `ShapedRecipe.matches` |
| M010 | 可替代材料合成上界 · `craftLimit` | 枚举最多十二个槽的子集，按联合供应量求可换料的精确批次数。 | `StackedItemContents.getBiggestCraftableStack` |

#### 调用签名

~~~java
// M001
int firstTransfer(int[] kinds, long sources, long open, long[] accept);
// M002
Insertion planInsertion(int[] ids, int[] space, int kind, int amount);
// M003
int[] bulkWithdrawal(int[] ids, int[] amounts, int[] demand);
// M004
float[] repairFullness(float[] prefixes, int start, int[] counts, int[] capacities);
// M005
boolean[] feasibilityRuns(long[] revisions, IntPredicate allowed);
// M006
int[] dragShares(long selected, int[] room, int carried);
// M007
int[] crafterSlots(long[] tiers, long[] acceptable);
// M008
long[] recipeCandidates(long[] active, long[][] needs, BitSet present);
// M009
boolean shapedMatch(int[] cells, int width, long[] pattern, int columns, boolean mirror);
// M010
int craftLimit(long[] choices, int[] counts, int cap);
~~~

### M011 – M020

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| M011 | 烧炼边界预测 · `smeltWindow` | 恒定配方下直接跳到燃料、输入或输出边界，传入有效燃烧步数，不能传原始剩余燃料刻。 | `AbstractFurnaceBlockEntity.serverTick` |
| M012 | 燃料组合 · `fuelCost` | 按二进制拆分同类燃料，用有界子集和最小化过量燃烧。 | `AbstractFurnaceBlockEntity.getBurnDuration` |
| M013 | 连续酿造 · `brewBatch` | 同起始药水仅计算一次连续转换链，材料规则在本批内固定。 | `BrewingStandBlockEntity.doBrew` |
| M014 | 切石机分组 · `stonecutOrder` | 按原料编号计数分配索引，在组内保持配方顺序。 | `RecipeManager.stonecutterRecipes` |
| M015 | 材料依赖展开 · `materialCost` | 反拓扑累加共享子配方，限定无环单产物计划并检测溢出。 | `StackedItemContents.canCraft` |
| M016 | 粉线静态场 · `dustLevels` | 用十六档桶从高到低传播固定导线图，仅求稳态。 | `RedstoneWireEvaluator.getIncomingWireSignal` |
| M017 | 有向反馈分组 · `feedbackGroups` | 非递归双向遍历找出强连通反馈组，保留单向隔离。 | `CollectingNeighborUpdater.runUpdates` |
| M018 | 脉冲包络 · `unionPulses` | 对按起点排序的高电平区间求并，避免展开到每刻。 | `RepeaterBlock.getDelay` |
| M019 | 火把熄灭窗口 · `burnoutIndex` | 双指针维护每个火把的窗口次数，按含端点刻数查首次超限。 | `RedstoneTorchBlock.isToggledTooFrequently` |
| M020 | 活塞重排 · `reorderPush` | 三段数组复制实现碰撞后的顺序变换，避免临时子列表。 | `PistonStructureResolver.reorderListAtCollision` |

#### 调用签名

~~~java
// M011
Smelt smeltWindow(int duration, int progress, int usableBurnSteps, int inputs, int room, int ticks);
// M012
int fuelCost(int[] values, int[] counts, int demand);
// M013
int[] brewBatch(int[] bottles, int[][] transforms);
// M014
int[] stonecutOrder(int[] input, int kinds);
// M015
long[] materialCost(int[] goals, int[][] components, int[][] quantities);
// M016
int[] dustLevels(int[][] out, int[] sources);
// M017
int[] feedbackGroups(int[][] forward);
// M018
long[] unionPulses(long[] starts, long[] ends);
// M019
int burnoutIndex(long[] ticks, int[] torches, long window, int threshold);
// M020
int[] reorderPush(int[] order, int pivot, int tail);
~~~

### M021 – M030

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| M021 | 黏连闭包 · `stickyClosure` | 用位前沿展开已过滤黏连图，遇阻及超出推动上限即停。 | `PistonStructureResolver.addBranchingBlocks` |
| M022 | 计划刻流归并 · `mergeTicks` | 优先队列只放每路首项，按已排序子序合并，同值保持来源顺序。 | `LevelTicks.collectTicks` |
| M023 | 整段比较器传递表 · `comparatorTable` | 从最后锁定节点开始预合成十六种输入，忽略传播时间，仅求静态传递。 | `ComparatorBlock.calculateOutputSignal` |
| M024 | 排除自身的最大电源 · `otherPower` | 一次记录最大和次大强度，线性求各位置排除本源后的最大值。 | `SignalGetter.getBestNeighborSignal` |
| M025 | 感测器采样规划 · `sensorCapacity` | 按冷却间隔用后继指针和后缀动态规划，求理想采样总量上界。 | `SculkSensorBlock.activate` |
| M026 | 信标基座批量判定 · `beaconCenters` | 按层交集和位移检查整行候选，支持一至四层完整快照。 | `BeaconBlockEntity.updateBase` |
| M027 | 绊线钩连接 · `linkedHooks` | 按钩子位寻找下一端并整段验证绊线，单行最多六十四格。 | `TripWireHookBlock.calculateState` |
| M028 | 同位置最早更新 · `earliestUpdates` | 按位置保留最早且优先级最高的计划，平局保留首项，仅供可合并请求。 | `LevelChunkTicks.schedule` |
| M029 | 铁轨循环检测 · `railCircuit` | 快慢指针识别固定轨道的环入口和长度，常量附加空间。 | `RailState.connectTo` |
| M030 | 测重板反查阈值 · `plateThresholds` | 反解整数上取整得到每级信号最小人数，适合精确整数模型。 | `WeightedPressurePlateBlock.getSignalStrength` |

#### 调用签名

~~~java
// M021
long stickyClosure(long initial, long[] attached, long blocked, int limit);
// M022
int[] mergeTicks(long[][] streams);
// M023
int[] comparatorTable(int[] sides, boolean[] subtract, int[] locked);
// M024
int[] otherPower(int[] strengths);
// M025
long sensorCapacity(long[] ticks, int[] power, int cooldown);
// M026
long[] beaconCenters(long[][] levels, int width);
// M027
long linkedHooks(long hooks, long string, int distance);
// M028
int[] earliestUpdates(long[] position, long[] due, int[] priority);
// M029
int[] railCircuit(int[] successor, int start);
// M030
int[] plateThresholds(int capacity);
~~~

### M031 – M040

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| M031 | 碰撞对粗筛 · `boxPairs` | 按最小横坐标排序扫掠，跳过已分离的半开盒对。 | `CollisionUtil.getCollisions` |
| M032 | 碰撞层网格合并 · `meshLayer` | 把实体素行的连续区间沿纵向扩成互不重叠的矩形。 | `DiscreteVoxelShape.forAllBoxes` |
| M033 | 面覆盖缺口 · `uncoveredSpan` | 双路归并有序区间求剩余宽度，不展开单元格。 | `Shapes.mergedFaceOccludes` |
| M034 | 网格中心射线 · `voxelRay` | 整数增量穿格，射线恰好碰角时不算两侧，限定二维实心格。 | `BlockGetter.traverseBlocks` |
| M035 | 通道位移裁剪 · `clipLanes` | 预筛选并排序障碍平面，多起点分别二分正向最近阻挡。 | `Shapes.collide` |
| M036 | 移动盒接触时间 · `contactTime` | 连续求交每轴时间窗，窗口为空立即退出，接触边界计入。 | `AABB.collidedAlongVector` |
| M037 | 台阶净空 · `stepHeight` | 按高度排好排斥区间，直接跳到下一个可能站立的高度。 | `Entity.collectCandidateStepUpHeights` |
| M038 | 长方体差集 · `subtractBox` | 用相交面分成最多六块非重叠结果，无需体素化。 | `Shapes.join` |
| M039 | 投影并面积 · `shadowArea` | 扫掠边界并压缩纵坐标，按实际覆盖段求水平投影并面积。 | `VoxelShape.toAabbs` |
| M040 | 落脚高度 · `landings` | 高度掩码结合最高置位批量找脚下整格表面，单列最多六十四层。 | `VoxelShape.max` |

#### 调用签名

~~~java
// M031
void boxPairs(Box[] boxes, LongConsumer pair);
// M032
List<Box> meshLayer(long[] solid);
// M033
long uncoveredSpan(int[] a, int[] b, int width);
// M034
int voxelRay(boolean[] solid, int width, int from, int to);
// M035
int[] clipLanes(int[] planes, int[] origins, int limit);
// M036
double contactTime(Box moving, Box obstacle, int dx, int dy, int dz);
// M037
int stepHeight(int[] ceilings, int[] floors, int height, int maxStep);
// M038
List<Box> subtractBox(Box a, Box cut);
// M039
long shadowArea(Box[] boxes);
// M040
int[] landings(long[] columns, int[] limits);
~~~

### M041 – M050

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| M041 | 流体落口距离 · `slopeDistance` | 从多个落口反向遍历静态通行图，共享各起点最短坡距。 | `FlowingFluid.getSlopeDistance` |
| M042 | 源块邻接筛选 · `sourcePairs` | 按位组合四向相邻源，交调用方的支撑条件，保留至少两个相邻源。 | `FlowingFluid.sourceNeighborCount` |
| M043 | 盆地溢流高度 · `spillLevels` | 从开放边缘按高度推进优先洪泛，求静态网格各点最低溢出高度。 | `FlowingFluid.getSpread` |
| M044 | 海绵平面范围 · `spongeReach` | 用带边界的整字位移按波扩展，限最多六十四格平面，只返回候选。 | `SpongeBlock.removeWaterBreadthFirstSearch` |
| M045 | 流体边缘梯度 · `flowGradients` | 无向边只算一次高度差，两端累加同一方向贡献，限定整数高度。 | `FlowingFluid.getFlow` |
| M046 | 耕地供水 · `irrigated` | 把稀疏水源扩成行内供水区间，按相邻行合并位图。输入为合并水层。 | `FarmlandBlock.randomTick` |
| M047 | 滴水石锥长度 · `dripLengths` | 从尖端跳过连续段，求每列最长有效段，单列至多六十四层。 | `PointedDripstoneBlock.findStalactiteTipAboveCauldron` |
| M048 | 附着拆除顺序 · `detachOrder` | 按子节点数迭代输出先子后父的拆除计划，检测依赖环。 | `SupportType.isSupporting` |
| M049 | 作物密度惩罚 · `crowdedCrops` | 平移同种作物行同时判对角和双轴拥挤，不引入随机数。 | `CropBlock.getGrowthSpeed` |
| M050 | 分类机流水线 · `pipelineReady` | 按物品到达事件推进各级可用时间，跳过空闲刻，限单向理想模型。 | `HopperBlockEntity.applyCooldown` |

#### 调用签名

~~~java
// M041
int[] slopeDistance(int[][] upstream, int[] drains, int max);
// M042
long[] sourcePairs(long[] sources, long[] eligible);
// M043
int[] spillLevels(int[] bed, int width);
// M044
long spongeReach(long wet, int width, int height, int origin, int depth);
// M045
long[] flowGradients(int[] surface, int width);
// M046
boolean[] irrigated(boolean[] water, int width, int r);
// M047
int[] dripLengths(long[] tips, long[] spikes);
// M048
int[] detachOrder(int[] support);
// M049
long[] crowdedCrops(long[] crop);
// M050
long[] pipelineReady(long[] arrivals, int[] periods, long[] firstOpen);
~~~

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/machineops.md)

---

<a id="pg-directions"></a>

## 7.0 新增的 51 项服务端优化

按具体消除的工作计数。原有 6.0 功能、监控、限流、开关和同一算法的其他改写位置均不计入。主插件提供 5 项，另有 46 项需要 [Core](#pg-core)。离线工具 P04 和 8 项仅适用于特定调用的底层改写另列在页尾，保留原始编号便于追溯。

| 核对过的构建 | 普通插件 | Core | 合计 | 版本差异 |
|---|---|---|---|---|
| A–D · 1.21.11 – 26.2 | 5 | 45 | 50 | 不含 W12 |
| E–H · 26.3 – 26.4.1 | 5 | 46 | 51 | 包含 W12 |

这里列举的是可用的独立机制。实际执行取决于玩法、配置、类加载和排除项。P01 需要掉落模块，P02 需要区域式预生成，P03 需要共享读取，P05 只在装饰命令中运行，P06 需要玩家视野管理。参阅[构建表](#pg-compatibility)和[测量边界](#pg-performance)。

### 实体 AI、寻路、碰撞和漏斗 · 13

[原理、启用与回退](#pg-mob7) · `mob`

| 编号 | 场景 | 具体改动 |
|---|---|---|
| M01 | 感知 | 视线缓存按需增长，降低每个生物常驻的空槽位 |
| M02 | 感知 | 全体邻居按缓存的距离键稳定归并，避免比较时重新测距 |
| M03 | 属性 | 无修饰符时直接校正基础值，略过三类空修饰符遍历 |
| M04 | 寻路 | 按需复用无状态路径比较器，避免反复构造比较链 |
| M05 | 寻路 | 回收开放堆残留的节点引用，缩短旧节点链的存活期 |
| M06 | 寻路 | 用邻格危险类型表代替重复的类型分派 |
| M07 | 寻路 | 碰撞查询函数按评估器绑定，避免每次查询创建捕获对象 |
| M08 | 碰撞 | 体素长方体按连续位段填充，减少逐格写入 |
| M09 | 碰撞 | 位集直接定位列的首尾占用，跳过空段 |
| M10 | 运动 | 向量投影保留数值中间量，减少中间向量 |
| M11 | 漏斗 | 普通容器按连续槽号检查，省去生成槽号数组 |
| M12 | 漏斗 | 在同一坐标系比较吸入口与掉落物，省去平移边界框 |
| M13 | 地面物品 | 先排除材质不同的物品，减少无效合并检查 |

### 世界、区段与结构 · 9

[原理、启用与回退](#pg-world7) · `world`

| 编号 | 场景 | 具体改动 |
|---|---|---|
| W01 | 生物群系 | 八角点共享坐标计算前缀，保留相同种子与抖动 |
| W02 | 气候 | 展开固定七轴气候距离计算，减少循环控制 |
| W05 | 区段 | 相同方块状态写回时跳过冗余计数维护 |
| W07 | 流体 | 一次扩散内用紧凑位记录落水口判断 |
| W08 | 方块属性 | 沿内部属性编号寻找下一值，减少顺序查找 |
| W09 | 结构 | 在不可变结构件列表中直接判断点是否属于任一部件 |
| W10 | 结构 | 单次遍历求结构整体边界，减少中间包围盒 |
| W11 | 模板 | 结构模板类别命中时直接返回缓存结果 |
| W12 | 高度图 | 用位掩码追踪每列尚未找到的高度类型，适用 E–H |

### 发包、NBT 与标识符 · 12

[原理、启用与回退](#pg-network7) · `network`

| 编号 | 场景 | 具体改动 |
|---|---|---|
| N03 | 发包 | 短 ASCII 文本直接写入目标缓冲区 |
| N04 | 发包 | 从枚举集合直接生成协议位掩码 |
| N05 | NBT | 复用本次遍历的键值游标，减少逐项包装 |
| N06 | NBT | 不可变标量标签批量复制，保留列表独立性 |
| N07 | NBT | 直接查找子列表或子复合标签，减少临时包装 |
| N08 | SNBT | 单次扫描判断键名是否需要引号 |
| N09 | SNBT | 带引号文本直接追加到目标构建器 |
| N10 | 缓冲区 | 全范围读取使用绝对位置，减少临时缓冲区视图 |
| N11 | 标识符 | 在实例内复用短标识符的文本表示 |
| N12 | 本地化 | 合并本地化键的嵌套拼接，减少中间字符串 |
| N13 | NBT | 混合列表直接写匿名复合标签，省去临时容器 |
| N14 | NBT | 原始数组删除元素时搬移前后两段，避开装箱 |

### 通用计算、调度、地图与数据结构 · 12

[原理、启用与回退](#pg-foundation7) · `foundation`

| 编号 | 场景 | 具体改动 |
|---|---|---|
| F01 | 立体扫描 | 递增游标按轴进位，减少逐点除法与取余 |
| F02 | 区段寻址 | 直接挪用方块长整数中对齐的坐标字段 |
| F03 | 转向 | 角度已经在目标范围时跳过浮点取余 |
| F04 | 容量计算 | 前导零计数求位宽与容量上界，省去查表和连锁移位 |
| F05 | 颜色 | 四个颜色通道同时求平均，阻断跨通道进位 |
| F06 | 格式码 | 先定位格式引导符，纯文本不创建正则匹配器 |
| F08 | 文本过滤 | 仅在遇到首个剔除字符后建缓冲，整段追加有效文本 |
| F10 | 环形队列 | 环形下标按界折返，扩容最多复制两个连续段 |
| F11 | 计划刻 | 位置索引为空时避免构造待查的计划刻对象 |
| F12 | 区块保存 | 零个或一个活动计划刻时免排序，保留待恢复记录 |
| F13 | 地图更新 | 按行复制变化像素，整宽矩形一次复制 |
| F14 | 随机抽取 | 大权重表使用累计上界二分查找，保持票号对应结果 |

### 普通插件 · 5

[原理、启用与回退](#pg-features)

| 编号 | 场景 | 具体改动 |
|---|---|---|
| P01 | 掉落合并 | 按材质筛选可接收位置，用位计数定位列表中的存活项 |
| P02 | 预生成 | 整片区域共享遍历顺序，仅为裁剪边缘存局部坐标 |
| P03 | 区块准备 | 回收已取消的等待位置，无人等待时跳过完成后的世界查询 |
| P05 | 静态装饰 | 同一批盔甲架复用重叠位置的气泡柱判断，避免重复取方块 |
| P06 | 玩家视野 | 在 UUID 索引中保留轮询节点，每次轮换无需删除和重插 |

### 不计入上述 51 项的改动

| 编号 | 用途 | 排除理由 |
|---|---|---|
| P04 | [离线区域检查](#pg-tools)按物理扇区读取文件头 | 用于停服检查，没有进入服务端主循环 |
| W03、W04 | [天光源](#pg-world7)批量填充与求最大值 | 两端 Paper 的 `ChunkAccess.initializeLightSources` 直接返回，不能据此声称加速现行光照引擎 |
| W06 | [调色板计数](#pg-world7) | 旧构建未检出调用。新构建有生物群系路径，不能当成常规区段重算 |
| N01、N02 | [视野差集与矩形](#pg-network7) | N01 未检出调用。N02 在 F–H 仅发现同名方法内部引用。不能据此推断实际玩家移动减少发包 |
| F07 | [多行文本](#pg-foundation7) | 未检出标准服务端调用 |
| F09 | [动态列表清空](#pg-foundation7) | 快速路径要求特定动态列表，常见容器是定长槽。未确认常规游戏会清空满足条件的列表 |
| F15 | [实体类型桶](#pg-foundation7) | 旧实体管理器与 Paper 实际实体索引不同，未确认常规实体增删会走这里 |

在八个构建中查找调用引用，检查同名方法、继承和接口调用。`evidence/core/*.callers.tsv` 保存可能的直接调用者数量和示例。静态引用不能证明运行时到达、参数满足快速路径或占用可观。F06 可能只在读取服务器行为准则时触发，F14 需要至少 128 项权重。应按实际负载选择验证场景。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/directions.md)

---

<a id="pg-features"></a>

## 完整功能清单

7.1 增加了[200 个可调用算法和分项启用说明](#pg-compute)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

**先认清生效条件。** 仅放入主插件时，默认运行负载采样、区块流量记录、状态展示和按需服务。主动预生成、传送、装饰修改都需要明确命令。Core 需要单独的启动参数。九项原生设置只有离线应用并重启后才会生效。无需选择整套运行方案。

### 7.0 普通插件的五项变化

完整新增项见[51 项清单](#pg-directions)。以下五项直接接入已有工作流，不增加常驻计划任务和新的配置开关。

| 编号 | 什么时候生效 | 省去的工作与限制 |
|---|---|---|
| P01 | [掉落合并](#pg-gameplay)进入预估或执行流程 | 每次事件仅记录仍有空间的接收栈。8 栈以上按材质散列分桶，命中后仍检查材质与相似性。用位计数计算删除后的索引，保留原有先后、整栈捐出与失败回滚。合并默认关闭 |
| P02 | [按区域预生成](#pg-chunks) | 共享完整 32×32 区域的 Hilbert 索引，只为边缘存局部短整数。通过累计长度恢复任意检查点，跳过整片圆外和内圈区域。细小任务可能只有边缘 |
| P03 | [共享区块读取](#pg-travel) | 等待者已完成或取消时可以复用名额。所有人都取消后，任务完成时无需再解析世界与边界。底层读取仍可供后来的调用者加入，不取消 Paper 任务 |
| P05 | [静态装饰](#pg-tools) | 同一轮命令内复用相同位置的气泡柱检查，其他状态仍逐架判断。不会跨命令保留方块状态 |
| P06 | [玩家视距](#pg-gameplay) | 轮询时移动已存在的在线节点，不再每次构造条目、移除 UUID 再写回。仍按原顺序、批量与冷却时间执行 |

另有 P04 [离线区域文件调查](#pg-tools)。先校验位置表，只在记录乱序时按物理扇区排序，顺序读每个 5 字节记录头，相邻区间就能发现重叠。1,024 条交错记录的夹具中，向前回跳从 511 次降到 0，连续起点总距离从 523,776 降到 1,023 扇区。读取字节数不变。没有测量真实磁盘延迟。

### 沿用的七个方向具体减少哪些工作

表中分组用于定位 Core 和排查兼容性。预生成由主插件直接提供。相同机制覆盖多个版本和方法时仍合在一行。

| 方向 | 优化方式 | 省去什么 | 仍由原服决定 |
|---|---|---|---|
| [实体 AI](#pg-brainpaths) | 物品感知按距离和原下标建堆，找到首个可见物品就停 | 大量候选的重复测距和剩余候选的完整排序 | 拾取资格、同距离顺序、遮挡检查和感知周期 |
| 实体 AI | Brain 活动条件单次查表 | 登记活动先判断存在再获取的重复操作 | 记忆检查与作息 |
| [寻路](#pg-brainpaths) | 路径尾插后翻转 | 每一步头插都搬移前面所有节点 | A*、目标、代价和可达性 |
| [碰撞](#pg-collision) | 射线裁剪按需计算另两轴投影 | 不可能命中时的多余计算 | 命中边界与优先面 |
| 碰撞 | 只询问是否相交时，首个命中立即返回 | 为布尔答案继续搜索最近交点 | 完整命中结果仍走对应查询 |
| 碰撞 | 形状最近点用数值累计，只为胜出者创建向量 | 多个候选点临时对象 | 形状与同距规则 |
| [漏斗](#pg-hopperwire) | 满堆和空槽混合时提前确定未满 | 尾部无关槽位读取 | 全空、全满、堆叠上限 |
| 漏斗 | 已知普通接收容器按类型省去冷却用判空 | 插入前对目标的整次多余扫描 | 插入、冷却、战利品与事件 |
| [红石](#pg-hopperwire) | 复用导电判断，按需构造上方坐标 | 重复判定和无用位置 | 信号衰减、邻居顺序 |
| 红石 | 已知四向连接时复用连接结果 | 重复解读粉线形状 | 点、十字、上下坡 |
| [区块加载](#pg-chunks) | 圆形和去内圈预生成 | 选区外的查询与加载请求 | 邻区依赖和地形生成 |
| [区块数据](#pg-networkio) | 固定位移解包连续数据 | 常用位宽的逐项循环控制 | 数据布局与尾字边界 |
| 区块数据 | 临时编号映射表 | 交错方块重复查调色板 | 首次注册顺序和对象身份 |
| [网络发包](#pg-networkio) | 变长整数按字节组写入 | 同一数值反复调用缓冲区 | 字节内容与包边界 |
| 网络发包 | 按最高位计算 VarLong 长度 | 逐组判断长度 | 原协议的符号处理 |
| 网络发包 | 定长位集等宽时直接用新数组 | 额外复制与分配 | 长度校验与补零 |

[按组关闭与验证](#pg-core) · [实际方法计时](#pg-performance) · [研究依据](#pg-research)

### 负载来自哪里

| 工作负载 | 可以直接减少的工作 | 如何启用 | 观察什么 |
|---|---|---|---|
| 红石、活塞、火、树叶、振动、矿石、流体 | 减少每轮枚举数组克隆 | Core | 分配率、更新顺序、同一机器每分钟产量 |
| 铁轨、脚手架、流体传播、邻居信号、部分结构生成 | 复用水平顺序，省去重复迭代器 | Core | 流动方向、铁轨形态和相同种子的生成结果 |
| 实体密集经过方块 | 23 个类在无人监听时省去进入事件包装与派发 | Core | 保护取消、压力板、气泡柱、传送门与漏斗 |
| 生物与经验 | 无人监听时省去寻路、自然生成、经验球合并、羊毛再生、熊猫坐下事件准备 | Core | 刷怪、经验与羊毛数量，监听器行为 |
| 村民、睡眠和装备检查 | 三处顺序短路查询省去常见列表的 Stream 管线 | Core | 铁傀儡判定、跳夜条件、附魔适用部位 |
| 频繁使用文本样式、颜色、区块票、结构边界、生成步骤和向量作键 | 消除特定对象哈希中的数组和装箱 | Core，具体类随构建变化 | 哈希结果、采样栈和临时对象 |
| 旧地图补洞 | 分区域访问、Hilbert 顺序、已加载跳过、完整状态跳过、1–8 个查询前瞻 | `pregen region` | 已跳过与实际加载数、磁盘延迟 |
| 新区开图 | 保留区域局部性，省去逐个状态探测 | `pregen fresh` | 生成速率、文件大小、P99 |
| 从中心逐步扩展 | 同心环、负载暂停、限量在途工作、手动断点保存和恢复 | `pregen start` | 连续进度与恢复点。五种任务均可暂停与停止 |
| 多人传往同一冷区块 | 合并在途读取、已加载直接返回、不开新图 | `travel` 或 `ChunkBroker.prepare` | 提交次数、合并数、等待时间、落点和权限 |
| 标记过的静态展品 | 仅冻结管理员所在区块内合格盔甲架的 tick | `decor preview / freeze / thaw` | 展品动画、重启持久性和恢复结果 |
| 插件自身 | 关闭农场时省去活动索引和 8192 个寻路槽。只开空闲寻路间隔时省去区块热表 | 按配置自动生效 | 监听清单、堆存活量 |
| 选择性事件 | 只订阅所需掉落来源。零繁殖限额不注册繁殖拦截，零自然与笼刷限额不注册生成拦截 | 按配置自动生效 | 农场密度仍保留添加与寻路观察。关闭合并统计可释放经验球监听 |

按省去的工作分类。相同算法在多个类中使用时仍算同一机制。[位置表](#pg-sites)另列精确类与方法。插件不会接管其他插件的传送，也不会用异步线程直接操作世界。

### 服务器原生功能

| 类别 | 独立选项 | 适合的情况与代价 |
|---|---|---|
| 存档 | `lz4`、`cache` | 区块压缩或区域文件反复打开。分别增加磁盘空间或句柄需求 |
| 爆炸 | `explosions` | 密集爆炸的实体查询，需复查连锁和保护区 |
| 区块发送 | `send` | 按客户端需要发送。低视距玩家获得的远处区块更少 |
| 网络 | `transport`、`threshold`、`compression` | 原生传输、提高小包阈值、降低压缩级别。受平台或带宽制约 |
| 图片地图 | `palette` | 反复找最近颜色。需要缓存内存和预热 |
| 玩家资料 | `usercache` | 把用户名缓存写入延至正常停服。异常终止可能丢失缓存更新 |
| 只读检查 | `plan`、`regions` | 预览设置，抽样区域文件头、占用、空洞与异常。不会整理或修复文件 |

全部写入操作均独立，`apply` 和 `undo` 一次指定一项。参阅[离线工具](#pg-tools)。

### 可能改变玩法的独立选项

| 项目 | 开关或入口 | 具体作用 |
|---|---|---|
| 世界距离 | `distance.view`、`distance.simulation` | 分别调整视距、模拟距离，按档位逐格处理，外部改写时让权 |
| 局部压力 | `chunks.adaptive` | 按载入、新建、存量和内存压力给已启用的调距追加降幅，支持分世界上限 |
| 玩家发送范围 | `network.enabled` | 分批识别挂机与持续高延迟。飞行、滑翔、乘载、豁免权限与冲突保护 |
| 怪物生成节奏 | `monster-pacing.enabled` | 按世界延长 MONSTER 的正数尝试间隔 |
| 区块超额保护 | `limits.natural / spawner / piston / redstone-tnt / dispenser-firework` | 分别约束自然刷怪、刷怪笼、活塞伸展、红石点燃 TNT 和发射烟花 |
| 无目标寻路 | `limits.idle-path-gap` | 按生物类型与时间抑制重复请求，可能影响移动 |
| 密集农场 | `farm.enabled` | 分区估算村民、牛猪鸡羊活动，检查重复目的地。可设繁殖、自然、刷怪笼三种限额 |
| 局部机器 | `machines.*.action` | 活塞、发射预检、音符与无实体钟声可观察或干预。红石、漏斗查找、流体只观察 |
| 同事件掉落合批 | `drops.enabled` | 生物掉落、方块破坏、浆果、玩家剪羊毛、发射器剪羊毛。只处理白名单普通物品，散布可能变化 |
| 物品与经验合并统计 | `drops.merge-stats` | 掉落模块内单独统计原版合并和取消，不主动合并经验或清理地面物品 |

新装上述干预默认关闭。子开关即使写着 true 也受所属模块约束。临时观察、快速保护、恢复条件和所有默认值见[玩法与时序](#pg-gameplay)及[完整配置](#pg-settings)。

### 随时可用的管理功能

- `status / history / doctor / incidents` 提供平均值、分位耗时、堆与 GC、历史窗口、慢峰和排查建议。
- `worlds / chunks / network / machines / farms / drops` 分别查看管理范围、压力、冲突、豁免、预算放行与实际处理量。
- `hot / inspect` 支持九类热点与单个已加载区块检查。热点需要对应来源，不能直接推断 CPU。
- `panel / watch` 提供十二个只读菜单入口与个人动作栏。`trace` 限时抓慢刻栈。`bench` 进行 A/B 取样。`report` 导出本地 HTML。
- `core / engine` 分别显示类修改计数和离线工具提示。`mode / reload / help` 用于临时暂停与恢复、重新加载和查看帮助。

[完整命令](#pg-commands)包含别名、参数、权限、控制台限制、快捷入口和旧命令迁移。[实操案例](#pg-fieldguide)按服务器症状选择测试。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/features.md)

---

<a id="pg-core"></a>

## Core 底层优化

Core 是可选的 Java 启动组件。它使用 [JVM 类转换接口](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/ClassFileTransformer.html)，只在类初次加载时处理内存中的字节码。已编译的 Paper 文件、世界存档与游戏资源不变。建议先在世界副本和原有插件组合上验证。

7.0 新增四组。要排查所有涉及同一子系统的改动，先读[清单](#pg-directions)。例如旧的物品感知在 `ai`，新的完整邻居排名在 `mob`。同时排查可用 `-Dpulseguard.core.disable=ai,mob`。旧的整数编码在 `packet`，新视野差集在 `network`。禁用其中一组不会自动禁用另一组。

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
- 开启前后对比相同装置的红石更新顺序、流体扩散、保护插件取消行为、物品与经验数量。出现 VerifyError 或链接异常时移除启动参数重启。参见[验证结果](#pg-compatibility)、[实测方法](#pg-performance)和[常见问题](#pg-faq)。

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

**适用范围**　W03 / W04 / W06 仅作条件路径展示，未计入 51 项。调用入口或触发条件的限制见[排除说明](#pg-directions)。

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

**适用范围**　N01 / N02 仅作条件路径展示，未计入 51 项。调用入口或触发条件的限制见[排除说明](#pg-directions)。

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

**适用范围**　F07 / F09 / F15 仅作条件路径展示，未计入 51 项。调用入口或触发条件的限制见[排除说明](#pg-directions)。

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
3. 找不到对应方法的热点时，不要从实验中的命中数量推算收益。发生穿墙、射线选错方块或回弹增加时，先回退并保留坐标、速度、方块朝向与复现步骤。参见[服主实操](#pg-fieldguide)。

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

开新区时先分清等待磁盘、生成地形、转换区段和发送网络包这四段时间。前两段可用[预生成与断点](#pg-chunks)或[合并读取](#pg-travel)减少重复请求。以下两组 Core 改动只针对转换和编码。启用方法见 [Core](#pg-core)，执行 `/pulse core` 核对 `chunk`、`packet` 组。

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

大端缓冲区空间充足时，写入 -1 的 VarInt 从五次写入变成两次，VarLong 从十次变成三次。这里统计 ByteBuf 方法调用。线上仍是 5 和 10 字节。这个过程不会合并网络包、改变可见实体、压缩阈值、发送顺序或刷新时机。带宽饱和时另查[原生传输、压缩与发送距离](#pg-tools)。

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

本页是发布 JAR 的逐方法审计记录。功能请看[按机制归类的清单](#pg-directions)。同一算法出现在多个方法或多个构建时仍共用一个编号。通用位置和 6.0 七组改动计入既有位置。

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

降低位压缩数组解包和调色板重编码的计算开销。参见[编解码](#pg-networkio)。插件的[区块加载调度](#pg-chunks)另行配置。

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

<a id="pg-commands"></a>

## 管理员命令、权限与面板

7.1 增加了[200 个可调用算法和分项启用说明](#pg-compute)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

在游戏聊天中输入 `/pulse` 或完整别名 `/pulseguard`。服务器控制台通常省略开头的 `/`。不带子命令时显示 `status`。下表的 `<参数>` 为必填项，`[参数]` 为可选项，实际输入去掉括号。世界名、坐标和半径都要单独占一个参数。子命令不区分大小写，世界名建议用 Tab 补全。控制台可使用下文未注明“仅玩家”的命令。

### 权限与操作边界

| 权限 | 默认授予 | 授权范围 |
| --- | --- | --- |
| `pulseguard.admin` | `op` | 允许全部管理命令及其补全，包括精确坐标、报告、加载区块、自身传送、生成地形和修改装饰实体。只授予可信管理员。 |
| `pulseguard.network.bypass` | `false` | 跳过这个玩家的发送距离调节。需要单独授予。不会授予管理权限，也不影响世界模拟距离。 |

`observe` 约束自动干预。管理员主动下达的预生成、传送和装饰修改仍能执行，排除世界也可由命令直接访问。停用插件、重载和切换模式均不会撤销已经生成的地形或持久化的装饰修改。

### 日常状态、诊断与导出

| 命令 | 行为、默认值与限制 |
| --- | --- |
| `/pulse` | 默认执行 `/pulse status`。启动或重载后需 200 个有效 tick 完成首轮负载采样。 |
| `/pulse help` | 列出主要入口。输入未知子命令也会显示帮助。Tab 补全提供常用子命令、类型和已加载世界。 |
| `/pulse status` | 显示运行模式、负载档位、平均值、P95、峰值、超过 50 ms 的 tick、拦截和漏记、世界调节用时、堆和 GC、短时保护、区块准备与预生成进度。世界调节用时只覆盖这一段工作。 |
| `/pulse worlds` | 逐个已加载世界显示玩家、区块、实体、方块实体、视距、模拟距离及接管、冲突、排除或恢复状态。用于确认谁在控制距离。 |
| `/pulse history` | 最近 10 个负载样本，按时间顺序显示。每 100 tick 更新一次，每条覆盖最近 200 tick，相邻样本有重叠。 |
| `/pulse doctor` | 按堆、GC 时间增量、区块载入与新建、孤立慢峰和持续过载给出建议。建议不会自动执行。 |
| `/pulse incidents` | 倒序显示最近 12 条异常，内存最多保留 32 条。包括负载切换、短时保护和分组慢峰。相邻慢 tick 可能合并。 |
| `/pulse report` | 排队写入 `plugins/PulseGuard/reports/pulse-<毫秒时间戳>.html`。全服同时只写一份，冷却 10 秒，结果看日志。报告含世界名、坐标和可能的调用栈，分享前先检查。 |
| `/pulse core` | 查看 Core 7.0.0 是否启动、类处理数、指纹不符、转换异常、各类优化点、启动排除组及因此保留的原类数。数字在类加载时累计，无法直接换算为运行次数或节省的毫秒。 |
| `/pulse engine` | 显示离线工具预览命令与当前服务端是否支持区块生成状态查询。此游戏指令只读，实际配置修改由独立命令完成。 |

报告先在主线程复制模块快照，再异步写入本地。曲线最多保留 360 个采样点。在 20 TPS 且连续运行时约覆盖 30 分钟。检查长尾卡顿应同时看 P95、P99、峰值和慢 tick 比例，单看均值容易漏掉短暂停顿。

Core 开关需在启动时设置。要排查寻路和碰撞问题，可在 `-jar` 之前并列使用 `-Dpulseguard.core.disable=path,collision,mob` 与 `-javaagent:PulseGuard-Core-7.0.0.jar`，重启后用 `/pulse core` 核对。`/pulse mode observe` 和 `/pulse reload` 均不会改变已加载的类。查看[十一个可排除组](#pg-config)及[安装步骤](#pg-core)。

### 查找热点与核实区块

| 命令 | 行为、默认值与限制 |
| --- | --- |
| `/pulse hot [kind]` | 列出事件次数最高的 10 个“世界、区块、种类”组合。取上一完整的 200 tick 窗，整窗为空才改用当前窗。省略种类则混排所有种类。 |
| `/pulse inspect` | 仅玩家。检查脚下区块内已加载实体的总数和前 8 类。全服共享 3 秒冷却。 |
| `/pulse inspect <world> <chunkX> <chunkZ>` | 也可由控制台执行。区块坐标为整数，绝对值最多 1875000。世界、区块、实体数据都必须已加载。不会为检查主动加载区块。 |

#### hot 的九种筛选值

`telemetry.events` 开启基础事件。表中写有单独选项的类型也可按需开启。自然生成和刷怪笼共用预生成事件监听，开启任一对应额度都可能让两类出现在表中。高频事件的出现次数不能直接代表 CPU 占用。

| 完整写法 | 采集条件 | 计数对象 |
| --- | --- | --- |
| `/pulse hot redstone` | `telemetry.redstone` = `true` | 红石事件，按事件方块计。 |
| `/pulse hot piston` | 基础事件或 `limits.piston` > 0 | 活塞伸出，按活塞位置计。 |
| `/pulse hot natural` | 基础事件或 `limits.natural` > 0 | 列入 `limits.mob-types` 的自然生成尝试，按生成点计。 |
| `/pulse hot spawner` | 基础事件或 `limits.spawner` > 0 | 所列生物的刷怪笼尝试，按笼的位置计。 |
| `/pulse hot drops` | `telemetry.drops` = `true` | 物品实体生成，单位为事件次数。 |
| `/pulse hot hopper` | `telemetry.hopper` = `true` | 漏斗查找库存，包括未导致搬运的查找。 |
| `/pulse hot tnt` | 基础事件或 `limits.redstone-tnt` > 0 | 红石导致的 TNT 引燃尝试。 |
| `/pulse hot chunks` | `telemetry.events` = `true` | 区块加载，含已有区块和新生成区块。 |
| `/pulse hot firework` | 基础事件或 `limits.dispenser-firework` > 0 | 发射器发射烟花火箭。 |

#### 区块坐标与方块坐标

`inspect`、`hot` 和 `pregen` 使用区块 X/Z。把方块坐标除以 16 后向下取整。例如方块 `(-1, 70, 160)` 在区块 `(-1, 10)`。`travel` 使用整数方块坐标。`inspect`、`travel` 与启动预生成都先按已加载世界名查找，带冒号时还可尝试命名空间键，例如 `minecraft:overworld`。

```text
/pulse hot hopper
/pulse inspect world -1 10
```

### 模块明细与只读面板

| 命令 | 行为、默认值与限制 |
| --- | --- |
| `/pulse chunks` | 显示当前派发条件和最近 200 tick 的载入、新建、卸载统计。按新建数、载入数排序，最多显示 12 个世界，含压力分、建议额外降距及高压窗计数。 |
| `/pulse network` | 显示挂机、持续高延迟、接管、调整、冲突和错误。若有冲突，先核查其他视距插件。 |
| `/pulse farms` | 显示寻路、豁免、抑制、生成与繁殖限制及预算情况。前 5 个活跃分区按区块 X/Z 和方块 Y 范围定位，密度为估值。 |
| `/pulse machines` | 逐类列出累计事件、模拟超额、实际拦截、漏记与热点。每类一个热点，取本窗和上窗合计，位置为网格原点方块 X/Y/Z，另列网格边长和冷却。 |
| `/pulse drops` | 显示检查堆数、理论可减、实际已压缩、各来源贡献、超预算和不兼容事件、物品和经验球合并及取消。减少的是掉落堆数，物品总量保持不变。 |
| `/pulse panel` | 仅玩家。打开 36 格只读菜单，悬停预览，点击后下一 tick 重新检查权限、关窗并把最新明细发到聊天栏。点击不会开启模块。 |
| `/pulse watch` | 仅玩家。切换个人动作栏，预热后每 100 tick 刷新负载档位、平均值、P95、P99 和堆百分比。再次执行或退出游戏可关闭。 |

#### 面板的十二个入口

| 槽位（从 0 起） | 菜单名称 | 等效命令 |
| --- | --- | --- |
| 10 | 负载概览 | `/pulse status` |
| 11 | 诊断建议 | `/pulse doctor` |
| 12 | 世界与视距 | `/pulse worlds` |
| 13 | 区块流量 | `/pulse chunks` |
| 14 | 发送距离 | `/pulse network` |
| 15 | 村民与农场 | `/pulse farms` |
| 16 | 物品合批 | `/pulse drops` |
| 20 | 机器与电路 | `/pulse machines` |
| 21 | 区块热点 | `/pulse hot` |
| 22 | 异常记录 | `/pulse incidents` |
| 23 | 前后对照 | `/pulse bench` |
| 24 | 主线程采样 | `/pulse trace` |

### 切换模式与重载

| 命令 | 行为、默认值与限制 |
| --- | --- |
| `/pulse mode observe` | 临时停止自动干预，尝试还原仍由插件控制的世界参数和玩家发送距离。继续统计已启用模块。不会停止手动预生成。 |
| `/pulse mode adaptive` | 临时允许已启用的模块在满足条件时执行。不会自动开启配置里关闭的模块。 |
| `/pulse reload` | 重新读取并校验 `settings.yml`，成功后恢复配置中的模式，重建监听与采样，停止慢栈采样，取消进行中的对照测试，历史重新预热。预生成任务保留，预热期暂停新派发。校验失败保留运行中的旧配置。 |
| `/pulse profile` | 旧版迁移提示，只显示 settings.yml 和重载方法。没有切换作用，不计入 25 个在用的一级命令。 |

临时模式不会写入配置，重载或重启后失效。变更运行模式会取消正在录制的对照测试。希望长期保留设置时，修改 `settings.yml` 中的 `mode` 和所需单项，再执行 `/pulse reload` 并用 `/pulse status`、`/pulse worlds` 检查。

### 慢栈采样与前后对照

| 命令 | 行为、默认值与限制 |
| --- | --- |
| `/pulse trace` | 默认执行 `trace status`。 |
| `/pulse trace start [seconds]` | 按实际时间采样，默认 60 秒，整数 10–300，只能有一个会话。后台线程约每 25 ms 检查一次，当前 tick 已达到 `diagnostics.trace-after-ms` 才抓主线程栈。 |
| `/pulse trace status` | 列出本次或上次采样信息，按频次显示最多 8 项。最多保留 256 种调用位置。一次长 tick 可出现多次，未采到不代表没有卡顿。 |
| `/pulse trace stop` | 提前结束采样并查看结果。重新采样或重载前可先用 `report` 导出。 |
| `/pulse bench` | 默认执行 `bench status`。 |
| `/pulse bench a [seconds]` | 建立 A 组。默认 120 秒，整数 10–600，目标 tick 数为秒数乘 20。完成新 A 会清除上一组 B。 |
| `/pulse bench b` | 先完成 A，再录制相同 tick 数的 B。不会自动改模式或参数。低 TPS 下实际用时可能更长。 |
| `/pulse bench status` | 显示进度、玩家均值、平均耗时、P95、P99、慢 tick 比例及 B 减 A。玩家均值差的绝对值大于 1 人与 A 组 15% 中较大者时提示。 |
| `/pulse bench cancel` | 取消当前录制，保留已有完整结果。同一时间只能录制一组。 |

#### 一次可复查的测量

固定地图、在线人数、玩家路线和机器产量。用 `/pulse mode observe` 后执行 `/pulse bench a 120`，等 `/pulse bench status` 显示 A 完成。然后只改变一项待测条件，待负载稳定后执行 `/pulse bench b`。B 完成后查看 `/pulse bench status` 和 `/pulse report`。若启用功能影响产量，把产量也记入结果。B 减 A 为负表示相应耗时或慢 tick 比例下降。至少交换顺序复测一次以检查缓存预热影响。

### 预生成任务的十一个操作

全服同时只有一个任务。五种启动命令均要求已加载世界、整数区块中心 X/Z 和 1–128 的整数区块外半径。外接正方形的所有区块都必须完整落在世界边界和游戏坐标范围内。半径 8 的正方形有 289 个目标，圆形有 197 个。预生成会写入世界存档，开始前先备份并核对磁盘空间。

| 命令 | 行为、默认值与限制 |
| --- | --- |
| `/pulse pregen start <world> <chunkX> <chunkZ> <radius>` | 从中心逐圈向外遍历正方形，适合出生点优先。支持生成状态查询时逐点查询，优先跳过已加载或确认完整的目标。 |
| `/pulse pregen region <world> <chunkX> <chunkZ> <radius>` | 按 32 × 32 区块的区域文件分组，组内走希尔伯特曲线。支持时从 2 项开始自适应前瞻，最多 8 项。适合已有地形、希望减少跨文件切换的地图。 |
| `/pulse pregen fresh <world> <chunkX> <chunkZ> <radius>` | 同样按区域遍历，但跳过生成状态查询，仍检查已加载区块。适合大多尚未生成的新地图。旧区块可能需要额外加载。 |
| `/pulse pregen circle <world> <chunkX> <chunkZ> <radius>` | 按区块中心距离选取圆盘，包含圆心和外边界。按区域遍历，状态前瞻规则与 `region` 相同。 |
| `/pulse pregen ring <world> <chunkX> <chunkZ> <outer> <inner>` | 先写外半径，再写已覆盖的内半径，要求 `0 ≤ inner < outer`。沿用圆形遍历顺序，排除内圈及其边界，内半径 0 仅排除中心区块。 |
| `/pulse pregen status` | 查看状态、遍历方式、中心、半径、环形跳过的内半径、进度、跳过数、异步请求、查询、前瞻和回退信息。进一步用 `/pulse chunks` 查暂停原因。 |
| `/pulse pregen pause` | 暂停新派发，已提交的工作仍可能完成。保留内存进度。 |
| `/pulse pregen resume` | 解除手动暂停。高负载、区块压力、堆占用或在线人数条件仍可阻止新派发。 |
| `/pulse pregen stop` | 终止任务，等待在途请求结束后才能换任务。不会删除已生成区块。需要续做时先 `save` 再 `stop`。 |
| `/pulse pregen save` | 将活动或暂停中任务的已完成进度写入 `plugins/PulseGuard/pregen.checkpoint`。仅保留最后一次手动保存，关服前主动保存。 |
| `/pulse pregen restore` | 没有活动任务或在途请求时读取检查点。按世界 UUID 检查载入状态和边界，以暂停状态恢复。核对 `status` 后再 `resume`。 |

例如在 `/pulse pregen circle world 0 0 4` 完成后，使用 `/pulse pregen ring world 0 0 8 4` 只补外侧的 148 个目标。内圈缺口不会被检查，覆盖不确定时直接运行 `/pulse pregen circle world 0 0 8`。圆形和环形均可保存并恢复。见[范围计算与存档格式](#pg-chunks)。

#### 等待、跳过与回退

`/pulse pregen region world 0 0 8` 是以区块 `(0, 0)` 为中心的示例。预热完成、处于正常档、均值不高于恢复线、P95 低于繁忙线、最近连续 40 个有效 tick 低于繁忙线、短时保护未触发且区块、堆与人数条件均通过时才会派发。世界卸载或范围超出新边界会终止任务。

生成请求串行在途，提交后有 4 tick 间隔。前瞻只并发查状态，进度按遍历顺序确认。规划阶段使用约 250 微秒软预算，每 tick 最多处理 8 个位置。状态查询失败或等到 100 tick 期限仍未完成时回退到加载检查与异步请求。已处理数包含跳过项，不能当作新生成区块数。

### 已有地形传送与装饰实体

| 命令 | 行为、默认值与限制 |
| --- | --- |
| `/pulse travel <world> <blockX> <feetY> <blockZ>` | 仅玩家，只传送自己。传入整数方块坐标，Y 是脚部高度。只申请读取已有区块。成功后站在目标方块中心，保持朝向。 |
| `/pulse decor preview` | 仅玩家。只读检查当前已加载区块内的盔甲架，列出符合条件、已持有标记、冲突与失败数。 |
| `/pulse decor freeze` | 仅玩家。对当前区块内合格且带 `pulse.static` 标签的静态盔甲架写入恢复标记，再关闭实体 tick。改动持久保存。记录世界与区块。 |
| `/pulse decor thaw` | 仅玩家。在当前区块恢复由本插件标记且 UUID 匹配的盔甲架。已恢复运行的只清标记。原标签已移除也可恢复，标记冲突则跳过。 |

#### 为什么传送会被取消

例如 `/pulse travel world -1 70 160`。X/Z 必须在 `[-29999984, 29999984)` 内，目标中心留在世界边界内，Y 必须高于世界最低高度、低于世界最高高度减 1。脚部和头部必须为空气，下方为允许的稳定整块，例如石头、泥土或橡木木板。工具不会搜索附近替代落点。

每名玩家只能挂起一次传送，全服最多 32 个待传送请求。区块准备同时最多 32 个不同读取，同一目标最多 64 个等待者，超时 200 tick。等待时请保持位置。移动、换世界、重连、死亡、权限变化或目标卸载都会中止。最终检查还要求未乘坐、未载客、未睡眠、身高不超过 2 且宽度不超过 1 方块。

落脚点下方允许的全部方块包括 `STONE`、`GRANITE`、`DIORITE`、`ANDESITE`、`GRASS_BLOCK`、`DIRT`、`COARSE_DIRT`、`PODZOL`、`COBBLESTONE`、`STONE_BRICKS`、`SMOOTH_STONE`、`DEEPSLATE`、`COBBLED_DEEPSLATE`、`END_STONE`、`NETHERRACK`、`BLACKSTONE`、`OBSIDIAN`、`BRICKS`、`BEDROCK`、`OAK_PLANKS`、`SPRUCE_PLANKS`、`BIRCH_PLANKS`、`ACACIA_PLANKS`、`JUNGLE_PLANKS`、`DARK_OAK_PLANKS`、`MANGROVE_PLANKS`、`CHERRY_PLANKS`、`BAMBOO_PLANKS`、`WARPED_PLANKS`、`CRIMSON_PLANKS`、`PALE_OAK_PLANKS`。

#### 装饰冻结前后的核对

仅给确定无需动画和逻辑更新的装饰盔甲架添加记分板标签 `pulse.static`。实体须有效、存活、持久、正在运行、为 Marker、无重力且无敌。乘坐、载客、拴绳、游泳、滑翔、移动、下落、燃烧或显示火焰、冻结、浸水、岩浆、气泡柱和药水效果都会排除。`preview` 后在原区块执行 `freeze`，移除插件前回到每个修改过的区块执行 `thaw`。复制实体造成的 UUID 冲突要单独核查。

### 服务器根目录的离线工具

以下命令在系统终端运行。用实际文件名替换 JAR 路径。`plan` 只读。操作前停服并备份，`--offline` 表示操作者已确认停服。每次 `apply` 或 `undo` 只接收一个小写选项。示例后两行分别是应用和回退，按需要执行。

```text
java -jar plugins/PulseGuard-7.1.0.jar plan
java -jar plugins/PulseGuard-7.1.0.jar regions world/region --offline
java -jar plugins/PulseGuard-7.1.0.jar apply lz4 --offline
java -jar plugins/PulseGuard-7.1.0.jar undo lz4 --offline
```

`regions <目录> --offline` 只读抽查区域元数据。使用服务器根目录内、最多 12 层且以 `region`、`entities` 或 `poi` 结尾的相对路径，不接受链接或路径跳转。最多浏览 4096 个目录项、64 个候选区域文件，单个超过 512 MiB 跳过。结果包括压缩类型、外部引用和未引用扇区。未引用扇区可供后续写入复用，不宜直接当作可释放空间。

| 选项 | 目标字段 | 允许变更 | 验证重点 |
| --- | --- | --- | --- |
| `lz4` | `region-file-compression` | `deflate → lz4` | 影响后续区域写入，先验证地图工具和磁盘空间。 |
| `explosions` | `environment.optimize-explosions` | `false → true` | 启用爆炸查询优化，测试连锁爆炸。逐世界配置可能覆盖默认值。 |
| `cache` | `misc.region-file-cache-size` | `256 → 512` | 提高区域文件缓存上限，留意句柄与内存。 |
| `send` | `chunk-loading-advanced.auto-config-send-distance` | `false → true` | 按客户端视距协商发送范围。核查其他视距管理工具。 |
| `transport` | `use-native-transport` | `false → true` | 允许支持的平台使用原生网络传输。 |
| `threshold` | `network-compression-threshold` | `256 → 512` | 减少压缩 256–511 字节的包，可能增加带宽。 |
| `compression` | `misc.compression-level` | `default → 1` | 降低网络压缩等级，比较 CPU 时间和出口流量。 |
| `palette` | `misc.use-map-color-cache` | `false → true` | 地图颜色查表，留意初始化耗时和内存。旧布局查 `bukkit.yml` 的 `settings`。 |
| `usercache` | `players.save-user-cache-on-stop-only` | `false → true` | 减少名称与 UUID 缓存写盘，异常退出可能丢失新缓存。旧布局查 `spigot.yml` 的 `settings`。 |

先看 `plan` 列出的实际文件和当前值。自定义值、目标键缺失或不唯一时不应强行套用。成功应用后保留服务器根目录的 `.pulseguard-<选项>.undo`，回退需要这份记录及匹配的当前值。记录只用于对应字段，仍要另行保存配置和世界备份。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/commands.md)

---

<a id="pg-settings"></a>

## settings.yml 全部配置项

此表对应 `plugins/PulseGuard/settings.yml` 出厂值。路径中的点代表 YAML 嵌套层级。建议在原文件上改值，保留未使用模块的键，关闭的模块也会校验。用空格缩进，布尔和数字不加引号，机器动作 `'off'` 必须是字符串。范围两端均包含，开区间和严格不等式另作标明。时间为服务器 tick 时，只有在 20 TPS 下 20 tick 才约等于一秒。

### 文件与运行状态

启动优先读现有 `settings.yml`。只有文件不存在时才会创建默认文件或从旧 `config.yml` 和可选的 `advanced.yml` 迁移，原文件保留。只有 `advanced.yml` 而缺少对应的 `config.yml` 时无法迁移。迁移后不再读旧文件。先备份配置，再执行 `/pulse reload`。校验失败时，运行中的旧配置保留，首次启动失败则插件停用。已有文件不会自动补齐全部新键。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `mode` | `adaptive` | 文本 `adaptive, observe` | 启动和重载后的模式。`adaptive` 允许已开启的模块执行，`observe` 只做自动观测和估算。临时观察可用 `/pulse mode observe`。 |
| `excluded-worlds` | `[]` | 文本列表 | 区分大小写的非空世界名，`[]` 不排除。可写 `[world_event, world_build]` 让自动干预和热点跳过活动服地图。显式管理操作仍可访问。 |

### 负载判断与恢复

预热需要 200 个有效 tick，此后每 100 tick 重算最近 200 tick 的均值和第 95 百分位值 P95。连续达标才切换，每次只走一档。以下用 R、B、C 分别代表恢复、繁忙和严重阈值，必须满足 `0 < R < B < C ≤ 1000`，单位均为毫秒。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `load.recover-ms` | `32` | 数值 `(0,1000] ms` | R。繁忙时均值 ≤ R 且 P95 < B 才向正常恢复。预生成同样要求均值 ≤ R。过低会拖延恢复。 |
| `load.busy-ms` | `41` | 数值 `(0,1000] ms` | B。正常档升档须满足 P95 ≥ B，并且均值 ≥ B 或 P95 ≥ C。调低前先测平时的 P95。 |
| `load.critical-ms` | `52` | 数值 `(0,1000] ms` | C。繁忙档升档须满足 P95 ≥ C，并且均值 ≥ C 或 P95 ≥ 1.5 × C。严重时均值 < B 且 P95 < C 可降档。结合高峰期实测设定。 |
| `load.enter-checks` | `2` | 整数 `1…60` | 连续升档次数。提高可过滤短峰，也会延后世界调节。 |
| `load.exit-checks` | `4` | 整数 `1…120` | 连续降档次数。恢复时反复跳档可提高，数值过大使降距持续更久。 |

### 世界距离与刷怪频率

有玩家的世界每 200 tick 调整一次，每项距离每轮最多移动 1 个区块。目标基于接管时的原值，叠加全局与局部降幅，再受原值和下限约束。无玩家时向原值回退。遇到外部改写会让出控制权。恢复失败时保留待重试状态，运行中每 1200 tick 重试。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `distance.view` | `false` | 布尔 `true, false` | 允许调低世界视距，减少周边区块工作。已有视距管理插件时保持关闭。 |
| `distance.simulation` | `false` | 布尔 `true, false` | 允许缩小模拟半径，可能停掉远处农场和实体活动。依赖远程机器的世界宜排除。 |
| `distance.min-view` | `6` | 整数 `2…32` | 世界视距下限，单位区块。目标还受有效模拟距离约束，不会借此抬高原始视距。先按可接受能见度设定。 |
| `distance.min-simulation` | `5` | 整数 `2…32` | 模拟距离下限，单位区块。不会抬高原始值。按玩家到农场边缘的距离留余量。 |
| `distance.busy-reduction` | `1` | 整数 `0…30` | 繁忙时相对原值减少的区块数。设 0 可仅保留局部压力或严重档降幅。 |
| `distance.critical-reduction` | `3` | 整数 `busy-reduction…30` | 严重时相对原值的总降幅，不再叠加繁忙档。至少等于繁忙降幅。先核对两个下限。 |
| `monster-pacing.enabled` | `false` | 布尔 `true, false` | 调长自然怪物生成尝试间隔，影响刷怪塔产量，保留非正原始间隔。重视原版生成率时关闭。 |
| `monster-pacing.busy-factor` | `2` | 整数 `1…20` | 繁忙档间隔倍率，1 保持原速。通常最多调至 1200 tick，不缩短已有更长间隔。 |
| `monster-pacing.critical-factor` | `3` | 整数 `busy-factor…20` | 严重档独立倍率，至少等于繁忙倍率。按每小时实际产量评估影响。 |

### 区块热点与严重过载保护

热点使用独立的 200 tick 窗。每个世界的每个区块按事件种类分别累计，所有世界共享容量。前五项 `limits` 设 0 关闭，非零时单项可自行触发计数。仅在 `adaptive` 的严重档或短时过载期，超过配额的尝试才会被取消。计数包含本窗内此前的尝试。建议先用 `/pulse hot` 查峰值，再评估是否接受机制变化。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `telemetry.events` | `false` | 布尔 `true, false` | 统计区块载入、所列生物的自然生成和刷怪笼尝试、活塞伸出、红石点燃 TNT、发射器烟花。热点排查后可关。 |
| `telemetry.max-chunks` | `8192` | 整数 `128…65536` | 单窗最多记录的世界与区块组合数。满表后新坐标漏记且放行。`/pulse status` 漏记持续增长时再增加。 |
| `telemetry.redstone` | `false` | 布尔 `true, false` | 记录红石事件供 `hot redstone` 查询。高频电路排查时再开，不改信号强度。 |
| `telemetry.drops` | `false` | 布尔 `true, false` | 记录物品实体生成供 `hot drops` 查询。查掉落来源时启用，与掉落合批开关互相独立。 |
| `telemetry.hopper` | `false` | 布尔 `true, false` | 统计漏斗查找库存的事件。查找频繁时采样也有开销，建议短期开启。 |
| `limits.natural` | `0` | 整数 `0…10000000` | 按生成点区块限制所列类型的自然生成尝试，超额可提前终止尝试。自然刷怪服先保持 0。 |
| `limits.spawner` | `0` | 整数 `0…10000000` | 按刷怪笼所在区块限制所列生物的生成尝试。多笼共享额度，按整区块产量评估。 |
| `limits.piston` | `0` | 整数 `0…10000000` | 限制活塞伸出，回缩不计。时序机器可能失步，避免同时叠加局部活塞拦截。 |
| `limits.redstone-tnt` | `0` | 整数 `0…10000000` | 仅限制红石引燃 TNT。爆破设施可能漏点火，先在副本核对。 |
| `limits.dispenser-firework` | `0` | 整数 `0…10000000` | 仅限制发射器发射烟花火箭。烟花表演区建议排除。 |
| `limits.mob-types` | `[ZOMBIE, SKELETON, SPIDER, CREEPER, CAVE_SPIDER, BLAZE]` | 文本列表 | 使用本服有效、区分大小写的 Bukkit `EntityType` 名称。每个来源下所列类型共享额度，同时影响闲置寻路。只列需要处理的类型。 |
| `limits.idle-path-gap` | `0` | 整数 `0…100` | 所列闲置生物两次放行寻路的最小 tick 间隔，0 关闭。排除有实体目标、命名、拴绳、骑乘、载客和可驯服生物。可能改变游荡。 |

### 区块压力与预生成暂停条件

每个参与世界维护 0–4 的压力分。200 tick 内任一条件触发便加 1，连续两窗平静减 1。达到 2 分建议额外减少 1 个区块，4 分减少 2 个，总降幅不超过 30。任一世界达到 2 分就会暂停派发预生成请求，和距离调节开关无关。`/pulse chunks` 可查暂停原因。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `chunks.adaptive` | `false` | 布尔 `true, false` | 允许把本地压力附加给开启的视距或模拟距离调节。只需要统计和预生成保护时关闭。 |
| `chunks.loaded-limit` | `0` | 整数 `0…5000000` | 单世界已加载区块数达到该值时增加压力，0 关闭此条件。设置略高于正常高峰，避免常驻高压。 |
| `chunks.world-limits` | `{}` | 映射 | 世界名到 0…5000000 整数的映射。覆盖对应世界的 `loaded-limit`，例如 `{world: 12000, lobby: 0}` 只对大厅关闭该条件。 |
| `chunks.loads-per-window` | `1800` | 整数 `0…1000000` | 每世界每 200 tick 载入数触发线。参与世界本窗合计达到时立即暂停派发。0 关闭。按日常传送量留余量。 |
| `chunks.new-per-window` | `240` | 整数 `0…1000000` | 每世界每 200 tick 新区块数触发线。参与世界本窗合计达到时也暂停派发。0 关闭。跑图密集时优先观察这一项。 |
| `chunks.heap-percent` | `88` | 整数 `50…100` | JVM 堆占用达到该百分比即暂停派发。若某世界本窗的载入数减卸载数大于 64，还会增加压力。按 GC 后基线预留空间。 |
| `chunks.pregen-max-players` | `0` | 整数 `0…100000` | 全服在线数超过此值才暂停派发，等于时仍可继续。0 取消人数条件。希望低峰生成可设较小正值。 |

### 按玩家调节发送距离

只改变发送给客户端的区块范围。每次检查最多降低 2 个区块，同时受世界和客户端距离约束。已知的外部玩家覆盖、排除世界、豁免权限、飞行、滑翔和乘车均跳过。玩家不再符合条件时会尝试恢复。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `network.enabled` | `false` | 布尔 `true, false` | 启用玩家轮询和发送距离调整。已有逐玩家视距插件时先保持关闭。 |
| `network.idle-seconds` | `240` | 整数 `30…86400` | Paper 判定的闲置秒数达到阈值即进入挂机分支。所有负载档位有效，优先于延迟判定。按挂机规则设置。 |
| `network.idle-send` | `4` | 整数 `2…32` | 挂机发送距离上限，单位区块。值越小，恢复活动时可能需要补发更多区块。 |
| `network.high-ping-ms` | `220` | 整数 `50…5000` | 繁忙及严重档中，延迟达到阈值加 1 分，≤ 80% 阈值减 1 分，范围 0–5。达到 3 分生效，正常档延迟检查归零。结合跨区玩家调整。 |
| `network.high-ping-send` | `7` | 整数 `2…32` | 高延迟玩家发送距离上限，单位区块。目标是减少需要发送的区块，网络往返延迟仍可能不变。 |
| `network.batch` | `12` | 整数 `1…128` | 每 5 tick 最多检查的玩家数，同一玩家至少间隔 60 tick。大型服提高前先检查每批开销。 |

### 短时过载、异常记录与采样

前 200 tick 过后，短时过载窗口独立运行。命中时暂停预生成派发，并让事件上限、农场、机器和掉落模块按严重档判断。全局世界距离、刷怪间隔和玩家高延迟判断仍使用原负载档位。`observe` 下只记录和估算自动干预。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `diagnostics.burst-ms` | `125` | 整数 `0…2000` | 单次 tick 达到此毫秒数计一次命中。0 停用短时过载判断。避免低于平日常见耗时。 |
| `diagnostics.burst-ticks` | `8` | 整数 `3…20` | 滚动 20 tick 内需要的命中数，无需连续。短峰误触时提高。 |
| `diagnostics.burst-hold` | `80` | 整数 `10…600` | 命中数回落后维持保护的 tick 数。较长时间可减少反复触发，也会延迟生成恢复。 |
| `diagnostics.spike-ms` | `120` | 整数 `50…10000` | 达到此毫秒数记录慢峰。100 tick 内集中记录同组峰值。仅用于诊断，按可感知卡顿设定。 |
| `diagnostics.trace-after-ms` | `75` | 整数 `50…2000` | 手动 `/pulse trace start` 时，主线程本 tick 运行到该毫秒数才有资格采栈。减小会增加采样机会和开销。 |
| `diagnostics.log-alerts` | `true` | 布尔 `true, false` | 全局负载档位切换时写日志。排查结束可关，仍能查看异常记录。 |

### 农场活动密度与寻路

以 16 × 16 × 16 方块为一格，村民与牲畜分组。每格用 512 位图对活跃 UUID 去重，取相邻两个 100 tick 窗的较高估值，位图冲突可能少计。静止生物不一定出现，不能用此数核对存栏量。只在 `adaptive` 且严重过载、分区达到密度阈值后干预。重复寻路需要同一成年生物请求同一目标方块且没有实体目标。交易、睡眠、求偶、受伤保护期、命名、标签、自定义持久数据等情形会受到保护。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `farm.enabled` | `false` | 布尔 `true, false` | 开启基于事件的活动估算和农场保护。先在观察模式查 `/pulse farms`。 |
| `farm.villager-density` | `16` | 整数 `2…256` | 单格村民活跃估值达到后视为高密度。按交易大厅平时活跃数调整。 |
| `farm.livestock-density` | `24` | 整数 `2…256` | 牛、猪、鸡、羊共用一个分组的密度线。混养区域按合计估值评估。 |
| `farm.villager-repeat-ticks` | `6` | 整数 `0…40` | 高密度村民的重复路径间隔，单位 tick。0 关闭。启用后核对工作站和床位访问。 |
| `farm.livestock-repeat-ticks` | `8` | 整数 `0…40` | 高密度牲畜的重复路径间隔，单位 tick。0 关闭。观察移动和喂食反应。 |
| `farm.interaction-grace` | `120` | 整数 `20…1200` | 玩家右键交互或生物受伤后豁免的 tick 数。频繁手动管理的牧场可适当延长。 |
| `farm.breeding-limit` | `0` | 整数 `0…10000` | 每格每组每 100 tick 的符合条件繁殖额度，按母体位置计。跳过有繁殖者或可识别玩家繁殖来源的事件。0 关闭，启用可能影响自动繁殖。 |
| `farm.natural-limit` | `0` | 整数 `0…10000` | 每格牲畜每 100 tick 自然生成额度。0 关闭。和 `limits.natural` 的来源、阶段与分区不同，避免重复压低数量。 |
| `farm.spawner-limit` | `0` | 整数 `0…10000` | 每格牲畜每 100 tick 刷怪笼生成额度，按生成生物位置计。0 关闭。多笼共用落点时谨慎开启。 |
| `farm.max-sections` | `2048` | 整数 `64…16384` | 单张表的分区记录上限。表满且最旧记录尚有效时，放行新位置。提高会增加内存开销。 |
| `farm.max-events-per-tick` | `1200` | 整数 `16…50000` | 每 tick 最多准入的受预算约束事件数。其余跳过，优先检查漏记和用时再调大。 |
| `farm.budget-micros` | `450` | 整数 `50…10000` | 每 tick 软预算，单位微秒。已开始的事件可超出预算，之后跳过。保持远小于整 tick 耗时。 |

### 机器局部预算

每个已启用的类别按世界和三维网格独立使用令牌桶。`side` 是网格边长，单位方块。`rate` 是每 20 tick 补回的次数，按已过去的 tick 折算。`burst` 是满桶最多可立即放行的次数。每次消耗一个令牌。相邻机器落在同格时共享额度。`machines` 和各类别下的未知键会导致校验失败。

`'off'` 关闭该类。`observe` 计算超额但放行。`critical` 仅严重时允许取消，`busy` 在繁忙和严重两档都允许取消。实际取消还要求全局 `adaptive`。红石、漏斗、流体只支持关闭或观测。查看 `/pulse machines` 时应分别检查超额次数和实际拦截次数。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.capacity` | `1024` | 整数 `64, 128, 256, 512, 1024, 2048, 4096, 8192` | 每个启用类别的独立槽位数。仅允许 2 的幂。四个候选槽均被占用时新坐标漏记并放行。漏记高时再增容。 |
| `machines.cooldown-ticks` | `20` | 整数 `1…100` | 同格 20 tick 内超额 3 次触发基础冷却。复发可按 2、4、8 倍延长，冷却结束后满 100 tick 重置倍率。时序敏感场景先用观察。 |

#### 活塞

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.piston.action` | `'off'` | 文本 `'off', observe, critical, busy` | 仅处理伸出。取消可能破坏时序，红石机械建议先测完整循环。 |
| `machines.piston.side` | `8` | 整数 `1, 2, 4, 8, 16` | 活塞网格边长。按布局选边长以隔离相邻活塞组。 |
| `machines.piston.rate` | `12` | 整数 `1…100000` | 每格每 20 tick 补充次数。按完整伸缩周期中的伸出次数校准。 |
| `machines.piston.burst` | `18` | 整数 `1…100000` | 每格满额时的突发容量。为同一时刻多活塞联动预留余量。 |

#### 发射动作

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.dispenser.action` | `'off'` | 文本 `'off', observe, critical, busy` | 在 `BlockPreDispenseEvent` 阶段处理，范围比烟花限制更广。测试物品消耗和触发顺序。 |
| `machines.dispenser.side` | `8` | 整数 `1, 2, 4, 8, 16` | 发射动作网格边长。按布局选边长以隔离相邻发射阵列。 |
| `machines.dispenser.rate` | `16` | 整数 `1…100000` | 每格每 20 tick 补充次数。按连续发射频率校准。 |
| `machines.dispenser.burst` | `24` | 整数 `1…100000` | 每格满额时的突发容量。为多台同步触发预留余量。 |

#### 音符盒

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.note.action` | `'off'` | 文本 `'off', observe, critical, busy` | 针对音符播放事件。取消会漏音，音乐电路宜只观测。 |
| `machines.note.side` | `16` | 整数 `1, 2, 4, 8, 16` | 音符盒网格边长。按布局选边长以分开不同乐段的装置。 |
| `machines.note.rate` | `48` | 整数 `1…100000` | 每格每 20 tick 补充次数。按持续节拍密度校准。 |
| `machines.note.burst` | `96` | 整数 `1…100000` | 每格满额时的突发容量。为和弦与叠音预留余量。 |

#### 钟

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.bell.action` | `'off'` | 文本 `'off', observe, critical, busy` | 只计无触发实体的敲钟。取消可能改变村庄响应，先观察。 |
| `machines.bell.side` | `1` | 整数 `1, 2, 4, 8, 16` | 钟网格边长。按布局选边长以逐钟计量。 |
| `machines.bell.rate` | `6` | 整数 `1…100000` | 每格每 20 tick 补充次数。按日常无实体敲钟次数校准。 |
| `machines.bell.burst` | `12` | 整数 `1…100000` | 每格满额时的突发容量。为多钟同响预留余量。 |

#### 红石信号

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.redstone.action` | `'off'` | 文本 `'off', observe` | 仅观测电流值变化，保留原信号。排查高频时钟时启用。 |
| `machines.redstone.side` | `1` | 整数 `1, 2, 4, 8, 16` | 红石信号网格边长。按布局选边长以定位单个信号源。 |
| `machines.redstone.rate` | `24` | 整数 `1…100000` | 每格每 20 tick 模拟补充次数。按每轮时钟跳变数校准。 |
| `machines.redstone.burst` | `32` | 整数 `1…100000` | 每格满额时的模拟突发容量。为同 tick 连续信号变化预留余量。 |

#### 漏斗

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.hopper.action` | `'off'` | 文本 `'off', observe` | 仅观测库存查找，无法据此推断成功搬运量。建议短期定位。 |
| `machines.hopper.side` | `8` | 整数 `1, 2, 4, 8, 16` | 漏斗网格边长。按布局选边长以按漏斗阵列分组。 |
| `machines.hopper.rate` | `250` | 整数 `1…100000` | 每格每 20 tick 模拟补充次数。按持续查找次数校准。 |
| `machines.hopper.burst` | `500` | 整数 `1…100000` | 每格满额时的模拟突发容量。为整排同时查找预留余量。 |

#### 流体

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.fluid.action` | `'off'` | 文本 `'off', observe` | 仅观测水或熔岩流动的起始方块。保留流动，排查时再启用。 |
| `machines.fluid.side` | `8` | 整数 `1, 2, 4, 8, 16` | 流体网格边长。按布局选边长以区分相邻水道。 |
| `machines.fluid.rate` | `140` | 整数 `1…100000` | 每格每 20 tick 模拟补充次数。按连续流动事件数校准。 |
| `machines.fluid.burst` | `280` | 整数 `1…100000` | 每格满额时的模拟突发容量。为放水时的集中更新预留余量。 |

### 同一事件内合并掉落

只考虑同一事件里至少两组未满、符合来源白名单且与默认物品一致的堆栈。只压缩相同物品，保留总件数，可能改变实体数量、散布和后续拾取节奏。没有跨事件搜索地面物品的步骤。与自定义战利品或自动拾取插件共存时，逐个来源测试掉落总量和归属。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `drops.enabled` | `false` | 布尔 `true, false` | 整个掉落模块的开关，包括合并统计。开启并使用 `observe` 可先估算，`/pulse drops` 查看结果。 |
| `drops.activate-at` | `BUSY` | 文本 `NORMAL, BUSY, CRITICAL` | 在 `adaptive` 达到或高于该档位时合批。`NORMAL` 始终允许，`CRITICAL` 适合仅在严重时介入。 |
| `drops.mob-loot` | `true` | 布尔 `true, false` | 处理白名单普通生物的死亡掉落，跳过玩家、命名和带标记或持久数据的生物。自定义掉落服可关闭。 |
| `drops.block-break` | `true` | 布尔 `true, false` | 处理白名单采矿或收获事件中仍在原方块内、尚未进入世界的普通物品。自定义矿物或自动拾取需核对。 |
| `drops.harvest` | `true` | 布尔 `true, false` | 针对玩家采摘甜浆果和发光浆果，测试手动收获物品数量。 |
| `drops.shearing` | `true` | 布尔 `true, false` | 对玩家与发射器剪羊毛产生的普通羊毛合批。按颜色核对产量和收集位置。 |
| `drops.merge-stats` | `true` | 布尔 `true, false` | 记录原版物品和经验球合并及取消情况，经验量和修补逻辑保持不变。只需合批时可关闭。 |
| `drops.max-event-stacks` | `32` | 整数 `2…64` | 单次事件的原始堆栈数上限。超出整场跳过。按常见掉落列表长度调整。 |
| `drops.max-tick-stacks` | `256` | 整数 `max-event-stacks…4096` | 所有世界每 tick 共用的堆栈检查额度，至少为单场上限。余量不足整场跳过。持续跳过时先复查主线程用时。 |

#### 掉落合批的完整白名单

以下是代码内置的匹配条件，无法通过 `limits.mob-types` 修改。每次还会检查堆栈能否完全放进前面已有的同类堆栈。例如同一次普通掉落中有三堆各 40 件且上限 64，第三堆可以分给前两堆，结果为 64 和 56。已有自定义物品、满堆和不匹配的物品保持原样。

| 检查对象 | 允许值 |
| --- | --- |
| 死亡生物 | `ZOMBIE`, `HUSK`, `DROWNED`, `SKELETON`, `STRAY`, `BOGGED`, `SPIDER`, `CAVE_SPIDER`, `CREEPER`, `SLIME`, `MAGMA_CUBE`, `BLAZE`, `ENDERMAN`, `WITCH`, `GUARDIAN`, `ZOMBIFIED_PIGLIN`, `CHICKEN`, `COW`, `PIG`, `SHEEP`, `RABBIT`, `COD`, `SALMON`, `SQUID`, `GLOW_SQUID` |
| 死亡掉落 | `ROTTEN_FLESH`, `BONE`, `ARROW`, `GUNPOWDER`, `STRING`, `SPIDER_EYE`, `SLIME_BALL`, `MAGMA_CREAM`, `BLAZE_ROD`, `ENDER_PEARL`, `REDSTONE`, `GLOWSTONE_DUST`, `GLASS_BOTTLE`, `STICK`, `SUGAR`, `GOLD_NUGGET`, `PRISMARINE_SHARD`, `PRISMARINE_CRYSTALS`, `FEATHER`, `LEATHER`, `RABBIT_HIDE`, `BEEF`, `COOKED_BEEF`, `PORKCHOP`, `COOKED_PORKCHOP`, `MUTTON`, `COOKED_MUTTON`, `CHICKEN`, `COOKED_CHICKEN`, `RABBIT`, `COOKED_RABBIT`, `COD`, `COOKED_COD`, `SALMON`, `COOKED_SALMON`, `INK_SAC`, `GLOW_INK_SAC` |
| 方块来源，另含所有以 `_ORE` 结尾的方块 | `WHEAT`, `CARROTS`, `POTATOES`, `BEETROOTS`, `NETHER_WART`, `COCOA`, `MELON`, `GLOWSTONE`, `SEA_LANTERN`, `CLAY`, `AMETHYST_CLUSTER`, `GRAVEL`, `BOOKSHELF`, `NETHER_GOLD_ORE`, `NETHER_QUARTZ_ORE`, `GILDED_BLACKSTONE` |
| 方块掉落 | `WHEAT`, `WHEAT_SEEDS`, `CARROT`, `POTATO`, `BEETROOT`, `BEETROOT_SEEDS`, `NETHER_WART`, `COCOA_BEANS`, `MELON_SLICE`, `GLOWSTONE_DUST`, `PRISMARINE_CRYSTALS`, `CLAY_BALL`, `AMETHYST_SHARD`, `FLINT`, `BOOK`, `GOLD_NUGGET`, `QUARTZ`, `REDSTONE`, `LAPIS_LAZULI`, `COAL`, `DIAMOND`, `EMERALD`, `RAW_COPPER`, `RAW_IRON`, `RAW_GOLD` |
| 手动采摘，自甜浆果丛或洞穴藤蔓 | `SWEET_BERRIES`, `GLOW_BERRIES` |
| 玩家或发射器为羊剪毛 | 材料名以 `_WOOL` 结尾 |

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/settings.md)

---

<a id="pg-tools"></a>

## 原生配置、区域文件抽样与静态装饰

PulseGuard 7.1.0 可在宿主机上预览九项原生设置、逐项应用或回退，也能只读抽样区域文件。游戏内的装饰命令只处理管理员当前区块中的盔甲架。应用原生设置、冻结和解冻都会留下持久变更，切换观察模式或移走 JAR 不会自动撤销。建议先备份配置和世界。

### 离线配置工具

#### 预览和应用

在包含 `server.properties` 和 `config` 目录的**服务端根目录**打开终端。使用服务端所属账户和相同的 Java 环境。以下命令按原始 JAR 文件名编写。游戏内 `/pulse engine` 只显示帮助和区块状态接口能力。

```sh
java -jar plugins/PulseGuard-7.1.0.jar plan
```

`plan` 只读。核对文件、设置项、当前值和建议值。如果目标已经符合或有自定义值，就保持原样。先测量当前开销，再选择一项进行对比。

下例适用于区块压缩占用较高、存储有余量且地图工具支持 LZ4 的服务器。**先正常停服并确认面板不会自动重启。** `--offline` 表示操作者已确认停服，工具不会代为停服或检测正在运行的实例。

```sh
java -jar plugins/PulseGuard-7.1.0.jar apply lz4 --offline
```

再次运行 `plan` 并检查文件差异，启动后复现相同操作，比较 CPU、磁盘占用和保存延迟。应用其他选项时替换 `lz4` 即可。每次只改一项，便于判断哪一项产生了收益。

#### 九项允许的变更

| 选项 | 文件和字段 | 唯一允许的变更 | 作用与代价 |
|---|---|---|---|
| `lz4` | `server.properties` 的 `region-file-compression` | `deflate → lz4` | 降低新写入或更新区块的压缩与解压 CPU 成本，通常需要更多磁盘空间。先确认备份和编辑工具能读取该格式 |
| `explosions` | `config/paper-world-defaults.yml` 的 `environment.optimize-explosions` | `false → true` | 复用爆炸过程中的实体查询。复制世界后验证 TNT 连锁、瞬时方块变化与保护插件。单世界配置可以覆盖默认值 |
| `cache` | `config/paper-global.yml` 的 `misc.region-file-cache-size` | `256 → 512` | 频繁跨区域访问时可减少反复开关文件，可能增加常驻内存和文件句柄。先核对系统配额 |
| `send` | `config/paper-global.yml` 的 `chunk-loading-advanced.auto-config-send-distance` | `false → true` | 客户端视距低于服务端发送距离时，减少额外区块发送。已经启用时无须操作 |
| `transport` | `server.properties` 的 `use-native-transport` | `false → true` | 在受支持的平台使用原生网络传输，主要适用于 Linux。已开启或平台不支持时不要预期额外提升 |
| `threshold` | `server.properties` 的 `network-compression-threshold` | `256 → 512` | 原本达到 256 字节但不足 512 字节的数据包不再压缩。适合这类包很多且压缩占 CPU 的服务器。流量可能增加 |
| `compression` | `config/paper-global.yml` 的 `misc.compression-level` | `default → 1` | 对达到压缩阈值的网络包使用显式低压缩级别。实际成本取决于压缩实现和原默认值。检查 CPU 与出站带宽 |
| `palette` | `config/paper-global.yml` 的 `misc.use-map-color-cache`，旧版为 `bukkit.yml` 的 `settings.use-map-color-cache` | `false → true` | 用 RGB 到地图调色板的查表结果减少重复颜色匹配。适合大量调用地图颜色匹配接口的图片插件。需要额外内存和缓存构建时间 |
| `usercache` | `config/paper-global.yml` 的 `players.save-user-cache-on-stop-only`，旧版为 `spigot.yml` 的 `settings.save-user-cache-on-stop-only` | `false → true` | 将玩家名和 UUID 缓存的常规写入推迟至正常停服，减少频繁更新时的文件写入。崩溃或强制终止可能丢失新增缓存 |

#### 按工作负载验证效果

- **发送与压缩**。`send` 减少不必要的区块发送，不调整模拟距离。`transport` 影响底层网络传输。`threshold` 决定哪些包参与压缩，`compression` 影响需要压缩的包。两项都不改区域文件。用相同的玩家数、客户端视距和飞行路线比较网络线程 CPU、每秒出站字节和延迟。代理到玩家是另一段连接，需分别观察。带宽紧张时先保留原值。
- **压缩级别的版本差异**。在核对的两个版本中，连接初始化将 `default` 对应的 `-1` 交给底层压缩实现。不同实现对默认值的处理可能不同。不要把它与 `network-compression-threshold=-1` 混淆，后者关闭网络包压缩，此时调整压缩级别无益。工具会保留自定义阈值。若级别 1 没有降低 CPU、增加了流量或导致代理异常，停服后执行 `undo compression --offline`。
- **地图颜色匹配**。调用 Paper 的颜色匹配接口时，缓存可按 24 位 RGB 直接查找最接近的地图色。查找表本身约 16 MiB，另有加载、构建和写缓存的成本。比较同一组图片第一次和后续渲染的耗时与堆占用。插件已有调色板索引或自行匹配颜色时通常用不到这项。回退不会替你清理已生成的缓存文件。
- **玩家名缓存**。`usercache` 适合 `usercache.json` 更新写入确实频繁的服。比较相同批次玩家登录、名称查询和正常停服时的文件写入次数及停服用时。异常退出后可能需要重新查询玩家资料。该设置不修改玩家存档、权限、白名单或认证规则。撤销只恢复今后的保存时机，不能找回已丢失的缓存。
- **区块读写和爆炸**。`lz4` 在新写入或更新后才逐渐影响读取成本。`cache` 缓存打开的区域文件，不会让所有相关区块常驻。分别记录重复跑图后的保存耗时、磁盘增长、句柄数和常驻内存。`explosions` 应在副本中对比同一 TNT 布局的耗时、伤害和方块结果。出现机制差异就回退。

#### 如何选择新旧配置位置

已对照 Paper 1.21.11 构建 133 与 26.4.1 构建 90 的配置实现。`palette` 和 `usercache` 在这两个版本使用不同位置。工具读取已有的 `config/paper-global.yml` 来定位字段。发现新字段时优先选用全局配置，若已出现新版顶层 `players` 节而目标键缺失，就拒绝修改。旧结构才查找对应的 Bukkit 或 Spigot 文件。注释里提到同名键也可能导致保守跳过。不要在多个文件中补写同一字段。

这两项的回退记录绑定当时的文件和配置节。若计划恢复旧值，请在升级或迁移配置前回退。迁移后若原有记录与新位置不符，工具会拒绝操作。请用备份对照实际生效的配置，不要改写回退记录来绕过检查。

#### 回退和故障处理

需要恢复原值时，重新停服，在相同服务器根目录使用对应选项。

```sh
java -jar plugins/PulseGuard-7.1.0.jar undo lz4 --offline
```

- 每次应用会在根目录创建 `.pulseguard-选项名.undo`，保存字段标识、前后值和原文件摘要。回退时检查该项记录格式和当前字段，保留其他字段的后续编辑。记录不能恢复整个文件，也无法识别同一字段先被改动又被改回的情况。不要跨服务器复制记录。
- **撤销 LZ4 只影响之后的写入。** 更改配置或恢复旧值都不会自动重压整张地图。旧格式和新格式的区块可能同时存在。
- 工具只接受预定位置上不超过 2 MiB 的普通 UTF-8 文件和唯一的已有字段。使用标准两空格 YAML 缩进或普通单行属性。缺失键、重复键、链接文件、复杂语法、自定义值或已存在的回退记录可能使操作被拒绝。不要为了通过检查删除自定义配置。
- 工具先写入同目录临时文件，校验内容并复核原文件是否改变，再原子替换。文件系统不支持原子移动或权限不匹配时应保留原始备份并检查错误。替换后复核文件权限、扩展属性和实际生效值。

### 只读区域文件抽样

**P04 文件头访问顺序**　复用位置表，按物理扇区检查记录头和重叠区间。用 1,000 份合成位置表与旧算法对照，包括重叠、越界和外置标记。只改善离线检查，不计入服务端优化数量。

在停服后的服务端根目录运行。选择一个真实存在的目录，不同世界与版本的存档结构可能不同。下列路径是两种示例，含空格的路径加引号。

```sh
java -jar plugins/PulseGuard-7.1.0.jar regions world/region --offline
java -jar plugins/PulseGuard-7.1.0.jar regions "world/dimensions/minecraft/overworld/region" --offline
```

- **范围**。接受根目录内最多 12 层、以 `region`、`entities` 或 `poi` 结尾的相对目录，分别对应地形、实体和兴趣点。禁止绝对路径、`.`、`..` 和链接路径。按文件系统枚举顺序检查最多 4096 个目录项、64 个形如 `r.-1.2.mca` 的候选文件。单文件上限 512 MiB。跳过的候选也占名额。不递归，也不自动切换世界。
- **读取方式**。读取每个文件的 4096 字节位置表，按位置查阅每条记录开头的 5 个字节。每个区域最多 1024 条记录。只统计头部，不解压 NBT、不加载区块、不读取外置 `.mcc` 内容、不写文件。偏移越界、扇区重叠、长度矛盾或读取期间检测到变化时，整份文件排除。文件过大、链接、非普通文件及读取异常也会跳过。
- **读懂输出**。记录总数含外部引用。内部记录分为 GZip、Deflate、原始、LZ4、自定义或未知。内部负载字节不含长度、编码标记、填充和外部文件。有效区域文件字节包含文件头和填充。未引用扇区数乘以 4096 是样本内未被位置表使用的字节数，后续保存可能复用，不代表可以直接回收的容量。
- **实际决策**。同一目录存在 Deflate 与 LZ4 通常可由分批改写解释。若 Deflate 仍多且采样分析显示压缩 CPU 较高，再考虑单独对照测试 `lz4`。若文件打开和关闭才是热点，结合句柄余量测试 `cache`。样本不能推算全图收益。遇到异常先检查停服状态、目录和备份。本命令不验证 NBT 完整性，也不修复或整理存档。

### 静态装饰

**P05 同格检测复用**　预览和冻结时，只在本次同步命令内用 32 个槽记录当前世界、当前区块中精确方块坐标的气泡柱结果。冲突或跨界重新读取，遇到异常后退回逐架查询。解冻不建表。128 个模拟盔甲架交错占用 4 个位置时，气泡柱检查从 128 次降为 4 次。64 架仍符合资格。没有减少其他实体状态检查，离散布置的命中率可能很低。

#### 选择并预览

只选择自己维护、长期静止、不参与动画或玩法的展示盔甲架。由拥有 `pulseguard.admin` 权限的玩家到现场执行。原版 `/tag` 另需相应权限。先记录世界和区块坐标，将下面的占位符替换为核对过的单个实体 UUID。

```text
/tag <UUID> add pulse.static
/pulse decor preview
```

预览检查所在的一个已加载且实体就绪的区块，显示符合条件数、已持有标记数、冲突和失败数，不改实体。`pulse.static` 区分大小写。合格盔甲架必须有效、存活、可持久化、正在 tick，具有 marker 和无敌属性、关闭重力，且完全静止。

骑乘、载客、被牵引、下落、游泳、滑翔、着火或有视觉火焰、冰冻计时、水中、熔岩中、气泡柱内或带药水效果的盔甲架会被跳过。不要为通过检查临时改造载具、NPC、机关或其他插件管理的模型。

#### 冻结和解冻

确认数量后执行 `/pulse decor freeze`。该命令会再次检查当前区块内**所有符合条件**的盔甲架。插件把每个实体自己的 UUID 写入持久键 `pulseguard:decor_tick_v1`，然后调用 Paper 的 `setCanTick(false)`。这可以省去大部分常规 tick，装备更新和死亡处理仍可能发生，客户端也仍会渲染实体。

**卸载插件或改变装饰用途前，到每个处理过的区块执行解冻并检查结果。**

```text
/pulse decor thaw
/pulse decor preview
```

恢复只认本插件保存且 UUID 匹配的标记。即使原标签已移除或实体属性改变，仍可解冻。如果实体被移动，前往其新位置。确认插件持有数、冲突数和失败数均为零，然后按需用 `/tag <UUID> remove pulse.static` 移除标签。

第三方停用且无本插件归属标记的实体不会被接管。若 UUID 不一致、归属键类型错误或其他插件也在控制 tick，请先核对备份和第三方设置。解冻将 tick 显式设为 `true`，公开接口没有清除该覆盖并重新继承世界默认值的操作。

### 参考资料

- [Mojang 的区域文件压缩说明](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-20-5)解释 LZ4 的存储代价和已有区块的处理。
- Paper 的[服务器属性](https://docs.papermc.io/paper/reference/server-properties/)、[全局配置](https://docs.papermc.io/paper/reference/global-configuration/)和[世界配置](https://docs.papermc.io/paper/reference/world-configuration/)列出对应字段。以实际安装版本的配置为准。
- [Bukkit 配置](https://docs.papermc.io/paper/reference/bukkit-configuration/)和 [Spigot 配置](https://docs.papermc.io/paper/reference/spigot-configuration/)解释旧版地图颜色、玩家名缓存字段。[Paper 全局配置源码](https://github.com/PaperMC/Paper/blob/main/paper-server/src/main/java/io/papermc/paper/configuration/GlobalConfiguration.java)可以核对新版本字段，主分支会变化。
- [区域文件格式说明](https://minecraft.wiki/w/Region_file_format)介绍位置表、扇区和外部引用。
- [Paper ArmorStand 接口](https://jd.papermc.io/paper/1.21.11/org/bukkit/entity/ArmorStand.html)提供 `canTick` 与 `setCanTick`。

[返回首页](#pg-home) · [插件配置](#pg-config) · [核心优化](#pg-core)

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/tools.md)

---

<a id="pg-chunks"></a>

## 区块预生成

想在开放新区域前补齐地形，先备份世界，再选择一个小范围试跑。PulseGuard 只在管理员启动任务后工作，玩家平时跑图不会自动触发预生成。需要去已有地点时，可以直接使用[区块准备与传送](#pg-travel)。

区域任务将完整区域的遍历顺序共享给所有任务。以中心 (0,0)、半径 128 的方形任务为例，66,049 个目标中有 64 个完整区域，只有边界的 513 个目标需要各自保存一个短整数。还需小型目录和共享顺序表。这项 P02 改动降低索引构造和常驻内存，不改变遍历次序、断点格式或生成范围。

### 启动前先核对坐标

命令要求 `pulseguard.admin` 权限。示例在已加载的 `world` 中，以区块 (0, 0) 为中心，先检查接口，再启动半径 8 的任务。

```text
/pulse engine
/pulse pregen region world 0 0 8
/pulse pregen status
```

**使用区块坐标。** 方块 X 和 Z 分别除以 16 后向下取整。例如方块 (-310, 509) 属于区块 (-20, 31)。外半径必须是 1–128 的整数。所有形状都要求外接正方形的完整区块落在世界边界和游戏坐标上限内。

| 外半径（区块） | 正方形目标 | 圆形目标 | 环形目标（内半径为外半径的一半） |
|---|---|---|---|
| 8 | 289 | 197 | 148 |
| 32 | 4,225 | 3,209 | 2,412 |
| 128 | 66,049 | 51,433 | 38,580 |

正方形总数为 `(2 × 外半径 + 1)²`。表中只计算插件主动处理的目标。生成器可能一并生成附近的依赖地形。预留磁盘空间，在世界副本上核对第三方地形生成器的行为。停止任务不会回滚已经写入的区块。

### 选择遍历方式

同一时间只运行一项任务。以下命令任选其一。普通插件即可使用五种方式，启动参数 `-Dpulseguard.core.disable=chunk` 仅控制 [Core](#pg-core) 的区块改动。

| 命令 | 适用场景 | 遍历与检查 |
|---|---|---|
| `/pulse pregen region world 0 0 8` | 旧图补缺、边界外扩 | 按区域遍历。支持异步状态查询时自动调整前瞻数量 |
| `/pulse pregen fresh world 0 0 8` | 接近空白的新地图 | 同样按区域遍历，跳过额外的生成状态查询 |
| `/pulse pregen start world 0 0 8` | 希望从中心向外推进或延续旧任务 | 方形同心环，每次最多一个状态查询在途 |
| `/pulse pregen circle world 0 0 8` | 圆形活动区或需要检查内圈缺口 | 只处理半径内的圆盘，沿用 `region` 的状态查询 |
| `/pulse pregen ring world 0 0 8 4` | 已有半径 4 的完整圆盘，扩到半径 8 | 先写外半径，再写已覆盖的内半径。只处理两圆之间的差集 |

五种方式都会先检查目标是否已加载。`fresh` 仍使用正常的区块加载接口，不会清除已有地形。

### 优化原理

#### 先剔除无需处理的区块

`circle` 用区块中心的整数偏移量计算 `d² = dx² + dz²`，保留 `d² ≤ 外半径²` 的位置。`ring` 再要求 `d² > 内半径²`，所以包含外边界，排除内边界。内半径是 0 至外半径减一的整数。取 0 时只排除中心区块。`start` 虽然逐圈推进，仍会覆盖正方形的四角。

遍历表在安排探测和加载前就已裁剪。插件预先按行统计每个半径的圆盘格点数，环形任务用外圆数量减内圆数量，按实际目标数分配索引。例如先完成 `/pulse pregen circle world 0 0 4` 的 49 个目标，再执行 `/pulse pregen ring world 0 0 8 4`。第二项任务跳过全部 49 个已覆盖位置，且不检查外接正方形四角的 92 个位置，只剩 148 个目标。**内圈有缺口时改用完整的 `circle`**。这项裁剪减少直接检查和请求，无法保证区块写入量或耗时按同一比例减少。

`ShapeWalkTest` 对 1–128 的每个外半径及全部合法内半径独立核对目标数，抽查负坐标跨区域顺序、边界和保存恢复。

#### 让相邻工作尽量留在同一区域

`region`、`fresh`、`circle` 和 `ring` 按 32×32 区块分组，组内沿 Hilbert 曲线访问，精确裁掉范围之外的点。这样能减少相邻请求在不同区域文件间切换。已知坐标顺序也允许从连续进度恢复，无需在存档中写入整个队列。

#### 并行检查，依次确认

新版 Paper 若提供 `World.getChunkGenerationStateAsync`，`region`、`circle` 和 `ring` 先安排 2 个位置。连续命中完整状态达到当前窗口长度时，窗口翻倍，遇到非完整状态则减半，范围 1–8。靠后的查询先返回也不能越过尚未确认的目标。

- 已加载的区块直接计入完成。其余区块只有明确返回 `GENERATED` 才按已完整生成跳过。
- 未生成、部分生成、版本过旧或状态未知时，先复核该区块是否刚被邻近生成带入内存，再决定是否请求 `getChunkAtAsync(x, z, true)`。
- 旧 Paper 缺少状态接口时，执行已加载检查和普通异步加载。状态查询异常或发出后 100 tick 仍未完成时，停止为本轮增加新查询，按顺序处理已暂存的结果。主线程不会阻塞等待状态。

#### 给每个 tick 留出余量

每 tick 最多新增 8 个状态查询，最多确认 8 个目标。派发循环的软预算为 250 微秒，已经开始的 API 调用可能超过这个时长。真正的加载或生成始终最多 1 个在途，两次提交至少相隔 4 tick。前瞻主要节省逐项等待的时间，创建新地形仍需要原有的生成工作。

测试 `ProbeWindowTest` 用 289 个已完整生成的目标模拟状态查询，所有查询在下一 tick 返回，并用固定时钟排除实际 CPU 耗时。结果为 41 个模拟 tick，单 tick 最多新增 8 个查询，实际区块加载请求为 0。这个案例检验调度顺序和上限，不能预测真实磁盘延迟。

### 暂停、保存与恢复

| 操作 | 命令 | 结果 |
|---|---|---|
| 暂停 | `/pulse pregen pause` | 不发新工作，当前在途项仍可能完成 |
| 保存 | `/pulse pregen save` | 把当前活动任务的连续完成进度写入 `plugins/PulseGuard/pregen.checkpoint`，覆盖上次手动存档 |
| 停止 | `/pulse pregen stop` | 放弃后续工作，不强行取消 Paper 已收到的请求。当前在途项排空后才能启动另一项任务 |
| 恢复 | `/pulse pregen restore` | 核对世界 UUID 与边界，恢复后保持暂停 |
| 继续 | `/pulse pregen resume` | 解除手动暂停，等待负载条件满足 |

计划停服时，先暂停、查询进度并保存。重启后依次执行 `restore`、`status`、`resume`。`PG6D` 记录圆形或环形的世界 UUID、中心、外半径、连续完成数及内半径标记。圆形用 `-1` 表示包含中心，环形用 `0` 或正数表示要排除的内圆。旧存档 `PG2` 方形同心环、`PG3R` 方形区域和 `PG3F` 新图顺序仍可恢复。未确认的坐标会重新检查。没有自动存档或重启后自动续跑。世界回档、替换或重置后不要沿用旧记录。

### 判断任务是否正常

1. 用 `/pulse pregen status` 查看已处理数、已加载跳过数、完整状态跳过数、异步加载请求和暂存数量。恢复后已处理总数沿用存档，操作计数从本轮开始。
2. 若进度暂时不动，执行 `/pulse chunks` 查看暂停原因。默认先预热 200 tick，检查最近窗口的平均耗时与 P95，并等待最近的高耗时 tick、短时过载、堆占用及区块压力缓解。`settings.yml` 中 `chunks.pregen-max-players` 为 0 时不限制在线人数。手动任务在观察模式下也能继续，暂停请明确使用 `pause`。
3. 世界卸载、边界缩小至无法容纳整个任务或实际加载失败会终止任务。修正原因后，使用上一次有效进度或从同一范围重新检查。
4. 对比效果时，在两份相同世界副本上使用同一范围。固定在线人数、缓存情况和生成器，比较完整覆盖率、实际请求数、总时长及 P99。不能从跳过次数直接推算 TPS 增幅。

[返回首页](#pg-home) · [查看配置](#pg-config)

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/chunks.md)

---

<a id="pg-travel"></a>

## 区块准备与传送

几位管理员同时前往同一处已生成的据点时，PulseGuard 会合并尚未完成的目标区块读取。其他插件也可以接入这个接口。它只处理明确提交的请求，原版 `/tp`、其他插件已有的传送和[预生成](#pg-chunks)各自照常运行。

P03 在第 65 个调用者尝试加入时先移除已完成或取消的等待者。只剩已取消的调用者时，保留在途读取供后来者加入。完成或超时后如仍无人等待，就不再读取世界、区块和边界状态。原有 64 个有效等待者的上限保持不变。

### 传送到已有地点

需要 `pulseguard.admin` 权限，由玩家本人在游戏中执行。下面的示例将自己的脚部放在 Y 为 90 的方块中心。请替换为事先核对过的目标。

```text
/pulse travel world -310 90 509
```

- 参数是已加载的世界名和三个整数**方块坐标**。可使用带命名空间的世界键。命令不接受其他玩家作为目标。
- 等待期间保持不动。每 tick 核对当前会话、权限、生存状态、世界及位置。移动、退出、死亡或失去权限会取消请求，转头不会。同一 tick 内离开又返回原位置可能无法察觉。
- 目标区块必须已经生成。读取时传入 `gen=false`。如果目标不存在，命令会放弃，不会尝试在周围寻找替代位置。传送成功后，周围区块仍按正常视距规则加载或生成。

#### 落点检查

脚部和头部的方块都必须是空气，脚下须是明确允许的完整地面，例如石头、泥土、黑曜石或常见木板。岩浆块、台阶、液体和未列入的地面会被拒绝。整个目标方块要在世界边界内，高度也要合法。睡眠、骑乘、载客、身高超过 2 格或宽度超过 1 格时取消。

确认目标区块仍然加载后，主线程在本次检查中调用一次原生传送，保留当前朝向，原因设为 `COMMAND`。其他插件仍可以取消或更改传送事件。以上检查无法排除附近敌对生物、机关或随后发生的变化。

### 怎样合并读取

共享键由世界 UUID、区块 X、区块 Z 组成。坐标相同但世界不同的请求相互独立。正在读取时，新调用方只增加一个独立的等待结果。如果没有在途请求且目标已加载，接口直接返回 `READY`。其余情况才向 Paper 提交异步读取。

| 数量限制 | 默认行为 |
|---|---|
| 32 个不同的在途目标 | 相同目标仍可加入已有请求，直到该目标的等待名额用完 |
| 同一目标 64 个调用方 | 包含第一个请求。单个等待结果取消后，名额在整组结束时释放 |
| 从首次提交起 200 tick | 新加入者共享原截止时间。超时会结束本组等待，底层读取可能仍在继续 |
| 32 项管理员传送 | 同一玩家最多有 1 项待处理传送 |

插件不长期缓存区块，也不持有强加载票据。`READY` 只代表检查当时可用。卸载世界或停用插件会清理相应请求，不会强制取消由 Paper 管理的工作。

### 接入其他插件

#### 声明依赖

把 PulseGuard JAR 作为仅编译依赖，例如在调用方 Gradle 工程的 `dependencies` 中加入 `compileOnly files('libs/PulseGuard-7.1.0.jar')`。运行时让服务端加载独立的 PulseGuard 插件，避免把它的类打入调用方 JAR。调用方的 `plugin.yml` 声明加载顺序。

```yaml
depend: [PulseGuard]
```

#### 在主线程发起请求

把下面的方法放进调用方的 `JavaPlugin` 子类，在 Paper 主线程调用。示例接收方块坐标，通过算术右移转换为区块坐标，兼容负数。回调只记录结果，真实业务仍需复核玩家、权限和具体目的地。

```java
private void prepare(org.bukkit.World world, int blockX, int blockZ) {
    var pulse = org.bukkit.plugin.java.JavaPlugin.getPlugin(
        io.pulseguard.PulseGuard.class);
    var id = world.getUID();
    int cx = blockX >> 4;
    int cz = blockZ >> 4;

    pulse.chunks().prepare(world, cx, cz).thenAccept(result -> {
        if (!isEnabled()) return;
        if (result != io.pulseguard.ChunkBroker.Result.READY) {
            getLogger().fine("Chunk request ended with " + result);
            return;
        }
        var current = org.bukkit.Bukkit.getWorld(id);
        if (current == null || !current.isChunkLoaded(cx, cz)) return;
        getLogger().fine("Chunk ready " + cx + ", " + cz);
    });
}
```

`prepare` 在主线程以外调用会抛出 `IllegalStateException`。立即命中或拒绝时，`thenAccept` 可能在当前调用中执行。上例的异步读取完成后，结果由服务器主线程分发。请保持回调简短，避免阻塞 I/O，禁止在主线程等待 `get()` 或 `join()`。每次调用都有独立的 future，取消自己的等待不会取消同组其他调用方。

#### 处理返回值

| 结果 | 含义与处理 |
|---|---|
| `READY` | 目标区块当时可用。操作前复核世界和加载状态 |
| `UNAVAILABLE` | 没有可用区块。核对是否已经生成，或是否刚好被卸载 |
| `OUTSIDE` | 区块超出支持范围或与世界边界不相交。接口只检查区块相交，调用方须自行检查具体方块 |
| `BUSY` | 在途目标或等待名额用完。稍后重试，避免循环提交 |
| `TIMEOUT` | 该组在截止时间仍未就绪。检查磁盘与服务器负载 |
| `UNLOADED` | 世界无效、已替换或正在卸载。重新获取有效世界 |
| `FAILED` | 读取异常或返回错误坐标。检查服务端日志和目标 |
| `CLOSED` | 插件已关闭。停止提交新任务 |

### 检验合并效果

用 `/pulse status` 的“区块准备”行对比测试前后的在途数、已加载命中、异步提交、合并、满载拒绝和超时。选择一个已生成但当前未加载的区块，在首个读取完成前连续发起请求。若目标已在内存中，增加的会是已加载命中。

在 `ChunkBrokerTest` 的模拟中，同一目标的 64 个请求共提交 1 次 Paper API 调用，每个调用方都收到 `READY`。Paper 自身也可能合并底层操作，因此不能由提交次数推算物理磁盘读取次数或 TPS 增益。

[返回首页](#pg-home) · [查看配置](#pg-config)

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/travel.md)

---

<a id="pg-gameplay"></a>

## 可选自动调节与原版行为

新装的 `settings.yml` 使用 `mode: adaptive`，下列影响玩法的功能默认关闭。每个功能独立启用。升级后先检查 [配置文件](#pg-config)，因为迁移可能沿用以前的设置。重视原版产量和时序的服务器可以一直关闭这些功能，单独使用 [Core](#pg-core)、[区块工具](#pg-chunks) 和 [传送准备](#pg-travel)。

掉落合并 P01 使用事件内的 64 位位置集合。已满栈和已被合并的栈不再参与后续搜索。哈希仅用于选出可能的材质组，仍需逐项通过相似性和原物品检查。内存中比较了 90 组各 64 个掉落栈，覆盖第 64 位、混合材质、非合并物品、16 和 64 堆叠上限，以及保留栈对象身份。

### 安全试用

1. 在世界副本上一次只改一个功能。先把文件中的 `mode` 改成 `observe`，启用所需功能并执行 `/pulse reload`。要排除特定世界，在 `excluded-worlds` 中填入区分大小写的世界名。
2. 用模块查询确认采样范围。观察模式不会取消事件。机器模块可以预测超额，掉落模块会估算候选堆数。其他模块未必计算假设干预次数。启用高频监听本身也会增加工作。
3. 执行 `/pulse mode adaptive` 进行一次临时测试。比较相同负载下的耗时、产量和机器时序。用 `/pulse mode observe` 停止干预，再核查距离和刷怪间隔。已取消的事件不会补发。详见 [两轮对照与报告](#pg-admin)。

### 负载何时触发调节

预热 200 tick 后，每 100 tick 评估最近 200 tick。默认连续两次满足升档条件才升一级，连续四次满足恢复条件才降一级。下表使用默认阈值，时间单位为毫秒。

| 档位变化 | 条件 |
|---|---|
| NORMAL → BUSY | P95 ≥ 41，且平均值 ≥ 41 或 P95 ≥ 52 |
| BUSY → CRITICAL | P95 ≥ 52，且平均值 ≥ 52 或 P95 ≥ 78 |
| CRITICAL → BUSY | 平均值 < 41 且 P95 < 52 |
| BUSY → NORMAL | 平均值 ≤ 32 且 P95 < 41 |

预热后若最近 20 tick 中至少有 8 次耗时达到 125 ms，快速保护会让已启用的事件控制暂按 CRITICAL 判断，同时暂停预生成派发。低于触发次数后按默认值再保持约 80 tick。它不会改变世界距离、怪物生成间隔或玩家发送距离使用的常规档位。`diagnostics.burst-ms` 设为 0 可关闭快速保护。

### 世界距离与区块压力

`distance.view` 控制世界视距，`distance.simulation` 控制模拟距离。每 200 tick 调节一次，每项最多变化一格。默认 BUSY 和 CRITICAL 分别尝试比原值减少 1 格和 3 格。默认下限是视距 6、模拟距离 5。原值更低时不会为满足下限而抬高。视距目标还受当前模拟距离约束。世界无人或负载恢复时逐步还原。

开启 `chunks.adaptive` 可为已启用的距离调节叠加局部压力。它本身不会开启视距开关。每个世界每 200 tick 结算一次，出现以下任一情况加 1 分，最多 4 分。连续两个平静窗口减 1 分。

- 载入至少 1,800 个区块，或新建至少 240 个。
- 已加载区块数达到 `chunks.loaded-limit`。默认 0 关闭此项，`chunks.world-limits` 可以按世界覆盖。
- 堆占用达到 88%，同时载入数比卸载数多出 64 个以上。

2 至 3 分时额外减少 1 格，4 分时额外减少 2 格，即使全服为 NORMAL 也可能生效。模拟距离影响实体和农场活动。`/pulse chunks` 的建议降距只有在相应开关都开启后才会执行。出现外部改写时插件会放弃冲突项。用 `/pulse worlds` 检查，仍加载世界中的还原失败项每 1,200 tick 重试。

### 玩家网络

**P06 轮询与取值**　仅在 `network.enabled` 打开时工作。利用 Java 21 顺序集合的首项视图和 `putLast` 轮转原节点。玩家移动时跳过空闲与延迟读取，已知挂机或处于正常负载时省去延迟读取。同一次调整复用客户端视距。4,096 组固定输入下，决策和连续命中次数全部相同，Ping 读取从 4,096 次降到 1,110 次，空闲读取从 4,096 次降到 3,318 次。这些数字指 API 读取次数。

启用 `network.enabled` 后，每 5 tick 最多检查 12 人，同一玩家至少间隔 60 tick。每次最多下调 2 格。只改变发给该玩家的区块范围，玩家的模拟距离与加载半径保持原值。

- 挂机达到 240 秒时目标上限为 4 格，NORMAL 也可能生效。
- 非挂机玩家在 BUSY 或 CRITICAL 时，延迟 ≥ 220 ms 加 1 分，≤ 176 ms 减 1 分，范围 0 至 5 分。达到 3 分时目标上限为 7 格，常规负载恢复后清零。
- 飞行、滑翔、乘载、拥有 `pulseguard.network.bypass` 权限或已知存在独立距离覆盖的玩家会被跳过或归还控制权。插件会检查客户端视距。其他插件接管时让权。

用 `/pulse network` 核对实际接管人数。减少发送量可能让远处地形更晚出现。网络线路本身的延迟仍然存在。

### 机器、红石与漏斗

先将现有的 `machines.piston.action` 改为 `observe`，重载后执行 `/pulse machines`。每个世界按信号类型和立方区域单独计数。`side` 是边长，`rate` 是每 20 tick 补充的额度，`burst` 是满额时能一次通过的事件数。默认活塞边长 8、补充 12、容量 18，同一格内的活塞共用额度。

| 信号 | 可选动作 |
|---|---|
| `piston` 伸展、`dispenser` 发射前检查、`note` 音符、`bell` 无实体钟声 | `'off'`、`observe`、`critical`、`busy` |
| `redstone` 电流变化、`hopper` 库存查找、`fluid` 水或熔岩流动 | 仅 `'off'` 和 `observe` |

`critical` 仅在严重档干预，`busy` 在繁忙和严重档干预。写 `'off'` 时保留引号。同一格在 20 tick 内超额 3 次会进入冷却，默认 20 tick。恢复后先放行一次，短期复发时冷却最多延长至 8 倍。表容量不足或槽位冲突时，新位置会放行并计入漏记。对比预测超额与实际拦截两列。取消事件可能改变精密机器的顺序。

另有独立的 `limits.piston`、`limits.redstone-tnt` 和 `limits.dispenser-firework`，分别针对活塞伸展、红石引燃 TNT 和发射器发射烟花。每区块每 200 tick 单独计次，只有严重档才取消超额事件。0 关闭。单独设置区块上限即可生效，机器动作设为观察也不会关闭这些独立上限。

### 刷怪、寻路和农场

- `monster-pacing.enabled` 让有玩家的世界在 BUSY 和 CRITICAL 将 MONSTER 类别的正数生成间隔分别调为原来的 2 倍和 3 倍。间隔变长会影响产量。
- `limits.natural`、`limits.spawner` 按来源分别统计 `limits.mob-types` 列出的生物，列表中各类型共享同一来源额度。按区块每 200 tick 统计生成尝试。严重档超过上限时可能取消并中止该次尝试。`limits.idle-path-gap` 可抑制列表中无目标生物的频繁寻路，它不要求目标方块相同。三项设为 0 即关闭。
- `farm.enabled` 按 16×16×16 分区观察活动。村民单独一组，牛、猪、鸡、羊合为一组。两个相邻的 100 tick 窗口分别估算活跃 UUID 数，取较高值。碰撞或采样遗漏可能低估数量。`/pulse farms` 显示活动密度，静止实体可能没有出现。
- 严重档下，默认村民密度达到 16、牲畜达到 24，才检查同一成年生物前往同一目标方块的重复寻路。默认间隔分别为 6 和 8 tick。交易、睡眠、命名、拴绳、骑乘、繁殖意愿及有实体目标等情况会跳过。受伤或交互后默认豁免 120 tick。
- `farm.breeding-limit`、`farm.natural-limit`、`farm.spawner-limit` 默认都是 0。非零时分别按密集分区、类别和每 100 tick 计数。繁殖检查跳过明确有繁殖者的事件，自然和刷怪笼限制仅针对上述牲畜。每 tick 默认最多处理 1,200 次受预算控制的采样，软预算 450 微秒，超出时放行。

### 掉落物合批

`drops.enabled` 允许在同一事件内合批相同、无附加数据、符合白名单的普通物品。默认从 BUSY 开始。可选来源包括指定生物掉落、单个方块的矿物或作物、手动采摘浆果、玩家或发射器剪羊毛。不会扫描地面物品，也不处理玩家死亡。经验球只统计原版合并事件。

以可堆叠至 64 的普通物品为例，同次事件的 40 + 40 + 40 可整理为 64 + 56。总量相同，生成的实体数量、散布和拾取顺序可能改变。默认单事件最多检查 32 堆，每 tick 所有世界共享 256 堆，预算不足会跳过整个事件。使用自定义掉落插件时先在观察模式检查 `/pulse drops`，必要时关闭对应来源。测试时还要核对漏斗收集和后续插件的处理结果。

[返回 Wiki 首页](#pg-home)

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/gameplay.md)

---

<a id="pg-fieldguide"></a>

## 服主实操与验收指南

从最容易复现的问题开始。每次只改一项，记录玩家实际完成了多少工作。例如物流机要数送达的物品，跑图要看同一条路线的地形何时可见。即使平均 MSPT 下降，只要机器少送货、到达更慢或保护失效，本次试验就不能通过。

### 先留一份可以复现的基线

1. 复制世界、配置和插件到隔离的测试服，保留可还原的原始副本。固定 Paper 构建、Java 参数、在线人数、测试路线、时间段和机器输入。测试服应使用独立端口和数据存储，避免写入生产服的插件数据库。
2. 以下游戏命令需要 `pulseguard.admin`。将 `world`、坐标和 UUID 换成实测值。记录 `/pulse status`、`/pulse worlds` 与 `/pulse core`。启动或重载后先等至少 200 个有效 tick，再等工作负载稳定。`/pulse reload` 只重读插件配置，成功后会重新预热并取消正在进行的一轮对照。
3. 在现状下执行 `/pulse bench a 120`，按计划重复操作。用 `/pulse bench status` 确认完成，随后执行 `/pulse report`，等日志确认文件写入。120 对应 2400 个有效 tick，低 TPS 下会花更长时间。另记真实等待时长。
4. 同一次启动内，完成 A 后只改一个条件，等新状态生效，再执行 `/pulse bench b` 并重复相同操作。完成后读 `/pulse bench` 的 B − A 和两轮玩家均值。平均值、P95、P99 的单位是毫秒，超过 50 ms 的慢刻比例差按百分点计算。命令不会自动切换模式。若中途换模式、重载或人数明显变化，重做该轮。
5. **需要重启的对照**。在两次启动中各做一轮 `/pulse bench a 120`，分别导出报告并标明改动。重启后不能直接用上一次的 A 跑 B。区分首次加载与热缓存复测，条件允许时换序复跑。若收益小于重复试验间的自然波动，结论应记为“尚未证实”。

下文的 `plan`、`regions`、`apply`、`undo` 都从服务端根目录运行。仅在正常停服、关闭自动重启并备份后使用 `--offline`。它是操作者的确认。命令不会检查进程或代为停服。只对 `plan` 列出可改的项试验，已符合或已有自定义值时跳过。

### 01　平均值正常，玩家却偶尔一起卡住

1. 执行 `/pulse history`、`/pulse incidents`、`/pulse doctor`。记录卡顿发生的现实时间及玩家刚才做了什么，再看 `/pulse chunks` 是否同时出现新地形或反复加载。
2. 在下一次复现前运行 `/pulse trace start 60`。重复同一操作后查看 `/pulse trace status`，再用 `/pulse report` 保存现场。采样按现实时间计，默认只读取进行到 75 ms 以上的主线程刻。一次长停顿可能出现多条相同记录。
3. **验收**。若慢刻调用位置总落在相同路径，下一步只测试对应场景。若没有样本，先核对尖峰长度和采样时间，不据此排除网络或磁盘问题。对照期间保持两轮同样的采样条件。
4. **停止条件**。若采样本身让 P99 上升，执行 `/pulse trace stop`，在无采样时复测。检查一轮固定脉冲数的机器输入和输出是否一致，避免把停机或玩家减少误判为恢复。

### 02　鞘翅探索新地形时掉速

1. 在备份副本上固定起点、速度和飞行路线。用 `/pulse chunks` 区分新建与载入，执行 `/pulse engine` 确认当前接口能力。若相同路线已完全生成，先考虑第 04 或 05 节。
2. 另取一份相同起始副本，在空闲期运行 `/pulse pregen region world 0 0 8`。中心和半径使用**区块坐标**。例中覆盖 17 × 17 个目标，需完整位于边界内。近乎空白的新图可改用 `/pulse pregen fresh world 0 0 8`，两条命令只选一条。
3. **验收**。查看 `/pulse pregen status`、`/pulse chunks`。允许出现负载等待。已加载跳过和完整状态跳过都不会新增一次实际加载请求。任务完成后，按基线重启并飞同一路线，核对新建数量、地形出现时间、P99、文件增长及生成器的结构和地形边缘。
4. **停止条件**。峰值加重、玩家受影响或磁盘余量不足时先 `/pulse pregen pause`，需要续跑再 `/pulse pregen save`。放弃用 `/pulse pregen stop`。在途请求可能完成，已生成地形只能通过恢复原副本撤销。切换观察模式不会暂停任务。

### 03　多名管理员同时传送到据点很慢

1. 选择已经生成、目前未加载的安全落点。核对完整地面、脚部和头部空气、边界与实际高度。先记下 `/pulse status` 的区块准备计数。
2. 让两名管理员分别在游戏内几乎同时执行 `/pulse travel world -310 90 509`，等待时保持不动。这里使用**方块坐标**，对应区块为 (-20, 31)。到达后再看 `/pulse status`。
3. **验收**。首个读取还在进行时，后来的同目标请求可增加合并计数。目标已经加载则增加内存命中。核对每个人的到达时间、坐标、朝向和传送保护。另测一次等待期间移动，确认未完成的请求会被取消。
4. **停止条件**。超时或拒绝增多、落点被第三方改写、权限检查与预期不符时，停止使用此命令并恢复原流程。合并数无法证明物理磁盘少读了几次。原版 `/tp` 和未接入接口的插件不参与这次合并。

### 04　保存世界或反复跨区域时磁盘繁忙

1. 在同一路线上记录保存耗时、磁盘读写、打开的文件句柄和 CPU。停服后按真实目录运行下列命令。第二条仅抽样文件头。

```sh
java -jar plugins/PulseGuard-7.1.0.jar plan
java -jar plugins/PulseGuard-7.1.0.jar regions world/region --offline
```

2. 若压缩确实占用 CPU、样本仍有大量 Deflate 且地图工具兼容，试 `java -jar plugins/PulseGuard-7.1.0.jar apply lz4 --offline`。如果瓶颈是反复打开文件且句柄充足，改为单独试 `java -jar plugins/PulseGuard-7.1.0.jar apply cache --offline`。
3. **验收**。执行相同数量的区块修改并正常保存，重启后核对方块、容器、实体和备份工具读取结果。LZ4 仅逐渐影响新写入的记录。比较保存延迟与磁盘增长，或比较区域文件开关次数与常驻内存。样本中的未引用扇区不能当作可释放容量。
4. **停止条件**。若容量快速消耗、句柄逼近上限、读档异常或延迟变差，停服执行 `java -jar plugins/PulseGuard-7.1.0.jar undo lz4 --offline`，缓存试验则将 `lz4` 换为 `cache`。撤销 LZ4 只改变未来写入。需要全盘恢复旧格式时使用改动前备份。

### 05　跑旧图时网络线程忙，客户端地形出现慢

1. 运行 `/pulse network` 和 `/pulse worlds`，检查是否已有发送距离管理。固定玩家视距、路线和代理链路，记录地形完整出现时间、网络线程 CPU、出站流量与延迟。先排除新地形生成。
2. 在服务端根目录执行 `java -jar plugins/PulseGuard-7.1.0.jar plan`。低视距玩家收到多余区块时先评估 `send`。若许多 256–511 字节的包占用压缩 CPU 且带宽有余量，可单独测试 `java -jar plugins/PulseGuard-7.1.0.jar apply threshold --offline`。较大数据包的压缩开销占主导时，另开一轮将 `threshold` 换成 `compression`。
3. **验收**。代理前后两段要分开测。检查重连、跨世界、快速转向和抵达后的区块缺口。核对模拟距离及相同站位下的农场产出。网络 CPU 下降但出站链路排队或地形出现更慢，仍判为退化。
4. **回退**。停服执行 `java -jar plugins/PulseGuard-7.1.0.jar undo threshold --offline`，选项名换成实际应用的那一项。带宽本就饱和时保留原值。

### 06　红石阵列很忙，又不能改变时序

1. 在副本中只打开 `telemetry.redstone`，保持 `limits.piston` 为 0、机器动作关闭。执行 `/pulse reload`。稳定运行一轮后用 `/pulse hot redstone` 找区块，接着用 `/pulse inspect world -20 31` 检查已加载的目标，坐标按实际结果替换。
2. 保持两轮监听条件相同。分别在未加和已加 [Core 启动参数](#pg-core) 的副本中执行相同脉冲序列。用 `/pulse core` 确认加载状态及水平遍历处理情况。水平遍历复用既有方向顺序，不能从处理点数推算加速。
3. **验收**。分别记录四种朝向下的活塞推出与收回顺序、观察者脉冲、比较器输出、分拣器入箱数量及 P99。每个朝向都与自己原先的行为比较。热点排名只能指示哪里发生了事件。
4. **回退**。若时序改变、吞物品或慢刻变多，停服移除 `-javaagent:PulseGuard-Core-7.0.0.jar` 再重启复测。排查后恢复 `telemetry.redstone` 原值并 `/pulse reload`，避免高频监听长期增加开销。

### 07　实体密集经过压力板、蛛网或气泡柱

1. 固定经过的实体种类、数量、方向和速度，先在原插件组合上运行一次。记录压力板触发与复位、蛛网减速、气泡柱运动和既有保护插件对相关交互的处理。
2. 启用 Core 后运行 `/pulse core`。在同一场地复测。`EntityInsideBlockEvent` 的捷径只在对应监听表为空时适用。若测试服已有该事件的监听器，保留监听并比较每次回调及既有取消结果。不要为了测速度停用生产保护。
3. **验收**。相同试验中核对实体位置、运动、触发顺序与保护结果。若还想验证无监听条件，使用另一套隔离副本，在那套副本内独立做开关 Core 的两轮。不能把移除插件节省的时间算给 Core。
4. **回退**。触发丢失、取消失效或位置异常时立即停止试验，移除 Core 启动参数并重启，保留具体方块、实体、插件组合和复现路线。

### 08　村民大厅和刷铁机耗时高

1. 用 `/pulse farms`、`/pulse worlds` 与现场 `/pulse inspect` 核对配置及实体。保持 `farm.enabled` 关闭、`limits.idle-path-gap` 为 0，固定玩家位置、模拟距离、村民数、床和工作站。先记录多个相同时段的产铁量。
2. 在 Core 开关前后用 `/pulse core`、`/pulse bench a 120` 分别记录。附近铁傀儡检查在找到首个符合条件的实体时即可结束，优化减少了支持列表上的流处理开销。它保留原检查条件和短路结果，没有调低 AI 频率。
3. **验收**。分别观察附近已有傀儡和没有傀儡的情况。检查村民能否工作、睡眠、恢复日程，以及铁傀儡出现的地点和长期产量。短窗口只是刻耗时样本，不能代表全天产量。另用相同人数验证玩家睡眠跳夜和相同装备槽的附魔效果。
4. **回退**。若出现可重复的行为差异或 CPU 与尾延迟持续变差，停服移除 Core 参数并重启。先恢复相同村庄状态再复测，避免把村民记忆或随机波动当成回归。

### 09　剪羊毛时物品实体堆积

1. 仅在副本中把 `mode` 设为 `observe`，启用 `drops.enabled`、`drops.shearing`，暂设 `drops.activate-at` 为 `NORMAL`，关闭其他掉落来源和无关自动调节，避免切换模式时引入其他变量。执行 `/pulse reload`，用同样数量和颜色的羊分别手动剪毛和发射器剪毛。
2. 读取 `/pulse drops` 并完成 A 轮。若持续没有可减少的堆，结束试验。若有候选，执行 `/pulse mode adaptive`，等 `/pulse drops` 标明执行中再跑 B 轮。比较每轮计数增量，区分候选、已压缩、超预算跳过与不兼容。
3. **验收**。统计每种颜色实际产出、漏斗收到的数量、落在收集范围外的羊毛和拾取插件结果。随机产量要重复多轮。减少的是同一次事件中可合并的物品堆，散布和物品实体数量可能改变。
4. **回退**。若收集率下降、拾取规则失效或检查耗时超过收益，立即 `/pulse mode observe`，恢复原配置并 `/pulse reload`。撤回不会拆分已经合并的堆。

### 10　大厅有大量静态盔甲架

1. 由管理员到现场，用 `/pulse inspect` 核对区块，记录位置和自管展示架 UUID。只为符合[静态装饰条件](#pg-tools)的实体执行 `/tag <UUID> add pulse.static`，该命令还需要原版标签权限。
2. 执行 `/pulse decor preview`。数量与清单一致且无冲突后才执行 `/pulse decor freeze`，随后再次预览。命令会处理该区块全部符合条件的架子。不要把动画模型、NPC 或机关纳入试验。
3. **验收**。重进区块并在正常重启后复查归属、装备和外观。比较相同人数与站位下的服务器耗时。客户端依旧渲染展示架，不能把客户端帧率当作唯一指标。
4. **回退**。状态异常、用途改变或卸载前，逐个处理过的区块执行 `/pulse decor thaw` 和 `/pulse decor preview`。确认持有、冲突、失败均为零后再按需 `/tag <UUID> remove pulse.static`。已移动的实体去新位置处理。仅删标签或移除插件不会解冻。

### 11　图片地图反复刷新时 CPU 偏高

1. 确认图片插件会调用服务器地图颜色匹配接口。保留一组带渐变和透明区域的原图。固定分辨率、观看人数和刷新次数，分别记录首次渲染、后续刷新耗时和堆占用。
2. 运行 `java -jar plugins/PulseGuard-7.1.0.jar plan`。只在 `palette` 尚可启用时停服执行 `java -jar plugins/PulseGuard-7.1.0.jar apply palette --offline`。若已经启用，检查图片插件是否自行转换颜色。
3. **验收**。对比地图色块、透明区域、文字边缘和刷新顺序。将首次缓存构建成本与重复渲染分开计时。查找表本身约需 16 MiB，另有加载和构建成本。
4. **回退**。若只有内存增长、GC 增多或图像异常，停服执行 `java -jar plugins/PulseGuard-7.1.0.jar undo palette --offline`。已生成的缓存文件会保留。

### 12　玩家集中登录时反复写入姓名缓存

1. 先证实频繁写入的确是 `usercache.json`，同时记录认证、玩家存档和权限插件数据库的等待时间。用同一批获准测试的账号，分别记录首次登录、重复登录和正常关闭耗时。
2. 运行 `java -jar plugins/PulseGuard-7.1.0.jar plan`。若能接受异常退出后重新查询资料的代价，停服执行 `java -jar plugins/PulseGuard-7.1.0.jar apply usercache --offline`。正常启动、测试、正常停服，再启动复查。
3. **验收**。检查运行期写入次数是否下降、关闭时间是否可接受。核对姓名与 UUID、背包、白名单和权限。该项只改变资料缓存的保存时机，不应改变认证或访问控制。
4. **回退**。若关闭变慢、强制重启常见或实际瓶颈在别处，停服执行 `java -jar plugins/PulseGuard-7.1.0.jar undo usercache --offline`。崩溃可能丢失新缓存，回退不能恢复已丢记录。不要在生产服模拟崩溃。

### 留下可以复核的验收记录

每轮填一行。将报告留在本地，分享前检查世界名、坐标、插件类名等敏感信息。

| 轮次与唯一改动 | 世界副本、人数和输入 | 平均、P95、P99、慢刻占比 | CPU、内存、网络或磁盘 | 完成时间与原版结果 | 结论或撤回动作 |
|---|---|---|---|---|---|
| A 基线 | 待填 | 待填 | 待填 | 待填 | 保留报告 |
| B 单项试验 | 待填 | 待填 | 待填 | 待填 | 保留、撤回或复测 |

建议只保留重复可见的收益。既要看目标开销，也要看另一端是否多付出了 CPU、内存、带宽、磁盘或等待时间。若结果互相矛盾，先恢复原配置，并保存两轮报告、复现步骤和差异。

[返回首页](#pg-home) · [管理与排查](#pg-admin) · [原生工具](#pg-tools) · [Core](#pg-core)

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/fieldguide.md)

---

<a id="pg-config"></a>

## 一份配置与升级迁移

7.1 增加了[200 个可调用算法和分项启用说明](#pg-compute)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

7.0 的常规插件设置保存在 `plugins/PulseGuard/settings.yml`。无需选择运行方案。按需要启用文件中的独立功能，保存后执行 `/pulse reload`。插件命令的参数和字段名在中英文说明中相同。

7.0 新增四组。要排查所有涉及同一子系统的改动，先读[清单](#pg-directions)。例如旧的物品感知在 `ai`，新的完整邻居排名在 `mob`。同时排查可用 `-Dpulseguard.core.disable=ai,mob`。旧的整数编码在 `packet`，新视野差集在 `network`。禁用其中一组不会自动禁用另一组。

### 从旧版本升级

| 环境 | 首次加载的行为 |
|---|---|
| 新安装 | 创建带注释的 settings.yml。默认不改变距离、实体、物品和机器 |
| 1.0，仅有 config.yml | 沿用老的基本开关与统计，新增的网络、农场、掉落调节默认关闭 |
| 2.0 或 3.0，有两份旧配置 | 先展开旧版方案的实际参数，再把结果写入新文件。原文件保留 |
| 已有 settings.yml | 新文件优先，之后修改旧文件无效。新文件不能包含 profile |

升级前请在测试服备份整个插件目录。原先启用 dense 等干预时，迁移后这些设置仍可能影响玩法。只有 advanced.yml 而缺少 config.yml、旧方案拼写错误或配置校验失败时，请查看日志并恢复完整备份。切勿把旧版方案名当作新开关。旧 `/pulse profile` 仅提示迁移位置，不能再切换方案。

### 常用开关

| 字段 | 新装默认 | 用途 |
|---|---|---|
| mode | adaptive | 允许已启用的干预按压力生效。observe 暂停自动干预 |
| excluded-worlds | [] | 排除特定世界的自动调节、拦截和热点，世界名区分大小写 |
| telemetry.events | false | 区块加载、自然生成、刷怪笼、活塞、红石引燃 TNT、发射器烟花热点 |
| telemetry.redstone / drops / hopper | false | 分别独立开启红石、物品或漏斗查找热点 |
| distance.view / simulation | false | 世界视距与模拟距离自动调整，可能影响农场和加载范围 |
| chunks.adaptive | false | 在已启用调距的世界按局部压力额外降距 |
| network.enabled | false | 可选的玩家发送范围调节 |
| monster-pacing.enabled | false | 延长自然怪物生成尝试间隔 |
| farm.enabled / drops.enabled | false | 密集区寻路控制和同次事件的基础物品合批 |
| machines 下的 action | 'off' | 每种机器单独设置，关闭值应加引号 |
| limits 下的数字项 | 0 | 独立的区块限流和重复寻路间隔 |

### 圆形与环形预生成

形状由每次命令指定，无需添加 YAML 键。`/pulse pregen circle world 0 0 8` 检查半径 8 的完整圆盘。已确认内半径 4 覆盖完整时，`/pulse pregen ring world 0 0 8 4` 只检查外侧 148 个目标。内半径必须小于外半径。两者都使用区块坐标。见[坐标、形状与恢复](#pg-chunks)。

五种预生成方式都受以下条件约束，即便 `chunks.adaptive` 关闭也会检查。`observe` 下的手动任务仍可继续，用 `/pulse pregen pause` 明确暂停。

| 设置 | 默认值 | 何时暂停新请求 |
|---|---|---|
| `chunks.pregen-max-players` | 0 | 正数时在线人数超过上限，0 表示不检查人数 |
| `chunks.heap-percent` | 88 | 堆占用达到阈值 |
| `chunks.loads-per-window` | 1,800 | 本个 200 tick 窗口内受监测世界的累计加载数达到阈值 |
| `chunks.new-per-window` | 240 | 同一窗口累计新生成数达到阈值 |

负载预热、短时尖峰和持续区块压力也会暂停派发。用 `/pulse chunks` 确认原因，其他范围与校验规则见[设置速查](#pg-settings)。

### Core 的 11 个启动排除组

普通插件可独立运行。安装 [Core 7.0.0](#pg-core) 后，默认尝试全部匹配的优化。若要排查冲突，在现有启动命令的 `-jar` 前加入 `-Dpulseguard.core.disable=组名`。下面同时排除寻路、碰撞和交叉涉及这两类逻辑的 mob 组，多个组名用英文逗号连接。

~~~sh
java -Dpulseguard.core.disable=path,collision,mob -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

| 组名 | 对应的 Core 功能 |
|---|---|
| `ai` | 实体 AI |
| `path` | 寻路 |
| `collision` | 碰撞 |
| `hopper` | 漏斗 |
| `wire` | 红石 |
| `chunk` | 区块 |
| `packet` | 网络发包 |
| `mob` | [近邻感知、属性、碰撞、寻路与漏斗](#pg-mob7) |
| `world` | [世界生成、天光、区段、流体与结构](#pg-world7) |
| `network` | [视野追踪、发包、NBT 与标识符](#pg-network7)，与普通插件 `network.enabled` 独立 |
| `foundation` | [空间、文本、容器、计划刻、地图与权重](#pg-foundation7) |

- 命中排除组时保留**整个原始类**，同类中的其他改动也不输出。未命中的通用优化仍可运行。`chunk` 不会暂停手动预生成，`packet` 不会更改 `network.enabled`。
- 出现未知组名时，本次启动的 Core 停用。核对日志和 `/pulse core` 显示的排除组、保留原类数、指纹不符及异常数。
- 改变排除组需要完整重启。移除 `-Dpulseguard.core.disable=…` 可恢复默认行为。需要完全停用 Core 时，同时去掉 `-javaagent:PulseGuard-Core-7.0.0.jar`。插件重载和模式切换不会改变这些开关。

### 仅检查红石活动

在已有 telemetry 节内将 redstone 改为 true。不要把示例当作完整配置，也不要创建重复的顶级键。

~~~yaml
telemetry:
  events: false
  max-chunks: 8192
  redstone: true
  drops: false
  hopper: false
~~~

执行 `/pulse reload`，等待 200 tick 后用 `/pulse hot redstone`。检查完改回 false 再重载。即使 telemetry.events 关闭，单个非零限额仍会注册其所需事件。只开机器观察时使用 `/pulse machines`。

### 临时暂停与回退

- `/pulse mode observe` 暂停自动干预并尝试归还视距，`/pulse mode adaptive` 恢复已配置的功能。它们不持久化。不能恢复先前取消过的事件。
- 重载重新预热、清空本轮统计、停止慢栈采样并取消未完成的对照轮次。尚在进行的预生成独立保留。无效的新配置会被拒绝。
- 停用 Core 需要移除对应 JVM 参数并重启。预生成、装饰编辑与离线设置需分别撤销或停止。见[卸载说明](#pg-faq)。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/config.md)

---

<a id="pg-admin"></a>

## 服务器管理与性能排查

管理命令使用 `/pulse`，别名 `/pulseguard`。需要 `pulseguard.admin` 权限，默认授予 OP。控制台可以运行查询和采样命令。面板、实时栏、现场装饰操作和本人传送需要玩家在线。下文按游戏内写法列出命令。

### 卡顿时先做什么

1. 执行 `/pulse status` 和 `/pulse history`。刚启动或重载后先等 200 tick，再看高耗时是持续出现还是偶发。
2. 执行 `/pulse doctor` 和 `/pulse incidents`，按发生时间对照区块流量、堆占用、GC 与负载变化。
3. 让问题再现，执行 `/pulse trace start 60`。在同样的路线、机器或农场上重复操作。用 `/pulse trace status` 查看高频调用位置。
4. 执行 `/pulse report` 保存现场。需要修改配置时先导出，再重载。尝试单个改动后，用下方的两轮对照验证结果。

### 面板和实时栏

- `/pulse panel` 打开 12 项只读菜单。悬停查看打开时的摘要，点击后关闭菜单，在聊天栏查看该项的最新详情。点击不会修改参数或启动采样。
- `/pulse watch` 开关个人 Action Bar。预热后每 100 tick 更新负载档位、平均 MSPT、P95、P99 和堆占用。退出服务器后自动关闭。
- `/pulse help` 查看命令。控制台可以用 `/pulse status` 获取概览。

MSPT 是每个游戏刻的耗时，单位为毫秒。20 TPS 下每刻约有 50 ms 时间预算。P95 表示样本中约 95% 的刻耗时不超过该值。平均值平稳而 P99 或峰值很高时，优先复现短时卡顿。长时间低 TPS 会让按 tick 计数的窗口覆盖更长的现实时间。

### 常用查询

| 命令 | 读数与用途 |
|---|---|
| `/pulse status` | 当前模式、近期耗时、传感器拦截、热点表漏记、区块准备与预生成状态。世界调节耗时只计调节循环，不能代表整个插件的耗时。 |
| `/pulse history` | 最近 10 个负载样本。每次覆盖最近 200 tick，每 100 tick 更新，相邻窗口重叠。 |
| `/pulse doctor` | 按堆使用、GC 增量、新地形生成、重复载入及慢刻给出排查方向。GC 增量来自 JVM 收集器累计时间，不能据此断定全部是主线程停顿。 |
| `/pulse incidents` | 查看最近 12 条异常。内存最多保留 32 条，包含负载切换、快速保护和慢峰。默认从 120 ms 起计慢峰，临近尖峰会合并记录。 |
| `/pulse worlds` | 各世界玩家、区块、实体、方块实体、视距和模拟距离，以及接管、冲突或还原状态。 |
| `/pulse chunks` | 区块载入、新建、卸载、分世界压力、预生成等待原因。区块流量每 200 tick 更新。 |
| `/pulse network` | 挂机和高延迟玩家计数、发送距离接管、实际变化与冲突。 |
| `/pulse farms` | 村民和牲畜活动密度、寻路豁免、重复寻路抑制及预算放行。 |
| `/pulse machines` | 机器事件、超额、实际拦截和局部热点。超额计数可能只是预测。 |
| `/pulse drops` | 候选堆数、实际减少的堆数、预算跳过及原版物品和经验球合并事件。 |
| `/pulse core` | 检查可选 [Core](#pg-core) 的加载状态、处理点数、指纹跳过和转换错误。计数表示类加载时处理的位置，不能直接换算成运行次数或节省的时间。 |
| `/pulse engine` | 显示离线配置工具的只读预览命令和当前服务器的异步生成状态查询能力。此命令不会写服务器配置。 |

### 定位到区块

`/pulse hot` 显示最多 10 个区块与事件类型的组合。优先读取上一个完整的 200 tick 窗口，整个窗口为空时才回看当前窗口。`/pulse hot piston` 等命令可按类型过滤。输出使用区块 X/Z，事件多的区块未必最耗 CPU。

| 类型 | 如何收集 |
|---|---|
| `chunks`、`natural`、`spawner`、`piston`、`tnt`、`firework` | `telemetry.events` 打开这组热点。单独启用相应的区块上限也会注册所需监听。刷怪按 `limits.mob-types` 过滤，TNT 仅统计红石引燃，烟花仅统计发射器发射。 |
| `redstone`、`drops`、`hopper` | 分别开启 `telemetry.redstone`、`telemetry.drops`、`telemetry.hopper`。漏斗统计的是库存查找。只打开机器观察不会自动启用这三类区块热点。 |

新装默认关闭这些热点。按需编辑 [settings.yml](#pg-config)，执行 `/pulse reload`，复现问题后再查。例如要定位红石，单独把 `telemetry.redstone` 设为 `true`，执行 `/pulse hot redstone`。排查结束后可以关掉该监听。

玩家执行 `/pulse inspect` 可查看脚下区块。控制台示例为 `/pulse inspect world -20 31`。方块坐标除以 16 向下取整，例如 X = −310 对应区块 X = −20。命令只检查已加载且实体就绪的单个区块，列出总数和前 8 类实体。成功检查后全服共享 3 秒冷却。

### 捕获慢刻调用位置

`/pulse trace start` 默认采样 60 秒，可指定 10 至 300 秒的现实时间。一次只能运行一个会话。`/pulse trace status` 查看当前或上一次结果，`/pulse trace stop` 提前结束并显示结果。

后台线程每次检查后等待约 25 ms，仅在当前刻已运行至少 `diagnostics.trace-after-ms` 时读取主线程栈，默认 75 ms。最多记录 256 个不同的位置标签，显示频率最高的 8 个。采样记录类名和方法名，不记录参数或聊天内容。

单次很长的停顿可能被多次采到，短尖峰也可能漏掉。调用位置可以指引后续分析。需要看完整调用关系时，再用 Paper 的 spark 录制同一工作负载。比较两轮性能时保持采样条件一致。

### 比较改动前后

1. 在 [可选调节](#pg-gameplay) 中选定一项，先把文件里的 `mode` 设为 `observe`，启用该项并重载。等待负载稳定，运行 `/pulse bench a 120`。
2. 用 `/pulse bench status` 确认 A 完成。运行 `/pulse mode adaptive`，等所选策略达到触发条件并用模块命令确认确实发生了调节。
3. 复现相同玩家数量、走位、机器输入和运行时长，执行 `/pulse bench b`，等待完成。用 `/pulse bench` 阅读两轮结果及 B − A。
4. 导出报告，再决定是否保留改动。要撤销临时模式切换可运行 `/pulse mode observe`。持久设置请修改文件。

A 可选 10 至 600 秒，默认 120，按每秒 20 tick 换算。120 对应 2,400 个有效 tick，B 自动复用 A 的长度。两轮都不会自动切换模式。输出包括平均玩家数、平均耗时、P95、P99 和耗时超过 50 ms 的比例。耗时差为负表示降低，比例差的单位是百分点。还应核对物品产出、到达时间和玩家体验。

`/pulse bench cancel`、实际切换模式或成功重载会取消进行中的一轮。完成的结果保留在内存中，新的 A 完成后会清除旧 B。跨重启比较 Core 或离线配置时，请在两次运行中各自导出报告。缓存、磁盘状态和不同的玩家活动都可能改变结果。

### 保存报告和回退

`/pulse report` 在主线程生成快照，后台写入 `plugins/PulseGuard/reports/pulse-<毫秒时间戳>.html`。收到排队提示后查看服务器日志确认写入。导出共享 10 秒冷却，同时只能写一份。报告包含最近最多 360 个采样窗口和各模块摘要。离线打开即可，插件不会自动上传或清理旧文件。

**分享前检查敏感信息。** 报告可能包含世界名、区块和机器坐标、预生成范围、在线人数、插件类名与调用位置。公开分享前在副本中删去敏感内容。

`/pulse mode observe` 会停止可选事件干预，并尝试还原世界与玩家距离以及刷怪间隔。请用 `/pulse worlds` 和 `/pulse network` 核对。临时模式不会写入磁盘。`/pulse reload` 重新读取文件，成功后重新预热，清空近期负载与慢栈记录，保留预生成任务。

独立的管理员操作需要单独处理。用 `/pulse pregen pause` 或 `/pulse pregen stop` 管理 [区块任务](#pg-chunks)。`/pulse travel world -310 90 509` 使用方块坐标，详见 [传送与区块准备](#pg-travel)。`/pulse decor preview` 可检查当前区块，`/pulse decor freeze` 持久改变合格的静态盔甲架。卸载插件前在处理过的区块执行 `/pulse decor thaw`。模式切换也不会撤销 Core 或离线配置。

[返回 Wiki 首页](#pg-home)

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/admin.md)

---

<a id="pg-compatibility"></a>

## 兼容性与验证

7.1 增加了[200 个可调用算法和分项启用说明](#pg-compute)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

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

下表列出每个构建可改写的位置，组内有多少种机制见[新增清单](#pg-directions)。前七组沿用 6.0。每次只需排除要定位的组，见 [Core 设置](#pg-core)。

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

7.1 增加了[200 个可调用算法和分项启用说明](#pg-compute)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

**适用范围**　F07 / F09 仅作条件路径展示，未计入 51 项。调用入口或触发条件的限制见[排除说明](#pg-directions)。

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
- [邻居排序](#pg-mob7)在 500 个合成候选的固定输入上，测距调用从 7,162 次降到 500 次。[预生成](#pg-features)在中心 (0, 0)、半径 128 的方形范围内，66,049 个目标只需单独保存 513 个边缘位置，另有区域目录和共用表。目标数、顺序及检查点保持一致。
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
| [选区](#pg-chunks) | 半径 8 从方形 289 个目标缩小到圆形 197 个，排除半径 4 后剩 148 个 | 实际磁盘耗时和依赖区块 |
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
3. 同步验证机器吞吐、事件取消和等待时间。性能差异不大于基线波动时记录为未证实。出现世界行为差异、丢失保护取消或更高尾延迟时回退并保留可复现样例。详见[服主实操](#pg-fieldguide)。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/performance.md)

---

<a id="pg-research"></a>

## 服务器优化研究与取舍

7.1 增加了[200 个可调用算法和分项启用说明](#pg-compute)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。 参考 [Lithium 漏斗研究](https://github.com/CaffeineMC/lithium/blob/develop/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/README.md)对失败转移和比较器副作用的区分，M005 只复用纯判断。参考方法仅用于说明场景，不代表相应内部方法已被替换。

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
| Chunky、ViewDistanceTweaks | 选区外的目标和玩家间重叠的覆盖范围 | [圆形、外圈与按区域遍历](#pg-chunks)。预生成显式指定边界，保留日常视距 |
| Paper、Lithium、Leaf | 打包整数、方块编号和区段调色板重复转换 | [固定位移与当次映射](#pg-networkio)。不绕过区段生成、光照、票据和存档流程 |
| Velocity、PacketEvents、ProtocolLib、Paper | 读写协议字段、帧解析、发包拦截和按玩家处理 | [优化写入](#pg-networkio)。保留插件改包及反矿透处理，不跨玩家缓存最终区块包 |

可复核的具体源码链接位于各专题。开发时还读取目标构建的实际方法，逐一核对源码假设。归档补丁只反映指定提交。以下为 5.0 延续的研究，前三个短路案例已在当前 Core 保留。其余方向请以[功能清单](#pg-features)为准。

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

<a id="pg-faq"></a>

## 常见问题与卸载

7.1 增加了[200 个可调用算法和分项启用说明](#pg-compute)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

先记录 Paper 构建号、Java 版本、插件版本和最近一次改动。保留首次出错时的完整堆栈。重复热加载可能隐藏原始错误。

### 安装后为什么没有明显变化

首次安装不会主动减少模拟量，也不会开图或冻结实体。Core 需要单独的启动参数，且只能优化已匹配并实际执行的路径。如果瓶颈在数据库、其他插件或网络，收益可能很小。按[验证指南](#pg-compatibility)分别对照。

### 启动失败或显示零个修改点

- 确认 Java 版本、文件名和工作目录。启动参数必须在 `-jar` 前。带空格的路径请引用整个参数。找不到 Core 文件时先移除该参数启动。
- `/pulse core` 未检测到组件时，核对启动日志及面板实际传入的参数。一些类要等世界载入或对应机制首次运行后才会加载。
- 指纹不符时保持原类，不要手工替换校验值。核对支持矩阵，确认没有重复代理。若出现 `VerifyError`、`ClassFormatError`、`LinkageError` 或奇怪的事件行为，去掉启动参数，重启后重测。

### 如何单独排查某组 Core 改动

在 `-jar` 前保留 `-javaagent:PulseGuard-Core-7.0.0.jar` 并加入 `-Dpulseguard.core.disable=path,collision,mob`，重启后用 `/pulse core` 核对 path、collision 和 mob 三组已排除。可用组名为 `ai`、`path`、`collision`、`hopper`、`wire`、`chunk`、`packet`、`mob`、`world`、`network`、`foundation`。复测时固定地图、插件和操作步骤，逐组缩小范围。

- 启动排除按整个类执行，可能连带减少同一类中的其他优化点。排除计数只在匹配的类实际加载后增加。即便排除全部 11 组，其他类仍可应用通用优化。
- 日志出现 `Unknown disabled group` 时，组名有误会使本次 Core 停用。修正拼写或移除 `-Dpulseguard.core.disable=…` 后重启。`/pulse reload` 与 `observe` 不会重新载入 JVM 启动组件。见[启动开关](#pg-config)。

### 原来的方案和指令去了哪里

只修改 `settings.yml`。`/pulse profile` 提供迁移提示。`/pulse mode observe` 是临时暂停，不会改写文件。控制台命令可省略斜线。没有权限时检查 `pulseguard.admin`，不要把精确坐标和管理权限开放给普通玩家。

### 为什么预生成在等待

先看 `/pulse pregen status` 和 `/pulse chunks`。检查预热、短时尖峰、在线人数、堆占用、区块压力和手动暂停。恢复进度后仍需 `/pulse pregen resume`。世界边界变小或加载失败会终止任务。不要直接编辑进度数字跳过缺口。

### 为什么半径相同，目标总数却不同

`/pulse pregen start world 0 0 8` 从中心向外覆盖 289 个方形目标。`/pulse pregen circle world 0 0 8` 只选圆盘内的 197 个目标。`/pulse pregen ring world 0 0 8 4` 把已覆盖的 49 个内圈目标也去掉，剩下 148 个。最后两个参数依次是外半径和已覆盖内半径，单位都是区块。内半径为 0 时排除中心区块。

`ring` 跳过内边界及全部内部区块。怀疑内圈有缺口时，重新执行 `circle`。Paper 生成依赖地形时可能写入范围外的区块。存档 `PG6D` 记录形状与连续完成进度，恢复后先查看 `/pulse pregen status`。详见[预生成与恢复](#pg-chunks)。

### 如何完整卸载

1. 停止预生成，导出需要的报告。用 `/pulse mode observe` 尝试还原距离，并检查 `/pulse worlds` 与 `/pulse network`。
2. 逐个前往曾冻结装饰的区块执行 `/pulse decor thaw`。解冻不依赖实体仍保留标签，但需要原实体与归属记录。
3. 正常停服，按[工具说明](#pg-tools)逐项撤回需要恢复的原生设置。移除 Core 的 `-javaagent` 与 `-Dpulseguard.core.disable=…` 参数后再将 Core 与插件移出。保留数据和日志备份。
4. 重启并验证。已经生成的地图、已写出的压缩格式和已取消过的事件不会自动回退。世界级恢复需使用原备份。

### 问题报告和隐私

附复现步骤、启用的开关、实际与预期行为、是否装 Core 以及禁用后的结果。分享前隐藏玩家身份、坐标、世界名、地址、令牌和安全配置。不要发送完整服务器目录。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/faq.md)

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

<a id="pg-changelog"></a>

## 版本更新与升级检查

### 7.1.0

- [200 个计算接口](#pg-compute)通过主插件的服务提供。全部默认关闭。示例命令显式使用四个，其余按调用方接入。普通插件无需新增配置。保留旧的 Core 7.0.0 及其启动参数。
- 新增独立验证器和只读示例。只有主插件放入 plugins。更新验证参数后重启，不使用接口时移除对应参数即可。

#### 7.0 的升级说明

7.0.0 保留 4.x–6.x 的单文件配置与命令。原有干预开关不会因为升级被重置。请保留旧 JAR、旧启动命令和配置备份，先在世界副本验收。

### 7.0.0

- 增加[51 项服务端优化](#pg-directions)。八个构建各支持 50 或 51 项。主插件包含 P01–P03、P05 和 P06，离线 P04 和八项条件改写另列。未增加配置方案和常驻统计任务。
- [实体与寻路](#pg-mob7) 13 项，[世界与区段](#pg-world7) 9 项，[发包与编码](#pg-network7) 12 项，[基础算法](#pg-foundation7) 12 项。四个新组可独立排除。
- 同步升级插件与 Core，保留 `settings.yml` 和旧断点。先在同一份世界副本检查视野边缘、地图渲染、实体行为、物品数量和世界生成。异常时按[安装与回退](#pg-core)排查。
- [实测记录](#pg-performance)单列新旧版本证据，含微基准、各版本跳过原因与复验程序。

### 6.0.0

- [实体 AI 和寻路](#pg-brainpaths)增加按需选择可见物品、单次读取活动条件和线性路径回溯。[碰撞](#pg-collision)减少无效投影、布尔查询的多余搜索和临时向量。
- [漏斗与红石](#pg-hopperwire)增加混合槽位提前结束、接收容器判空省略、邻接导电判断复用和粉线形状复用。
- [区段与网络](#pg-networkio)增加位存储解包、编号转换复用、变长整数宽写入、长度计算以及位集去复制。`/pulse core` 显示七个方向，可用 JVM 属性逐组排除。
- [预生成](#pg-chunks)增加 `circle` 和 `ring`。新圆形断点 `PG6D` 需要 6.0 或更高版本读取。降级前先完成任务或单独保存其进度文件。已有方形断点继续兼容。
- 同步更新中英文完整手册、离线 Wiki、源码验证程序与[计时记录](#pg-performance)。

### 5.0.0

- Core 从每版 38–39 处增加到 104–110 处。增加 32–36 处水平遍历、26 处空监听分支、5–6 处对象哈希和 3 处短路查询。`/pulse core` 分开显示五类计数。
- 主插件按来源订阅掉落事件。关闭合并统计后释放经验球和物品合并监听。农场按实际限额注册干预，关闭整个模块释放寻路与活动索引。仅启用无目标寻路间隔时省去热点表。
- 原生设置从五项扩展至九项，新增 `threshold`、`compression`、`palette`、`usercache`。增加 `regions` 只读区域抽样。支持地图调色板和姓名缓存的两类配置位置。
- README 内含完整功能、命令、配置、逐方法位置、实验与研究。增加独立手册与十二个服主操作案例。中英文页面同步，HTML 支持离线搜索、语言、主题与复制。插件消息与离线工具输出仍是中文。

### 4.x 及更早版本

4.0 引入独立 Core、只读枚举复用和寻路与刷怪两种空监听分支，整合 settings.yml，增加区域状态前瞻，移除运行方案切换。1.x–3.x 配置首次迁移时按旧有效值合并。详见[配置与迁移](#pg-config)。

### 升级顺序

1. 保存预生成进度并导出需保留的报告。停服，备份世界与配置。将旧主插件移出 plugins，放入 7.0.0 主插件。
2. 已使用 Core 时同步更换文件并更新启动参数，避免同时加载两个版本。无需 Core 时移除相关参数。保留原有 `settings.yml`，先核对各模块是否已开启。
3. 正常启动后检查 `/pulse status`、`/pulse core` 和 `/pulse worlds`。按[实操指南](#pg-fieldguide)核对关键机器、保护、传送与产量。出现异常先退出 Core 试验。
4. 插件和 Core 可以停服撤回。离线原生设置与已冻结装饰需要分别撤销。重启不会撤回已生成地图。参阅[完整卸载](#pg-faq)。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/changelog.md)

---
