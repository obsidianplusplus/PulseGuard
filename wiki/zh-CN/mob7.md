# 实体、路径、体素和物品搬运
[简体中文](../zh-CN/mob7.md) · [English](../en/mob7.md)

本页列出 7.0 增加的 13 种机制。它们由 [Core](core.md) 的 `mob` 组提供，普通插件无需调整感知、寻路、碰撞或漏斗频率。请对照[原有感知和回溯](brainpaths.md)、[碰撞几何](collision.md)与[漏斗和红石](hopperwire.md)区分生效位置。

## 实体感知与属性

| 编号 | 实际工作 | 保留规则和代价 |
|---|---|---|
| M01 | `Sensing` 内部的可见和不可见 ID 集合从预期 2 项开始分配。目标少时，实体常驻的整数数组和清空范围都变小 | 仍使用两套原生 fastutil 集合，逐刻清理。密集目标首次写入可能触发几次额外扩容。没有延长可见性缓存时间 |
| M02 | `NearestLivingEntitySensor.doTick` 在普通 ArrayList 有 32 至 65,536 项时，为完整生物列表计算一遍距离键，按下标稳定归并，再用置换环重排原列表。已有序时直接结束 | 后续 AI 仍能看到所有候选。相等距离保留遇见次序，按 Double.compare 处理带符号零与 NaN。临时数组最多约 16n 字节加数组头。短列表、自定义列表和过大列表仍使用原排序 |
| M03 | `AttributeInstance.calculateValue` 读出基础值后，若分类修饰表全空，跳过加法、基础乘法和总乘法三轮遍历，直接执行原有属性值校正 | 只在修饰表没有任何分类时采用。分类仍存在但内容被清空时走原路径。属性上限、脏标记、网络同步与修饰顺序不变 |

M02 解决的问题与 6.0 的最近可见物品选择不同。物品感知找到一个可见目标即可结束，生物感知必须把完整、有序的列表写入记忆。大群生物站立有序时需要关注临时数组分配。分支服若在一次排序中修改坐标或让距离函数带有额外行为，需要独立验证。

## 寻路搜索与邻居评估

| 编号 | 生效点 | 省去的工作与约束 |
|---|---|---|
| M04 | `PathFinder.findPath` 选择搜索结果 | 两种没有捕获对象的比较器链各自在首次使用时构建一次。已到达时按长度，未到达时按距目标远近再按长度。保留原比较器和原平局次序，不跨搜索保存节点 |
| M05 | `BinaryHeap.clear` 清空开放堆 | 清除旧活动区间中 1 到 size−1 的节点引用，避免闲置数组持续持有上次搜索分支。保留第 0 格以兼容空堆 peek 的既有返回。需要额外清空写入，且第 0 格或其他结构仍可能持有节点链 |
| M06 | `WalkNodeEvaluator.checkNeighbourBlocks` 分类邻居危险 | 从被核对方法中提取伤害、火、熔岩、水和谨慎通行的映射，以枚举序号查询结果。只缓存种类间的固定关系。保持 24 个邻居的读取次序与首次命中规则。未识别的类保留原逻辑 |
| M07 | `WalkNodeEvaluator.hasCollisions` 计算碰撞缓存缺失项 | 每个评估器绑定一个回调，用 fastutil 传入的查询键取得 AABB。无需为每个候选捕获新的碰撞箱。沿用原始映射和碰撞调用，不跨世界复用判定结果 |

这组优化不调整 A* 的预算、节点代价或路径接纳规则。M05 主要针对内存，需同时观察保留堆和清空耗时。M07 的实际分配收益取决于即时编译器是否已经消除了原闭包。

## 碰撞形状与运动

- **M08　体素范围填充**。`BitSetDiscreteVoxelShape.withFilledBounds` 对合法的整块、完整切片或连续 Z 行使用 BitSet 范围设置。填满 16 × 16 × 16 形状只需一次范围设置，内部仍按机器字写入。保留原始边界字段，非法坐标和索引可能溢出时交回原循环。
- **M09　列首尾查询**。`DiscreteVoxelShape.firstFull` 和 `lastFull` 共用同一种列搜索。对位集形状的 Z 轴使用正向或反向置位搜索，并把结果限制在目标列。空列仍返回深度或零。其他轴、深度小于 8、索引不安全或有可能额外跨过 1,024 位以上的远端稀疏数据时，保留原逐格遍历。
- **M10　向量投影**。`Vec3.projectedOn` 对两个原生 Vec3 只求一次轴长平方，并合并两次缩放的对象构造。仍逐分量先乘点积再乘倒数，避免重组运算造成舍入差异。零轴直接返回原轴对象，子类保留虚方法调用。

