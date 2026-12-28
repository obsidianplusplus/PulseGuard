# 管理员命令、权限与面板
[简体中文](../zh-CN/commands.md) · [English](../en/commands.md)

7.1 增加了[200 个可调用算法和分项启用说明](compute.md)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

在游戏聊天中输入 `/pulse` 或完整别名 `/pulseguard`。服务器控制台通常省略开头的 `/`。不带子命令时显示 `status`。下表的 `<参数>` 为必填项，`[参数]` 为可选项，实际输入去掉括号。世界名、坐标和半径都要单独占一个参数。子命令不区分大小写，世界名建议用 Tab 补全。控制台可使用下文未注明“仅玩家”的命令。

## 权限与操作边界

| 权限 | 默认授予 | 授权范围 |
| --- | --- | --- |
| `pulseguard.admin` | `op` | 允许全部管理命令及其补全，包括精确坐标、报告、加载区块、自身传送、生成地形和修改装饰实体。只授予可信管理员。 |
| `pulseguard.network.bypass` | `false` | 跳过这个玩家的发送距离调节。需要单独授予。不会授予管理权限，也不影响世界模拟距离。 |

`observe` 约束自动干预。管理员主动下达的预生成、传送和装饰修改仍能执行，排除世界也可由命令直接访问。停用插件、重载和切换模式均不会撤销已经生成的地形或持久化的装饰修改。

## 日常状态、诊断与导出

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

Core 开关需在启动时设置。要排查寻路和碰撞问题，可在 `-jar` 之前并列使用 `-Dpulseguard.core.disable=path,collision,mob` 与 `-javaagent:PulseGuard-Core-7.0.0.jar`，重启后用 `/pulse core` 核对。`/pulse mode observe` 和 `/pulse reload` 均不会改变已加载的类。查看[十一个可排除组](config.md)及[安装步骤](core.md)。

## 查找热点与核实区块

| 命令 | 行为、默认值与限制 |
| --- | --- |
| `/pulse hot [kind]` | 列出事件次数最高的 10 个“世界、区块、种类”组合。取上一完整的 200 tick 窗，整窗为空才改用当前窗。省略种类则混排所有种类。 |
| `/pulse inspect` | 仅玩家。检查脚下区块内已加载实体的总数和前 8 类。全服共享 3 秒冷却。 |
| `/pulse inspect <world> <chunkX> <chunkZ>` | 也可由控制台执行。区块坐标为整数，绝对值最多 1875000。世界、区块、实体数据都必须已加载。不会为检查主动加载区块。 |

### hot 的九种筛选值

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

### 区块坐标与方块坐标

`inspect`、`hot` 和 `pregen` 使用区块 X/Z。把方块坐标除以 16 后向下取整。例如方块 `(-1, 70, 160)` 在区块 `(-1, 10)`。`travel` 使用整数方块坐标。`inspect`、`travel` 与启动预生成都先按已加载世界名查找，带冒号时还可尝试命名空间键，例如 `minecraft:overworld`。

```text
/pulse hot hopper
/pulse inspect world -1 10
```

## 模块明细与只读面板

| 命令 | 行为、默认值与限制 |
| --- | --- |
| `/pulse chunks` | 显示当前派发条件和最近 200 tick 的载入、新建、卸载统计。按新建数、载入数排序，最多显示 12 个世界，含压力分、建议额外降距及高压窗计数。 |
| `/pulse network` | 显示挂机、持续高延迟、接管、调整、冲突和错误。若有冲突，先核查其他视距插件。 |
| `/pulse farms` | 显示寻路、豁免、抑制、生成与繁殖限制及预算情况。前 5 个活跃分区按区块 X/Z 和方块 Y 范围定位，密度为估值。 |
| `/pulse machines` | 逐类列出累计事件、模拟超额、实际拦截、漏记与热点。每类一个热点，取本窗和上窗合计，位置为网格原点方块 X/Y/Z，另列网格边长和冷却。 |
| `/pulse drops` | 显示检查堆数、理论可减、实际已压缩、各来源贡献、超预算和不兼容事件、物品和经验球合并及取消。减少的是掉落堆数，物品总量保持不变。 |
| `/pulse panel` | 仅玩家。打开 36 格只读菜单，悬停预览，点击后下一 tick 重新检查权限、关窗并把最新明细发到聊天栏。点击不会开启模块。 |
| `/pulse watch` | 仅玩家。切换个人动作栏，预热后每 100 tick 刷新负载档位、平均值、P95、P99 和堆百分比。再次执行或退出游戏可关闭。 |

### 面板的十二个入口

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

## 切换模式与重载

| 命令 | 行为、默认值与限制 |
| --- | --- |
| `/pulse mode observe` | 临时停止自动干预，尝试还原仍由插件控制的世界参数和玩家发送距离。继续统计已启用模块。不会停止手动预生成。 |
| `/pulse mode adaptive` | 临时允许已启用的模块在满足条件时执行。不会自动开启配置里关闭的模块。 |
| `/pulse reload` | 重新读取并校验 `settings.yml`，成功后恢复配置中的模式，重建监听与采样，停止慢栈采样，取消进行中的对照测试，历史重新预热。预生成任务保留，预热期暂停新派发。校验失败保留运行中的旧配置。 |
| `/pulse profile` | 旧版迁移提示，只显示 settings.yml 和重载方法。没有切换作用，不计入 25 个在用的一级命令。 |

