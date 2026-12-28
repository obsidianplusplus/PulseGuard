# 碰撞、射线与最近点
[简体中文](../zh-CN/collision.md) · [English](../en/collision.md)

碰撞开销来自多个阶段。先筛出附近可能碰撞的物体，再判断给定的线段、移动或点落在哪里。6.0 处理第二阶段的三类几何问题。实体数量、碰撞名单、推挤规则、伤害与红石触发规则继续由原服处理。若性能分析显示耗时主要在查找附近实体，这些改动的收益可能很小。

## 启用、识别与回退

按 [Core 安装说明](core.md) 在启动命令的 `-jar` 前加入 `-javaagent:PulseGuard-Core-7.0.0.jar`。这组改动依赖 Core，无需启用农场或机器干预。检查 `/pulse core` 和[位置清单](sites.md)。完整覆盖需要 `AABB` 和 `VoxelShape` 两个类分别通过输入及输出指纹检查并加载。计数代表类加载时的处理，无法表明某个服务器经常走到这些方法。

回退时先停服，移除启动参数并重启。`/pulse mode observe` 和 `/pulse reload` 都无法撤销启动期的类变更。其他修改命中判定或空间计算的代理需要独立做兼容性验证。

## 三种减少计算或分配的方法

### 射线与面相交时按需投影

`AABB.clipPoint` 先算出射线到候选面的参数 `t`。原逻辑在检查 `t` 之前还会把交点投影到另外两条轴。现在只在 `0 < t < 当前最近值` 时计算第一条投影，并在其进入合法范围后再计算第二条投影。背向射线、落在线段之外或已经有更近交点时，省去两次乘法与两次加法。第一条投影越界时还可省去后一条。候选面次序、严格比较、原来的 `1.0E-7` 容差与写回最近距离的条件都保留。

### 移动碰撞只判断是否相交

`AABB.collidedAlongVector` 只需要是或否。原有的碰撞箱膨胀、两个端点是否在箱内的检查和候选列表顺序照常执行。端点都在外面时，专用判断按 X、Y、Z 顺序检查移动方向对应的面，第一张符合条件的面即可确认命中。省去继续找最近交点、用于保存距离的单元素数组、命中向量和 Optional 的构造。该替换只覆盖调用 `clip(...).isPresent()` 的布尔分支。

若箱体或任一端点属于子类，保留原虚调用。要求返回真实坐标或方向的射线仍会找最近的交点。很小的位移、仅触及端点和从内部出发等情况仍由原来的不等式与端点判断区分。

### 复杂形状只创建最后一个最近点

`VoxelShape.closestPointTo` 继续从现有形状获得包围盒列表，按原顺序限制点的 X、Y、Z 分量并比较距离平方。每次出现更好的候选时，只保留三个 double 分量。遍历结束才创建结果向量。若连续五次找到更近点，构造向量的机会从五次降至一次。实际堆分配仍受 JIT 影响。

每个版本保留自己的 `Mth.clamp` 或 `Math.clamp` 实现。距离相同保留最早的候选，空形状或没有距离严格小于 Double.MAX_VALUE 的候选时返回空值。不在不同世界、时间或实体之间共享结果。

## 与插件和服务端源码的对照

| GitHub 实例 | 处理范围 | 对本版的影响 |
|---|---|---|
| [Moonrise 的 VoxelShapeMixin](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/collisions/VoxelShapeMixin.java#L871-L897) | 利用形状已有的包围盒结果，遍历求最近点 | 目标 Paper 中已能复用形状数据，继续沿用，只推迟结果向量构造 |
| [Leaf 的 EntityCollisionCache](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/src/main/java/org/dreeam/leaf/world/EntityCollisionCache.java#L7-L21) | 把候选形状和实体包围盒列表放在可清空的容器中 | 复用列表需要验证重入和失效。本版只用方法内的局部变量 |
| [TAB 的 CollisionManager](https://github.com/NEZNAMY/TAB/blob/399eb4f4178d1fcd52ae08457fe03222c38f52a8/shared/src/main/java/me/neznamy/tab/shared/features/nametags/CollisionManager.java#L60-L111) | 比较碰撞规则，仅在需要时更新观察者记分板队伍 | 这是规则与同步层的处理。为保留玩法，本版未切换任何玩家队伍的碰撞规则 |

## 实际类对照实验

使用 JDK 25，在 Paper 1.21.11 #133 和 26.4.1 #90 的实际运行类上，分别对改写前与只启用碰撞改写的类执行 `GeometryProbe`。每版 100,000 组输入同时检查射线结果、扫掠命中和复合形状最近点。前 2,197 组起点使用正负零、容差及相邻浮点值、无穷、NaN 等 13 个分量值的笛卡尔积。每组记录布尔结果，并以原始双精度位保存存在的向量分量。

| 构建 | 射线命中 | 移动碰撞 | 有最近点 | 同版两个结果文件 |
|---|---|---|---|---|
| 1.21.11 #133 | 4,357 | 8,354 | 98,803 | 逐字节一致 |
| 26.4.1 #90 | 4,357 | 8,354 | 98,803 | 逐字节一致 |

仅比较同一构建的结果。不同构建可能因底层算法不同出现不同字节。实验没有启动 Paper 世界，也没有测量玩家移动时的 TPS。JUnit 另检查首次等距优先、子类分派、无效输入和最优候选只创建一次结果向量。

### 使用源码包复核

先[构建源码](build.md)。在源码根目录将 `PAPER_CP` 配置成同一构建的已生成服务端核心、Paper API 与完整运行依赖的类路径。以下 Bash 命令对比原始类与整套 Core，使用独立临时目录防止覆盖之前的实验。Windows 上使用对应环境变量语法和分号类路径分隔符，并可用 PowerShell 的 Get-FileHash 比较摘要。

~~~sh
probe_dir=$(mktemp -d)
javac -proc:none -cp "$PAPER_CP" -d "$probe_dir" verify/GeometryProbe.java
java -Xverify:all -cp "$probe_dir:$PAPER_CP" GeometryProbe "$probe_dir/base.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" GeometryProbe "$probe_dir/core.bin"
cmp "$probe_dir/base.bin" "$probe_dir/core.bin"
~~~

确认 Core 的类指纹与对应构建匹配。没有发生转换时输出也可能相同。若报找不到类，检查是否只提供了启动器或缺少运行依赖。原始结果摘要见源码中的 `evidence/core/6.0.0/geometry-summary.txt`。

## 实服如何验收

1. 在相同世界副本和插件组合中，对比只装主插件和额外启用 Core。用台阶、栅栏、活板门和墙角组成固定路线，重复沿边移动、跨越边缘和贴墙射击。
2. 同时检查投射物命中侧、船和矿车通过边缘时的位置、保护与反作弊插件判定。确认激活压力板与红石的时序。性能记录应包含 P95、P99、几何调用栈占比和分配率。
3. 找不到对应方法的热点时，不要从实验中的命中数量推算收益。发生穿墙、射线选错方块或回弹增加时，先回退并保留坐标、速度、方块朝向与复现步骤。参见[服主实操](fieldguide.md)。