## 漏斗与地面物品

- **M11　按槽位区间判断容量**。`HopperBlockEntity.isFullContainer` 对普通容器直接按索引读取，跳过平坦槽位列表的查表、间接寻址和超出槽位缓存范围后的临时数组。带朝向的容器继续调用 `getSlotsForFace`，保留重复下标、面与顺序。达到首个未满槽即按原逻辑返回。
- **M12　吸入口相交**。`HopperBlockEntity.entityInside` 将物品碰撞箱的平移和严格相交判断合在一起。原生箱不创建临时平移箱，接触边界依旧不算进入。自定义箱沿用原始方法。吸入口形状、搬运、冷却与事件入口不变。
- **M13　掉落物合并预筛**。`ItemEntity.areMergable` 先按原方法检查物品类型，类型不同时省去数量和最大堆叠组件读取。同类物品仍按原逻辑检查容量和全部组件，类型判断可能重复。适合混合掉落区，同种物品占多数时应复测。

## 实验与回退

在 1.21.11 #133 和 26.4.1 #90 上独立运行实际 Paper 类和注册表。两端分别比较原版与本组转换，各项结果摘要相同。对照程序 `verify/MobProbe.java` 只初始化注册表。必要时在内存中为四种测试物品补齐堆叠上限，不载入玩家世界。

| 测量 | 原版 | 启用本组 |
|---|---|---|
| 初始可见与不可见集合的整数数组槽位总数 | 66 | 10 |
| 固定输入的 500 项完整排序，距离函数调用 | 7,162 | 500 |
| 512 项开放堆清空后，数组直接保留的节点引用 | 512 | 1 |

每端 101,365 项包括 13 组排列、6 个基础属性、40 个短搜索、5 个堆、1,600 个形状、48,000 次列首尾组合、25,000 组投影、25,000 组吸入口相交、629 组容量和 1,072 组物品合并。排列和吸入口直接调用抽出的计算，搜索只测试结果选择，不代表完整 AI 循环。另用内存测试上下文复核两端各 10,000 组真实邻居评估和 2,000 次碰撞缓存调用。后者十种不同碰撞箱均只触发十次实际回调。操作数量不能直接换算为整服 MSPT。

在[构建环境](build.md)中准备 `PAPER_CP`，用同一版本分别运行两个进程。Windows 需改用分号分隔类路径。逐行比较以 `RESULT` 开头的记录，`WORK` 用来比较操作数量。运行时还需检查 `/pulse core` 与[类清单](sites.md)。

~~~sh
javac -proc:none --release 21 -cp "$PAPER_CP" -d build/mob-probe verify/MobProbe.java
java -Xverify:all -cp "build/mob-probe:$PAPER_CP" MobProbe false
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "build/mob-probe:$PAPER_CP" MobProbe true
~~~

实服应在同一世界副本检查遮挡、等距目标、附加属性、不同地面危险、漏斗朝向和不同组件的物品合并。需要隔离时，在 `-jar` 前添加 `-Dpulseguard.core.disable=mob` 并重启。涉及该组的整个类均保留原字节，可能同时排除旧组的部分改动。

## 源码对照

- Leaf 的[视线集合过期处理](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0183-Use-direct-iteration-on-Sensing.tick.patch)、[属性更新](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0146-optimize-attribute.patch)及[归档的生物距离排序](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0169-Smart-sort-entities-in-NearestLivingEntitySensor.patch)涉及缓存、脏属性和分组排序。这里保留原过期周期和同步规则，排序使用稳定下标归并。
- Lithium 的[路径评估](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/WalkNodeEvaluatorMixin.java)、[漏斗库存处理](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/HopperBlockEntityMixin.java)和[实验性掉落物合并](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/experimental/entity/item_entity_merging/ItemEntityMixin.java)展示了减少查询候选和重复扫描的不同路线。这里保留世界读取、容器回调与实体选择的原始入口。
- Moonrise 的[形状数据缓存](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/DiscreteVoxelShapeMixin.java)与[位集遍历](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/BitSetDiscreteVoxelShapeMixin.java)展示了形状底层布局。范围填充和列边界搜索直接使用已有位集。
