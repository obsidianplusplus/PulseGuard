# Core 底层优化
[简体中文](../zh-CN/core.md) · [English](../en/core.md)

Core 是可选的 Java 启动组件。它使用 [JVM 类转换接口](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/ClassFileTransformer.html)，只在类初次加载时处理内存中的字节码。已编译的 Paper 文件、世界存档与游戏资源不变。建议先在世界副本和原有插件组合上验证。

7.0 新增四组。要排查所有涉及同一子系统的改动，先读[清单](directions.md)。例如旧的物品感知在 `ai`，新的完整邻居排名在 `mob`。同时排查可用 `-Dpulseguard.core.disable=ai,mob`。旧的整数编码在 `packet`，新视野差集在 `network`。禁用其中一组不会自动禁用另一组。

## 安装与撤销

1. 正常停服。将 `PulseGuard-Core-7.0.0.jar` 放在服务端根目录，和 Paper 的 JAR 同级。普通插件仍留在 `plugins/`。
2. 在现有 Java 启动命令的 `-jar` 前加入下方参数。保留现有内存、GC 和启动选项。示例中的 `paper.jar` 换成自己的服务端文件名。
3. 看启动日志是否出现 `[PulseGuard Core 7.0.0]`，进服后执行 `/pulse core`。如果面板无法编辑 JVM 参数，直接使用普通插件。
4. 回退时停服并移除 `-javaagent` 参数，再正常启动。先去掉参数，再移动文件，否则 JVM 可能因找不到文件而无法启动。插件重载不会卸载已生效的类修改。

~~~sh
java -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

## 按方向单独排除

使用 Core 时，已通过指纹校验的组默认参加转换。排查时只需修改 JVM 参数，保留一份 `settings.yml`。以下例子排除漏斗和红石，再用同一台机器、同一输入比较结果。

~~~sh
java -Dpulseguard.core.disable=hopper,wire -javaagent:PulseGuard-Core-7.0.0.jar -jar paper.jar --nogui
~~~

| 组名 | 适合单独排查的场景 |
|---|---|
| `ai` | [拾取目标与 Brain 活动条件](brainpaths.md) |
| `path` | [路径节点次序和可达性](brainpaths.md) |
| `collision` | [射线、扫掠、形状最近点](collision.md) |
| `hopper` | [槽位判定和接收容器](hopperwire.md) |
| `wire` | [导电判断与粉线连接](hopperwire.md) |
| `chunk` | [区段解包和调色板转换](networkio.md)，不关闭主插件预生成 |
| `packet` | [变长整数和定宽位集](networkio.md)，不修改离线压缩选项 |
| `mob` | [近邻感知、属性、碰撞、寻路与漏斗](mob7.md) |
| `world` | [世界生成、天光、区段、流体与结构](world7.md) |
| `network` | [视野追踪、发包、NBT 与标识符](network7.md)，与普通插件 `network.enabled` 独立 |
| `foundation` | [空间、文本、容器、计划刻、地图与权重](foundation7.md) |

用英文逗号分隔，大小写不敏感。排除某组会保留相关类的完整原字节，同类的其他改动也一并撤回，以免提交未经校验的组合。`/pulse core` 将主动排除与指纹不匹配分开报告。拼错组名时本次整个 Core 不注册，普通插件仍可用。删除该属性并重启恢复。`/pulse reload` 无法修改已加载的类。

## 基础优化与适用边界

| 类型 | 原调用中的开销 | 替换后仍执行的工作 |
|---|---|---|
| `enum` 只读枚举 | 每次调用 `values()` 复制数组 | 每个类首次解析一次，之后仍按原顺序逐项执行循环体 |
| `plane` 水平邻居 | 获取水平面的迭代器并反复调用 hasNext 和 next | 首次读取服务端给出的顺序，后续按整数下标遍历，保留跳过与提前结束 |
| `event` 空监听 | 为没有接收者的指定事件准备 Bukkit 包装、位置及事件对象 | 每次读取当前监听表。有监听者时执行原构造和派发 |
| `scalar` 对象哈希 | `Objects.hash` 接收可变参数数组，原始数值可能装箱 | 先读完全部字段，按原顺序计算每一项的哈希与整数溢出 |
| `stream` 顺序短路 | 直接构造 Stream 管线并进行 anyMatch | 已识别的常见列表使用迭代器与原谓词，首个命中即返回。其他列表仍使用原 Stream |