临时模式不会写入配置，重载或重启后失效。变更运行模式会取消正在录制的对照测试。希望长期保留设置时，修改 `settings.yml` 中的 `mode` 和所需单项，再执行 `/pulse reload` 并用 `/pulse status`、`/pulse worlds` 检查。

## 慢栈采样与前后对照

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

### 一次可复查的测量

固定地图、在线人数、玩家路线和机器产量。用 `/pulse mode observe` 后执行 `/pulse bench a 120`，等 `/pulse bench status` 显示 A 完成。然后只改变一项待测条件，待负载稳定后执行 `/pulse bench b`。B 完成后查看 `/pulse bench status` 和 `/pulse report`。若启用功能影响产量，把产量也记入结果。B 减 A 为负表示相应耗时或慢 tick 比例下降。至少交换顺序复测一次以检查缓存预热影响。

## 预生成任务的十一个操作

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

例如在 `/pulse pregen circle world 0 0 4` 完成后，使用 `/pulse pregen ring world 0 0 8 4` 只补外侧的 148 个目标。内圈缺口不会被检查，覆盖不确定时直接运行 `/pulse pregen circle world 0 0 8`。圆形和环形均可保存并恢复。见[范围计算与存档格式](chunks.md)。

### 等待、跳过与回退

`/pulse pregen region world 0 0 8` 是以区块 `(0, 0)` 为中心的示例。预热完成、处于正常档、均值不高于恢复线、P95 低于繁忙线、最近连续 40 个有效 tick 低于繁忙线、短时保护未触发且区块、堆与人数条件均通过时才会派发。世界卸载或范围超出新边界会终止任务。

生成请求串行在途，提交后有 4 tick 间隔。前瞻只并发查状态，进度按遍历顺序确认。规划阶段使用约 250 微秒软预算，每 tick 最多处理 8 个位置。状态查询失败或等到 100 tick 期限仍未完成时回退到加载检查与异步请求。已处理数包含跳过项，不能当作新生成区块数。

## 已有地形传送与装饰实体

| 命令 | 行为、默认值与限制 |
| --- | --- |
| `/pulse travel <world> <blockX> <feetY> <blockZ>` | 仅玩家，只传送自己。传入整数方块坐标，Y 是脚部高度。只申请读取已有区块。成功后站在目标方块中心，保持朝向。 |
| `/pulse decor preview` | 仅玩家。只读检查当前已加载区块内的盔甲架，列出符合条件、已持有标记、冲突与失败数。 |
| `/pulse decor freeze` | 仅玩家。对当前区块内合格且带 `pulse.static` 标签的静态盔甲架写入恢复标记，再关闭实体 tick。改动持久保存。记录世界与区块。 |
| `/pulse decor thaw` | 仅玩家。在当前区块恢复由本插件标记且 UUID 匹配的盔甲架。已恢复运行的只清标记。原标签已移除也可恢复，标记冲突则跳过。 |

### 为什么传送会被取消

例如 `/pulse travel world -1 70 160`。X/Z 必须在 `[-29999984, 29999984)` 内，目标中心留在世界边界内，Y 必须高于世界最低高度、低于世界最高高度减 1。脚部和头部必须为空气，下方为允许的稳定整块，例如石头、泥土或橡木木板。工具不会搜索附近替代落点。

每名玩家只能挂起一次传送，全服最多 32 个待传送请求。区块准备同时最多 32 个不同读取，同一目标最多 64 个等待者，超时 200 tick。等待时请保持位置。移动、换世界、重连、死亡、权限变化或目标卸载都会中止。最终检查还要求未乘坐、未载客、未睡眠、身高不超过 2 且宽度不超过 1 方块。

落脚点下方允许的全部方块包括 `STONE`、`GRANITE`、`DIORITE`、`ANDESITE`、`GRASS_BLOCK`、`DIRT`、`COARSE_DIRT`、`PODZOL`、`COBBLESTONE`、`STONE_BRICKS`、`SMOOTH_STONE`、`DEEPSLATE`、`COBBLED_DEEPSLATE`、`END_STONE`、`NETHERRACK`、`BLACKSTONE`、`OBSIDIAN`、`BRICKS`、`BEDROCK`、`OAK_PLANKS`、`SPRUCE_PLANKS`、`BIRCH_PLANKS`、`ACACIA_PLANKS`、`JUNGLE_PLANKS`、`DARK_OAK_PLANKS`、`MANGROVE_PLANKS`、`CHERRY_PLANKS`、`BAMBOO_PLANKS`、`WARPED_PLANKS`、`CRIMSON_PLANKS`、`PALE_OAK_PLANKS`。

### 装饰冻结前后的核对

仅给确定无需动画和逻辑更新的装饰盔甲架添加记分板标签 `pulse.static`。实体须有效、存活、持久、正在运行、为 Marker、无重力且无敌。乘坐、载客、拴绳、游泳、滑翔、移动、下落、燃烧或显示火焰、冻结、浸水、岩浆、气泡柱和药水效果都会排除。`preview` 后在原区块执行 `freeze`，移除插件前回到每个修改过的区块执行 `thaw`。复制实体造成的 UUID 冲突要单独核查。

## 服务器根目录的离线工具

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
