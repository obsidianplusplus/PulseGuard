# PulseGuard 7.1.0 · 命令与配置手册

[简体中文](REFERENCE.md) · [English](REFERENCE.en.md)　/　[Wiki HTML](Wiki.html#zh-CN/commands) · [Wiki Markdown](wiki/zh-CN/commands.md)

[Paper 服务器性能优化](README.md) · [服主操作手册](OPERATIONS.md) · [底层原理与验证](TECHNICAL.md) · [200 项计算接口手册](COMPUTE.md) · [更新记录](CHANGELOG.md)

<a id="pg-toc"></a>

## 本文目录

1. [管理员命令、权限与面板](#pg-commands)
2. [settings.yml 全部配置项](#pg-settings)
3. [一份配置与升级迁移](#pg-config)

<a id="pg-commands"></a>

## 管理员命令、权限与面板

7.1 增加了[200 个可调用算法和分项启用说明](wiki/zh-CN/compute.md)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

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

Core 开关需在启动时设置。要排查寻路和碰撞问题，可在 `-jar` 之前并列使用 `-Dpulseguard.core.disable=path,collision,mob` 与 `-javaagent:PulseGuard-Core-7.0.0.jar`，重启后用 `/pulse core` 核对。`/pulse mode observe` 和 `/pulse reload` 均不会改变已加载的类。查看[十一个可排除组](#pg-config)及[安装步骤](wiki/zh-CN/core.md)。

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

例如在 `/pulse pregen circle world 0 0 4` 完成后，使用 `/pulse pregen ring world 0 0 8 4` 只补外侧的 148 个目标。内圈缺口不会被检查，覆盖不确定时直接运行 `/pulse pregen circle world 0 0 8`。圆形和环形均可保存并恢复。见[范围计算与存档格式](wiki/zh-CN/chunks.md)。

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

<a id="pg-config"></a>

## 一份配置与升级迁移

7.1 增加了[200 个可调用算法和分项启用说明](wiki/zh-CN/compute.md)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

7.0 的常规插件设置保存在 `plugins/PulseGuard/settings.yml`。无需选择运行方案。按需要启用文件中的独立功能，保存后执行 `/pulse reload`。插件命令的参数和字段名在中英文说明中相同。

7.0 新增四组。要排查所有涉及同一子系统的改动，先读[清单](wiki/zh-CN/directions.md)。例如旧的物品感知在 `ai`，新的完整邻居排名在 `mob`。同时排查可用 `-Dpulseguard.core.disable=ai,mob`。旧的整数编码在 `packet`，新视野差集在 `network`。禁用其中一组不会自动禁用另一组。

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

形状由每次命令指定，无需添加 YAML 键。`/pulse pregen circle world 0 0 8` 检查半径 8 的完整圆盘。已确认内半径 4 覆盖完整时，`/pulse pregen ring world 0 0 8 4` 只检查外侧 148 个目标。内半径必须小于外半径。两者都使用区块坐标。见[坐标、形状与恢复](wiki/zh-CN/chunks.md)。

五种预生成方式都受以下条件约束，即便 `chunks.adaptive` 关闭也会检查。`observe` 下的手动任务仍可继续，用 `/pulse pregen pause` 明确暂停。

| 设置 | 默认值 | 何时暂停新请求 |
|---|---|---|
| `chunks.pregen-max-players` | 0 | 正数时在线人数超过上限，0 表示不检查人数 |
| `chunks.heap-percent` | 88 | 堆占用达到阈值 |
| `chunks.loads-per-window` | 1,800 | 本个 200 tick 窗口内受监测世界的累计加载数达到阈值 |
| `chunks.new-per-window` | 240 | 同一窗口累计新生成数达到阈值 |

负载预热、短时尖峰和持续区块压力也会暂停派发。用 `/pulse chunks` 确认原因，其他范围与校验规则见[设置速查](#pg-settings)。

### Core 的 11 个启动排除组

普通插件可独立运行。安装 [Core 7.0.0](wiki/zh-CN/core.md) 后，默认尝试全部匹配的优化。若要排查冲突，在现有启动命令的 `-jar` 前加入 `-Dpulseguard.core.disable=组名`。下面同时排除寻路、碰撞和交叉涉及这两类逻辑的 mob 组，多个组名用英文逗号连接。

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
| `mob` | [近邻感知、属性、碰撞、寻路与漏斗](wiki/zh-CN/mob7.md) |
| `world` | [世界生成、天光、区段、流体与结构](wiki/zh-CN/world7.md) |
| `network` | [视野追踪、发包、NBT 与标识符](wiki/zh-CN/network7.md)，与普通插件 `network.enabled` 独立 |
| `foundation` | [空间、文本、容器、计划刻、地图与权重](wiki/zh-CN/foundation7.md) |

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
- 停用 Core 需要移除对应 JVM 参数并重启。预生成、装饰编辑与离线设置需分别撤销或停止。见[卸载说明](wiki/zh-CN/faq.md)。

[回到目录](#pg-toc) · [单页阅读](wiki/zh-CN/config.md)

---
