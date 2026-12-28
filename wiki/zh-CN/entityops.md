# 实体、寻路与村庄 · 50
[简体中文](../zh-CN/entityops.md) · [English](../en/entityops.md)

先读[计算接口与安全边界](compute.md)。本页各项均默认关闭，供其他插件显式调用。只传入稳定快照和符合方法约定的数据。最后一列是核对过名称的 Paper 26.4.1 #90 相关方法，供定位场景。PulseGuard 不会自动改写这些方法。

实现与参数边界见源码 `src/main/java/io/pulseguard/lab/EntityKernels.java`。对应测试为 `verify/lab/EntityCheck.java`。

各组索引 · [区块、地形与光照](worldops.md) · [发包、NBT 与界面](networkops.md) · [容器、红石与碰撞](machineops.md)

## E001 – E010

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

### 调用签名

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

## E011 – E020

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

### 调用签名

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

## E021 – E030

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

### 调用签名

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

## E031 – E040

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

### 调用签名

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

## E041 – E050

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

### 调用签名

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
