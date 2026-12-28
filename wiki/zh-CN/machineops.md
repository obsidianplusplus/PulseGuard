# 容器、红石与碰撞 · 50
[简体中文](../zh-CN/machineops.md) · [English](../en/machineops.md)

先读[计算接口与安全边界](compute.md)。本页各项均默认关闭，供其他插件显式调用。只传入稳定快照和符合方法约定的数据。最后一列是核对过名称的 Paper 26.4.1 #90 相关方法，供定位场景。PulseGuard 不会自动改写这些方法。

实现与参数边界见源码 `src/main/java/io/pulseguard/lab/MechanicsKernels.java`。对应测试为 `verify/lab/MechanicsCheck.java`。

各组索引 · [实体、寻路与村庄](entityops.md) · [区块、地形与光照](worldops.md) · [发包、NBT 与界面](networkops.md)

## M001 – M010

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

### 调用签名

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

## M011 – M020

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

### 调用签名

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

## M021 – M030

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

### 调用签名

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

## M031 – M040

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

### 调用签名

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

## M041 – M050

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

### 调用签名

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
