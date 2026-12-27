# 实体决策与路径回溯
[简体中文](../zh-CN/brainpaths.md) · [English](../en/brainpaths.md)

6.0 的这三项优化随[可选 Core](core.md)在匹配的 Paper 类首次载入时生效。使用 `/pulse core` 检查是否已加载，按[构建与方法](sites.md)核对具体位置。它们不读取农场密度，不需要打开 `farm.enabled` 或 `limits.idle-path-gap`。测量时应先关闭会主动减少寻路和生成的选项。

## 物品感知按需选择

`NearestItemSensor.doTick` 需要找到距离最近、可拾取且视线可达的物品。Paper 先根据范围和拾取条件过滤，再对全部候选按距离稳定排序，按序检查视线，首个命中后更新记忆。新实现保留原版查询框、拾取判定、感知频率和最终记忆写入。

| 候选情况 | 执行方式 | 保留的规则 |
|---|---|---|
| 普通 ArrayList，0 或 1 个候选 | 直接返回空或检查唯一候选的视线 | 空列表仍清空对应记忆 |
| 普通 ArrayList，2–11 个候选 | 继续使用稳定排序 | 小列表不创建堆数组 |
| 普通 ArrayList，至少 12 个候选 | 每项只计算一次距离平方，将原列表下标建成小顶堆 | 距离用 Double.compare 比较，相等时原序号小的先检查 |
| 自定义列表或 ArrayList 子类 | 保留该列表的 sort 和迭代器 | 避免绕过自定义排序 |

假设有 n 个候选，前 k 个可见性检查中出现首个命中。建堆和按需弹出合计约为 O(n + k log n)，其余物品无需排成完整顺序。视线被墙遮住时，取出下一个最近候选重新检查，严禁直接选择墙后物品。

**代价与边界。** 本次感知会新建两个长度为 n 的临时数组，元素区合计约 12n 字节。原数组已近乎有序或大多数候选都被遮挡时，完整排序与堆的耗时差异需要实测。算法假定一次同步筛选内坐标与候选列表稳定，距离函数无副作用。会自定义距离判定或在感知中途改变位置的分支和模组需要另验。没有跨 tick 保存实体或可见性结论。

## Brain 活动条件单次查询

`Brain.activityRequirementsAreMet` 原先先问 HashMap 是否包含活动，再读出需求集合。已登记活动会查两次。新实现使用一次 `getOrDefault`，约定仅对缺失项返回一个不可能成为需求集合的内部标识。活动缺失仍返回 false，空需求集合仍通过，显式 null 仍保留原异常。需求中的每一项依旧按原顺序调用 checkMemory，缺失或变更的记忆在下一次查询就会生效。

这项改动只节省约束表的重复查找。活动切换、记忆到期、村民作息、传感器周期和行为启动次序没有被重排。

## 路径回溯改为线性工作

`PathFinder.reconstructPath` 在搜索完成后从终点沿 cameFrom 链回到起点。原先每走一步就向 ArrayList 头部插入，长度为 n 的路径需要移动 n(n−1)/2 个已有引用。新实现向尾部追加，最后原地翻转一次，再交给原 Path 构造器。长度为 128 时，原来的 8,128 个头插搬移变成 128 次追加和 64 次交换，另有正常的列表扩容成本。

改动仅发生在回溯阶段。寻路目标、节点访问预算、地形代价、邻居展开、路径端点、节点身份和 reached 标志都保留。未改变 A* 搜索顺序或线程模型。多数开销发生在搜索阶段或只有短路径的服务器可能看不到明显收益。

## 复现与验收

- 在源码包运行 `gradle test --tests io.pulseguard.core.BrainPathsTest`。测试加载原始和改写的模拟类，核对视线调用次序、等距、空列表、特殊浮点值、自定义列表、活动要求变化以及最长 2,048 个节点的回溯结果。
- 固定测试用第 i 项的距离键为 `(i × 97) % 256`，共 256 项。第四个视线候选命中。JDK 25 的完整排序调用距离函数 3,514 次，索引堆 256 次。两者检查顺序均为 0、161、66、227。这是给定输入下的函数调用次数，不能推算真实 MSPT。
- 此外，在 Paper 1.21.11 #133 和 26.4.1 #90 的真实 PathFinder 类上分别执行独立回溯测试。每版启用和关闭 Core 时各检验 12 项组合，涵盖 1、2、127、128、1,024 和 2,048 个节点及可达与不可达标志。所有条件下的节点顺序、对象身份、目标和可达性都符合预期。此实验没有启动世界或模拟生物移动。
- 复制同一世界，比较原服和启用 Core 后的拾取目标、首个命中时间、工作站切换、绕墙路径、不可达目标与每秒完成的寻路数。分别测试近处可见、近处遮挡、全部遮挡和等距物品。记录相关调用栈、分配率、P99 和每轮产出。
- 若目标或行为发生变化，停服后移除 Core 启动参数再启动，保留场景和插件列表。`/pulse mode observe` 只约束自动干预。它不会还原已加载的类。

## GitHub 研究与取舍

- [Leaf 的物品智能排序补丁（归档）](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0235-Smart-sort-items-in-NearestItemSensor.patch#L23-L36)展示了替换全量比较排序的思路。此处改用距离与序号联合排序的局部堆，保持首个可见候选的次序。
- [Lithium 的行为条件失效机制](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/task/memory_changes/BehaviorMixin.java)、[行为启动索引](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/task/launch/BrainMixin.java)和 [Leaf 的记忆改动计数器](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0305-Lithium-Reduce-Brain-memories-lookup.patch)需要覆盖所有记忆写入与失效路径。这里仅合并同一调用内的重复查表，不长期缓存活动决策。
- [Leaf 的异步寻路改动](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0091-Petal-Async-Pathfinding.patch)涉及路径结果回传、等待与多处 AI 接入。这里保留原线程中的同步搜索，只改搜索结束后的结果构建。
- [Lithium 的次要兴趣点传感器](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/sensor/secondary_poi/SecondaryPoiSensorMixin.java)与 [Leaf 的同类处理](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0049-Skip-secondary-POI-sensor-if-absent.patch)依靠职业是否需要次要兴趣点来省去扫描。此版本未跳过该传感器。
