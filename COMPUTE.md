# PulseGuard 7.1.0 · 200 项计算接口手册

[简体中文](COMPUTE.md) · [English](COMPUTE.en.md)　/　[Wiki HTML](Wiki.html#zh-CN/compute) · [Wiki Markdown](wiki/zh-CN/compute.md)

[Paper 服务器性能优化](README.md) · [命令与配置手册](REFERENCE.md) · [服主操作手册](OPERATIONS.md) · [底层原理与验证](TECHNICAL.md) · [更新记录](CHANGELOG.md)

<a id="pg-toc"></a>

## 本文目录

1. [7.1 的 200 个计算接口](#pg-compute)
2. [实体、寻路与村庄 · 50](#pg-entityops)
3. [区块、地形与光照 · 50](#pg-worldops)
4. [发包、NBT 与界面 · 50](#pg-networkops)
5. [容器、红石与碰撞 · 50](#pg-machineops)

<a id="pg-compute"></a>

## 7.1 的 200 个计算接口

**新装时 200 项全部关闭。** 主插件通过 `ComputeEngine` 提供计算服务。调用插件可将自己的扫描、排序、路径规划或编码交给对应方法。只有安装调用方、通过离线检查并启用相应编号，才会影响这部分工作量。没有调用方的服务器可以保持默认值。此次没有增加自动改写 Paper 的补丁。

| 组别 | 数量 | 典型工作 |
|---|---|---|
| [E001–E050 实体](#pg-entityops) | 50 | 共享路径、记忆筛选、目标选择、村庄与交易 |
| [W001–W050 世界](#pg-worldops) | 50 | 区块需求、生成依赖、调色板、结构与光照预览 |
| [N001–N050 网络](#pg-networkops) | 50 | 编解码、订阅差集、NBT、注册表、配方与界面 |
| [M001–M050 机械](#pg-machineops) | 50 | 容器转移、原料求解、电路稳态、碰撞批处理、流体候选 |

三位数字表示 7.1 接口。两位数字如 M02 仍指 [7.0 已接入的优化](wiki/zh-CN/directions.md)，分开统计。计算接口不依赖 Core。旧版启动代理维持 7.0.0。各页的参考入口已核对 Paper 26.4.1 #90 类和方法名，仅用于定位相关场景。

### 安全试用四个示例

1. 备份世界、插件和配置，在测试服副本停服升级。替换 `plugins/PulseGuard-7.1.0.jar`。将 `PulseGuard-Checks-7.1.0.jar` 留在服务端根目录。只用可信的本项目文件，验证器会执行指定 JAR 中的代码。
2. 可选装 `examples/PulseGuardComputeExample.jar` 到 `plugins`。玩家管理员命令 `/pgsnapshot` 需要 `pgexample.snapshot` 权限，默认为 OP。先不启用接口，记录同一位置的原始结果。
3. 使用开服所用的 Java，在服务端根目录离线执行下列命令。验证器检查全部 200 项，通过后仅为指定编号打印启动参数。

~~~sh
java -ea -Xmx384m -jar PulseGuard-Checks-7.1.0.jar plugins/PulseGuard-7.1.0.jar M002,E017,W003,N014
~~~

4. 将打印的完整 `-Dpulseguard.compute=…` 放在启动命令的 `-jar` 前，重启后确认日志注册 4 项。固定输入后再次运行示例。M002 计算背包再放入一组物品的空间，E017 按模式找最近玩家，W003 在已加载区块中找完整邻域，N014 筛选附近玩家。示例检查同世界和可见性，不移动物品或强制加载区块。另 196 项需由其他插件显式调用。
5. 参数末尾可换成逗号分隔的大写编号或 `all`。仅选择实际要用的编号。校验值绑定主插件 JAR、Java 主版本及所选编号。任何一项变化都要重新生成。旧参数、重复编号或校验失败时新服务关闭，主插件继续运行。校验值用于防止沿用旧配置，不能代替可信签名。若加载器改写 JAR，需检查实际文件及[映射说明](https://docs.papermc.io/paper/dev/userdev/)。
6. 验证失败时不要使用旧参数。停用时移除该参数并完整重启，旧服务实例也会拒绝后续调用。`/pulse reload` 不切换计算服务。Core 的[停用方法](wiki/zh-CN/core.md)独立。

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

**低密度的 W001 反而更慢**，固定网格扫描成本超过收益。W012 只适合中间状态不可见的计划，禁止借此合并红石事件。另有 197 项尚未逐项计时。见[构建与复测](wiki/zh-CN/build.md)与[历史实测](wiki/zh-CN/performance.md)。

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