## 枚举与水平邻居

`Direction.values()`、`EquipmentSlot.values()` 等在公开调用中仍返回独立副本。Core 只接受已核对的只读数组循环，拒绝数组外传和临时变量的额外访问。[JVM 动态常量](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/invoke/ConstantBootstraps.html)在首次解析后复用结果。整体思路参考 [Lithium 对枚举数组的讨论](https://github.com/CaffeineMC/lithium/wiki/Configuration-File/de76c83afc3440e38c1573385be69f4a64079bc3)。

水平循环处理另一种开销。通过 [Guava Iterables.toArray](https://guava.dev/releases/33.4.8-jre/api/docs/com/google/common/collect/Iterables.html) 从 `Direction.Plane.HORIZONTAL` 取得当前顺序，避免假定北、南、东、西的次序。替换迭代器局部变量与对应栈映射帧，进入循环体之前递增下标。流体坡度、红石信号、铁轨连接、脚手架支撑、甘蔗与藤蔓检查、部分 AI 和世界生成中的原判断继续运行。26.4.1 #90 检出的 56 次水平迭代器调用有 36 处满足完整条件。

## 哪些事件会跳过构造

| 事件 | 触发场景 | 仍然保留 |
|---|---|---|
| `EntityInsideBlockEvent` | 23 个方块类的实体进入逻辑，含漏斗、蛛网、压力板、气泡柱、铁轨、传送门等 | 原方块效果、传送和伤害等后续流程 |
| `EntityPathfindEvent` | 寻路前检查 | 世界边界与路径算法 |
| `PreCreatureSpawnEvent` | 自然生成预检 | 原始生成前提，监听器仍可取消或中止 |
| `ExperienceOrbMergeEvent` | 经验球尝试合并 | 原数量、合并条件和实际合并 |
| `SheepRegrowWoolEvent` | 羊进食后恢复羊毛 | 原有生长流程 |
| `EntityToggleSitEvent` | 熊猫坐下 | 原坐下状态变化，其他动物分支不改 |

每次读取 `HandlerList.getRegisteredListeners()` 的长度。哪怕仅有一个统计监听器，仍按原逻辑派发。启用农场寻路、生成热点或掉落合并统计会让相应分支失去部分收益。未缓存监听状态。绕过标准监听表观察事件构造的第三方工具可能感知差异。原版漏斗搬运、红石更新、区块刻、刷怪率与 AI 频率均未在此处降频。

## 对象哈希与列表查询

仅替换整个方法恰好等于 `Objects.hash(字段…)` 的已核对形状。先把字段读到局部变量，再从 1 开始逐项乘 31 加字段哈希，保留 null、NaN、正负零与溢出语义。即使某个引用字段的 hashCode 修改后续字段，这次运算也使用调用前读出的值。没有缓存对象哈希。覆盖的类随版本变化，见[全部位置](sites.md)。语义依据 [Java Objects](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Objects.html)。

铁傀儡感知、深睡判定、附魔槽位检查只替换直接的 `anyMatch`。保留原 lambda、捕获的槽位参数、比较顺序和短路规则。睡眠人数的 filter 和 count 仍由原方法执行。已知列表包括 ArrayList、Arrays.asList、部分 List.of、Guava 不可变列表和 fastutil ObjectArrayList。列表应在判断期间保持稳定。遇到其他实现会走原有 Stream。

## 指纹、计数与排错

- 内置清单核对完整类名、输入 SHA-256 和输出 SHA-256。初次加载时检查，未知输入或转换异常时返回原类。无动态附加或重转换接口。其他启动组件在之后再次改写的结果超出验证范围。
- `/pulse core` 报告提交的类、各组改写位置数和启动排除情况。实际运行时可能仍有类尚未加载。指纹跳过可以是跨版本同名类，也可能是第三方已修改。计数不等于执行次数或节省时间。
- 开启前后对比相同装置的红石更新顺序、流体扩散、保护插件取消行为、物品与经验数量。出现 VerifyError 或链接异常时移除启动参数重启。参见[验证结果](compatibility.md)、[实测方法](performance.md)和[常见问题](faq.md)。
