# 服务器优化研究与取舍
[简体中文](../zh-CN/research.md) · [English](../en/research.md)

7.1 增加了[200 个可调用算法和分项启用说明](compute.md)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。 参考 [Lithium 漏斗研究](https://github.com/CaffeineMC/lithium/blob/develop/common/src/main/java/net/caffeinemc/mods/lithium/mixin/block/hopper/README.md)对失败转移和比较器副作用的区分，M005 只复用纯判断。参考方法仅用于说明场景，不代表相应内部方法已被替换。

源码链接锁定到具体提交与行号。不同分支或 Paper 构建可能已有类似处理，服主无需安装这些分支或模组。研究仅查阅公开静态文件及商品说明，没有运行这些第三方插件或取得付费包内部源码。

## 7.0 的代码取舍

新清单 `research.tsv` 收录六个项目的 30 份固定提交文本。服务端补丁通过本地 Paper 实现类重新核对。下表按研究问题列出采用与舍弃的做法。商业资料仍仅使用公开说明。

| 研究问题 | 采用的路径 | 行为边界 |
|---|---|---|
| Leaf、Lithium、Moonrise 的实体处理 | [近邻排名、堆清理和位集](mob7.md) | 保留每轮候选顺序、距离并列和碰撞形状 |
| C2ME、Moonrise、Lithium 的地形与区段 | [角点共同计算、天光整字与直方图](world7.md) | 不加载外部原生库，不改变种子或随机数调用 |
| Paper、Leaf、Velocity 的数据路径 | [视野差集、缓冲区和标签](network7.md) | 比较相同输入时的回调顺序和完整字节 |
| Lithium、Leaf、Paper 的集合、地图与计划刻 | [局部算法替换](foundation7.md) | 不交换队列，不跨观察者复用最终像素 |

前一版资料单列在下方，未重复计入新功能。

## 6.0 源码比较与落地

6.0 的补充研究记录在 `research-v6.tsv`，收录 12 个项目的 43 份固定提交文本，含仓库、路径、链接和 SHA-256。5.0 的 7 个项目、40 份文件另存 `research-v5.tsv`。部分项目重叠，两份清单独立统计。下载的优化插件源码与补丁只做静态对照，未执行第三方插件。下文另列四款商业产品的公开机制，无法凭公开介绍确认其内部实现。

| 比较对象 | 可以减少的成本 | 本版选择与原因 |
|---|---|---|
| Leaf、Lithium 的实体和路径补丁 | 整体排序、行为条件反复求值、主线程搜索 | [按需选择、查表和路径构建](brainpaths.md)。保留感知周期，不向工作线程传递活动世界对象 |
| Moonrise、Leaf、TAB | 遍历形状、缓存碰撞结果、关闭特定玩家碰撞 | [精简几何运算](collision.md)。实体状态、门和活塞会改变可见形状，不持有跨刻答案 |
| Paper、Lithium、WildChests | 大容器反复遍历、失败搬运和自定义库存行为 | [只在能确认结果与容器类型时省去扫描](hopperwire.md)。保留冷却及自定义容器入口 |
| [Alternate Current](https://github.com/SpaceWalkerRS/alternate-current/blob/556dff5cf130f35a58d43380b51b42a258fde0e9/README.md)、Eigencraft 与 Lithium | 将粉线视为网络传播，减少重复邻居更新或重复取值 | 彻底改写传播会影响更新顺序。选择[单次查询内的重复判断消除](hopperwire.md)，避免改变线路使用的红石引擎 |
| Chunky、ViewDistanceTweaks | 选区外的目标和玩家间重叠的覆盖范围 | [圆形、外圈与按区域遍历](chunks.md)。预生成显式指定边界，保留日常视距 |
| Paper、Lithium、Leaf | 打包整数、方块编号和区段调色板重复转换 | [固定位移与当次映射](networkio.md)。不绕过区段生成、光照、票据和存档流程 |
| Velocity、PacketEvents、ProtocolLib、Paper | 读写协议字段、帧解析、发包拦截和按玩家处理 | [优化写入](networkio.md)。保留插件改包及反矿透处理，不跨玩家缓存最终区块包 |

可复核的具体源码链接位于各专题。开发时还读取目标构建的实际方法，逐一核对源码假设。归档补丁只反映指定提交。以下为 5.0 延续的研究，前三个短路案例已在当前 Core 保留。其余方向请以[功能清单](features.md)为准。

## 已采用的三处短路遍历

`anyMatch` 原本就会在首个匹配处停止。第 3 个候选命中时，两条路径都调用谓词 3 次。改写保留原始 `invokedynamic` 谓词，省去建立顺序流和终止操作的工作。迭代器与捕获变量仍可能分配，JIT 也可能优化原路径，所以不能从改写次数推算每 tick 节省的时间。

### 铁傀儡感知

`GolemSensor.checkForNearbyGolem` 读取大脑已有的附近生物记忆。发现铁傀儡后停止遍历，由原方法更新记忆。空列表、记忆缺失和无匹配仍走各自的原分支。扫描半径、感知周期和记忆有效期均由服务端决定。 [Leaf 0123 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0123-Remove-stream-in-GolemSensor.patch#L15-L30)

### 附魔与装备槽位

`Enchantment.matchingSlot` 检查当前附魔定义中的槽位组。保留捕获 `EquipmentSlot` 的原谓词，首次匹配即返回。小列表中建立流的固定成本可能占比较大。没有跨物品或数据包重载保存槽位匹配结果。 [Leaf 0125 L12](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0125-Remove-stream-in-matchingSlot.patch#L12-L24)

### 深度睡眠检查

Leaf 合并了玩家计数和“至少一人真正熟睡”的检查。PulseGuard 仅改 `SleepStatus.areEnoughDeepSleeping` 的第二次 `anyMatch`。过滤、计数、模拟睡眠规则和百分比判定由原方法执行，保留两次检查的调用顺序。达到人数阈值仍须通过原服的真实睡眠判定。 [Leaf 0118 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0118-Remove-stream-and-double-iteration-in-enough-deep-sl.patch#L15-L35)

**适用边界**　类指纹、方法签名与连续指令都必须匹配。`ArrayList`、指定 JDK 数组和不可变列表实现、两种 Guava 不可变列表及 fastutil `ObjectArrayList` 可走直接迭代。其他列表调用自身的 `stream()`。遍历期间来源需要稳定。测试用独立类加载器比较睡眠检查模拟字节码的两条路径，覆盖空列表、提前返回、未命中、自定义流和异常。村民及附魔场景仍需在目标服复测。

## 方块坐标与碰撞候选

### 坐标偏移与零距离

固定方向可以直接增减坐标，方向向量的分量也可以预先存下。Moonrise 在零距离时调用 `immutable()`。若传入可变位置，直接返回原对象会让调用者观察到下一次修改。应先核实目标 Paper 是否已有同类算术展开，再比较 JIT 编译后的耗时。 [lithium BlockPosMixin L31](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/math/fast_blockpos/BlockPosMixin.java#L31-L56) · [lithium DirectionMixin L16](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/math/fast_blockpos/DirectionMixin.java#L16-L42) · [Moonrise BlockPosMixin L18](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/BlockPosMixin.java#L18-L46)

### 随机刻位置的生命周期

Leaf 重用可变坐标并在部分节点缓存写入时转成不可变值。另一补丁直接取内置方块注册表。可变游标只能用于引用不外传的范围。缓存键、延迟任务、插件回调和嵌套随机刻都可能保留引用。替换注册表还需证明各世界使用同一份注册数据。 [Leaf 0259 L12](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0259-Reduce-optimiseRandomTick-new-BlockPos-instance-crea.patch#L12-L59) · [Leaf 0297 L11](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0297-Avoid-registry-access-lookup-on-every-random-tick.patch#L11-L18)

### 按区段过滤碰撞查询

Lithium 复用当前区块，跳过纯空气区段并检查可能越界的形状。只问是否碰撞时可在首个有效命中处结束。Moonrise 还按查询实体的硬碰撞属性缩小候选集，使用浮点容差。普通插件缺少完整的区段标志和实体索引，贴墙、船只和跨区段移动尤其需要复测。 [lithium ChunkAwareBlockCollisionSweeper L90](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/entity/movement/ChunkAwareBlockCollisionSweeper.java#L90-L138) · [lithium LithiumEntityCollisions L41](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/entity/LithiumEntityCollisions.java#L41-L67) · [Moonrise EntityGetterMixin L33](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/EntityGetterMixin.java#L33-L65) · [Moonrise CollisionUtil L48](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/patches/collisions/CollisionUtil.java#L48-L58)

### 延迟读取手持物和下降状态

某些碰撞形状完全不询问手持物或下降状态。Lithium 首次询问时才读取并保存在当前碰撞上下文。若期间换手、潜行或触发插件回调，延迟读取可能不同于构造时快照。只有能限定单次查询生命周期时才适用。 [lithium EntityCollisionContextMixin L59](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/shapes/lazy_shape_context/EntityCollisionContextMixin.java#L59-L115)

## 寻路、感知与生物上限

### 路径类型与邻居危险标记

Lithium 分开记录方块的路径类型与对邻居的影响。邻域全部位于同一区段且能证明区段没有危险时，可以跳过邻居扫描。潜影盒形状可能依赖方块实体，未知就应回退。Purpur 的铁轨与切石机补丁说明分支规则也会影响路径。跨世界只按材料缓存容易误判。 [lithium BlockStatePathingCache L9](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/ai/pathing/BlockStatePathingCache.java#L9-L20) · [lithium BlockStateBaseMixin L33](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/BlockStateBaseMixin.java#L33-L60) · [lithium WalkNodeEvaluatorMixin L36](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/ai/pathing/WalkNodeEvaluatorMixin.java#L36-L46) · [lithium PathNodeCache L42](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/ai/pathing/PathNodeCache.java#L42-L97) · [Purpur WalkNodeEvaluator L3](https://github.com/PurpurMC/Purpur/blob/9a2b61991edfb47789868397d590a90e1d587ae5/purpur-server/minecraft-patches/sources/net/minecraft/world/level/pathfinder/WalkNodeEvaluator.java.patch#L3-L23)

### 最近兴趣点的距离下界

Lithium 为待搜索区段和下一圈区块计算最小可能距离。最优候选严格近于剩余空间的下界时可以提前返回。等距时仍须考虑高度、区块和次序。另一个等距的床或工作站可能改变村民绑定，要求完整索引和占用条件。 [lithium NearbyPointOfInterestStream L42](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L42-L62) · [lithium NearbyPointOfInterestStream L291](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L291-L311) · [lithium NearbyPointOfInterestStream L406](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/common/world/interests/iterator/NearbyPointOfInterestStream.java#L406-L423)

### 何时能停止感知

只问有无目标时，首次匹配即可结束。后续 AI 还会读取完整玩家列表时，必须保留过滤、距离排序和所有符合条件的玩家。Leaf 展示了两种情形。移植时还要检查列表可变性、同距离玩家次序和回调次数。 [Leaf 0122 L25](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0122-Remove-stream-in-PlayerSensor.patch#L25-L58) · [Leaf 0129 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0129-Remove-stream-in-MobSensor.patch#L16-L27)

### 按玩家刷怪上限与追踪列表

Leaf 在一次生成中复用同世界区块数据，但每个类别仍重读可能被回调替换的玩家追踪器。Moonrise 用对象身份索引，删除时以末尾元素补位，避免搬移尾段。代价是额外索引和顺序变化，固定顺序逻辑不能直接采用。 [Leaf 0315 L15](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0315-Reuse-chunk-data-for-per-player-mob-caps.patch#L15-L45) · [Moonrise ReferenceList L43](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/common/list/ReferenceList.java#L43-L73)

## 物品、配方与对象分配

### 背包遍历与菜单同步

Leaf 将部分背包扫描改成下标循环，同时让菜单监听和远端同步共享重置后的物品副本供应器。固定长度且支持随机访问的列表适合按下标读。若监听器在回调中再次打开菜单或修改物品，共用供应器可能被覆盖。测试需要同时比较客户端显示、服务端堆栈和插件事件参数。 [Leaf 0166 L31](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0166-Remove-iterators-from-Inventory.patch#L31-L69) · [Leaf 0265 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0265-Reduce-AbstractContainerMenu-allocations.patch#L16-L29)

### 精确配方匹配与去重

Paper 区分普通物品与精确物品，后者还要比较组件。ModernFix 的旧版 Forge 分支按自定义相等规则合并重复原料值。可借鉴的是先缩小候选再验证。仅用材料名或哈希值直接决定结果，可能让不同组件的物品互相替代。候选索引还要随配方注册、移除和数据包重载失效。 [Paper 0030 L21](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0030-Improve-exact-choice-recipe-ingredients.patch#L21-L77) · [Paper 0030 L389](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0030-Improve-exact-choice-recipe-ingredients.patch#L389-L410) · [ModernFix IngredientValueDeduplicator L46](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/forge/recipe/IngredientValueDeduplicator.java#L46-L110)

### 空数组、静止向量与爆炸阻力

Leaf 的补丁分别处理重复的零长度数组、静止实体的速度向量以及结果未变化的爆炸阻力包装值。这三种对象的复用条件不同。数组即使为空也可能参与身份比较，浮点运算还要考虑负零和非有限值，爆炸来源的回调必须照常执行。只有能证明没有可观察差异时才适合逐处替换。 [Leaf 0039 L42](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0039-Reduce-array-allocations.patch#L42-L94) · [Leaf 0286 L10](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0286-reduce-computeSpeed-Vec3-allocations.patch#L10-L18) · [Leaf 0041 L35](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0041-Reduce-lambda-and-Optional-allocation-in-EntityBased.patch#L35-L47)

### 数据升级与报错成本

ModernFix 的延迟数据修复器在无需升级时直接返回，真正升级或查询 schema 才触发初始化。它把部分启动成本推迟到首次使用。另一补丁仅缩短配方重载错误的输出。前者要测试旧存档第一次加载的延迟，后者可能丢失定位问题所需的堆栈，均不能当作正常游戏 tick 的加速。 [ModernFix LazyDataFixer L22](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/dfu/LazyDataFixer.java#L22-L45) · [ModernFix RecipeManagerMixin L8](https://github.com/embeddedt/ModernFix/blob/b534a2d6aaa03a066da52a6562cd0fb89b7d6d66/src/main/java/org/embeddedt/modernfix/common/mixin/perf/datapack_reload_exceptions/RecipeManagerMixin.java#L8-L15)

## 区块请求、存盘与发包

### 近期请求与区块票据

Lithium 把位置与请求状态编码成紧凑键，线性检查小型近期缓存，并尝试避免同 tick 重复建立已有足够等级的票据。未加载结果不能直接用于必须创建的请求。还要区分目标状态、线程、世界和票据有效期。普通插件不能用一份跨 tick 的坐标表代替服务端票据系统。 [lithium ServerChunkCacheMixin L21](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/chunk_access/ServerChunkCacheMixin.java#L21-L27) · [lithium ServerChunkCacheMixin L74](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/chunk_access/ServerChunkCacheMixin.java#L74-L116)

### 高度图与客户端区块包

Leaf 以 `EnumMap` 直接收集客户端需要的高度图，仍然复制底层数组。Paper 发送前还会处理方块实体的 NBT。复制保证构包后世界变化不会污染已有快照。若跨玩家复用完整包，还需区分反矿透视图、接收者权限、光照版本和其他插件的改写。直接共享最终字节可能让客户端看到错误数据。 [Leaf 0308 L16](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0308-Optimize-chunk-packet-construction.patch#L16-L43) · [Paper ClientboundLevelChunkPacketData L12](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/network/protocol/game/ClientboundLevelChunkPacketData.java.patch#L12-L19)

### 破坏进度包和网络刷新

一次破坏进度更新有多个接收者时，Leaf 复用同一包对象，同时分别判定每个接收者。Paper 的连接层还处理包就绪状态、附加包、发送顺序和刷新合并。共享对象可以少构造包，向每个玩家发送的数据量仍需单独统计。能改写包的监听器可能让前一人的修改影响下一人。 [Leaf 0056 L24](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0056-Reduce-block-destruction-packet-allocations.patch#L24-L46) · [Paper 0005 L57](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0005-Optimize-Connection-and-add-advanced-packet-support.patch#L57-L80) · [Paper 0005 L380](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0005-Optimize-Connection-and-add-advanced-packet-support.patch#L380-L394)

### 存盘序列化与读回验证

C2ME 预编码常用 NBT 字段名，通过专用写入器管理堆外缓冲区，并提供可选的读回检查。这样可以降低部分堆内分配，同时引入容量增长、释放和异常路径的维护成本。读回成功只说明结构可解析，还要对比方块实体、刻计划和世界版本等语义。此处未替换 Paper 的存盘格式或写入器。 [C2ME-fabric ChunkDataSerializer L88](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/ChunkDataSerializer.java#L88-L113) · [C2ME-fabric NbtWriter L49](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/NbtWriter.java#L49-L65) · [C2ME-fabric NbtWriter L533](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/NbtWriter.java#L533-L544) · [C2ME-fabric ValidationUtils L32](https://github.com/RelativityMC/C2ME-fabric/blob/f8ff37722bbf33b8b1f29347c15b2d0835b08561/c2me-rewrites-chunk-serializer/src/main/java/com/ishland/c2me/rewrites/chunk_serializer/common/utils/ValidationUtils.java#L32-L50)

## 付费与商业产品的公开机制

商品说明能确认厂商描述的处理方式，无法核实内部缓存键、锁策略、兼容性或提速比例。下面四项只用于比较方案，未移植产品代码。

| 产品 | 公开方法 | 原版行为与测量代价 |
|---|---|---|
| [CryoHoppers](https://builtbybit.com/resources/cryohoppers-ultra-fast-hoppers.114141/) | 批量转移，跨越多级漏斗直达末端仓库。 | 能少做中间转移，但比较器、途中分流和物品到达刻都可能变化。要比较每千件耗时与中途各槽状态。 |
| [ProHopper](https://builtbybit.com/resources/prohopper-folia-support.82057/) | 全服调整漏斗的转移周期。 | 周期更短时单位时间内可能执行更多工作。应同时报告每秒吞吐和每件物品的 CPU 成本。 |
| [Custom Hopper](https://builtbybit.com/resources/custom-hopper-next-gen-collection.70524/) | 在整个区块按间隔或即时收集物品。 | 可缩短掉落物存活时间，拾取距离和竞争次序也会改变。要验证水流分类和玩家拾取。 |
| [VisibilityFirewall](https://builtbybit.com/resources/visibilityfirewall-anti-xray-anti-es.142310/) | 根据朝向和遮挡过滤外发世界与实体信息。 | 每个玩家的可见内容可能不同。检查遮挡和重新显示也要 CPU，应分别测量出站流量与服务器耗时。 |

## 如何验证是否真的减少开销

1. 固定 Paper 构建、Java 参数、插件列表与世界副本。两轮只改变待测组件，先预热，再交替重复相同操作。已有 Core 启动时先核对实际命中位置。
2. 村民场景记录感知次数、命中位置和记忆，附魔场景比较每个槽位的返回值，睡眠场景包含真实睡眠、模拟睡眠和混合人数。任一结果改变就先调查行为。
3. 优先比较相同工作量下的线程 CPU 时间、分配字节、GC 暂停和每 tick 耗时的中位数及第 95 百分位。网络还要单列接收者数量、编码字节和实际包数。
4. 将未命中、空列表、列表首尾命中分开统计。若 JIT 已消除原始分配，优化可能没有可测收益。字节码校验通过与服主实测的性能收益是两项独立结论。
