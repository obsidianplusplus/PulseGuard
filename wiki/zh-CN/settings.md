# settings.yml 全部配置项
[简体中文](../zh-CN/settings.md) · [English](../en/settings.md)

此表对应 `plugins/PulseGuard/settings.yml` 出厂值。路径中的点代表 YAML 嵌套层级。建议在原文件上改值，保留未使用模块的键，关闭的模块也会校验。用空格缩进，布尔和数字不加引号，机器动作 `'off'` 必须是字符串。范围两端均包含，开区间和严格不等式另作标明。时间为服务器 tick 时，只有在 20 TPS 下 20 tick 才约等于一秒。

## 文件与运行状态

启动优先读现有 `settings.yml`。只有文件不存在时才会创建默认文件或从旧 `config.yml` 和可选的 `advanced.yml` 迁移，原文件保留。只有 `advanced.yml` 而缺少对应的 `config.yml` 时无法迁移。迁移后不再读旧文件。先备份配置，再执行 `/pulse reload`。校验失败时，运行中的旧配置保留，首次启动失败则插件停用。已有文件不会自动补齐全部新键。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `mode` | `adaptive` | 文本 `adaptive, observe` | 启动和重载后的模式。`adaptive` 允许已开启的模块执行，`observe` 只做自动观测和估算。临时观察可用 `/pulse mode observe`。 |
| `excluded-worlds` | `[]` | 文本列表 | 区分大小写的非空世界名，`[]` 不排除。可写 `[world_event, world_build]` 让自动干预和热点跳过活动服地图。显式管理操作仍可访问。 |

## 负载判断与恢复

预热需要 200 个有效 tick，此后每 100 tick 重算最近 200 tick 的均值和第 95 百分位值 P95。连续达标才切换，每次只走一档。以下用 R、B、C 分别代表恢复、繁忙和严重阈值，必须满足 `0 < R < B < C ≤ 1000`，单位均为毫秒。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `load.recover-ms` | `32` | 数值 `(0,1000] ms` | R。繁忙时均值 ≤ R 且 P95 < B 才向正常恢复。预生成同样要求均值 ≤ R。过低会拖延恢复。 |
| `load.busy-ms` | `41` | 数值 `(0,1000] ms` | B。正常档升档须满足 P95 ≥ B，并且均值 ≥ B 或 P95 ≥ C。调低前先测平时的 P95。 |
| `load.critical-ms` | `52` | 数值 `(0,1000] ms` | C。繁忙档升档须满足 P95 ≥ C，并且均值 ≥ C 或 P95 ≥ 1.5 × C。严重时均值 < B 且 P95 < C 可降档。结合高峰期实测设定。 |
| `load.enter-checks` | `2` | 整数 `1…60` | 连续升档次数。提高可过滤短峰，也会延后世界调节。 |
| `load.exit-checks` | `4` | 整数 `1…120` | 连续降档次数。恢复时反复跳档可提高，数值过大使降距持续更久。 |

## 世界距离与刷怪频率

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

## 区块热点与严重过载保护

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

## 区块压力与预生成暂停条件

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

## 按玩家调节发送距离

只改变发送给客户端的区块范围。每次检查最多降低 2 个区块，同时受世界和客户端距离约束。已知的外部玩家覆盖、排除世界、豁免权限、飞行、滑翔和乘车均跳过。玩家不再符合条件时会尝试恢复。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `network.enabled` | `false` | 布尔 `true, false` | 启用玩家轮询和发送距离调整。已有逐玩家视距插件时先保持关闭。 |
| `network.idle-seconds` | `240` | 整数 `30…86400` | Paper 判定的闲置秒数达到阈值即进入挂机分支。所有负载档位有效，优先于延迟判定。按挂机规则设置。 |
| `network.idle-send` | `4` | 整数 `2…32` | 挂机发送距离上限，单位区块。值越小，恢复活动时可能需要补发更多区块。 |
| `network.high-ping-ms` | `220` | 整数 `50…5000` | 繁忙及严重档中，延迟达到阈值加 1 分，≤ 80% 阈值减 1 分，范围 0–5。达到 3 分生效，正常档延迟检查归零。结合跨区玩家调整。 |
| `network.high-ping-send` | `7` | 整数 `2…32` | 高延迟玩家发送距离上限，单位区块。目标是减少需要发送的区块，网络往返延迟仍可能不变。 |
| `network.batch` | `12` | 整数 `1…128` | 每 5 tick 最多检查的玩家数，同一玩家至少间隔 60 tick。大型服提高前先检查每批开销。 |

## 短时过载、异常记录与采样

前 200 tick 过后，短时过载窗口独立运行。命中时暂停预生成派发，并让事件上限、农场、机器和掉落模块按严重档判断。全局世界距离、刷怪间隔和玩家高延迟判断仍使用原负载档位。`observe` 下只记录和估算自动干预。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `diagnostics.burst-ms` | `125` | 整数 `0…2000` | 单次 tick 达到此毫秒数计一次命中。0 停用短时过载判断。避免低于平日常见耗时。 |
| `diagnostics.burst-ticks` | `8` | 整数 `3…20` | 滚动 20 tick 内需要的命中数，无需连续。短峰误触时提高。 |
| `diagnostics.burst-hold` | `80` | 整数 `10…600` | 命中数回落后维持保护的 tick 数。较长时间可减少反复触发，也会延迟生成恢复。 |
| `diagnostics.spike-ms` | `120` | 整数 `50…10000` | 达到此毫秒数记录慢峰。100 tick 内集中记录同组峰值。仅用于诊断，按可感知卡顿设定。 |
| `diagnostics.trace-after-ms` | `75` | 整数 `50…2000` | 手动 `/pulse trace start` 时，主线程本 tick 运行到该毫秒数才有资格采栈。减小会增加采样机会和开销。 |
| `diagnostics.log-alerts` | `true` | 布尔 `true, false` | 全局负载档位切换时写日志。排查结束可关，仍能查看异常记录。 |

## 农场活动密度与寻路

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

## 机器局部预算

每个已启用的类别按世界和三维网格独立使用令牌桶。`side` 是网格边长，单位方块。`rate` 是每 20 tick 补回的次数，按已过去的 tick 折算。`burst` 是满桶最多可立即放行的次数。每次消耗一个令牌。相邻机器落在同格时共享额度。`machines` 和各类别下的未知键会导致校验失败。

`'off'` 关闭该类。`observe` 计算超额但放行。`critical` 仅严重时允许取消，`busy` 在繁忙和严重两档都允许取消。实际取消还要求全局 `adaptive`。红石、漏斗、流体只支持关闭或观测。查看 `/pulse machines` 时应分别检查超额次数和实际拦截次数。

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.capacity` | `1024` | 整数 `64, 128, 256, 512, 1024, 2048, 4096, 8192` | 每个启用类别的独立槽位数。仅允许 2 的幂。四个候选槽均被占用时新坐标漏记并放行。漏记高时再增容。 |
| `machines.cooldown-ticks` | `20` | 整数 `1…100` | 同格 20 tick 内超额 3 次触发基础冷却。复发可按 2、4、8 倍延长，冷却结束后满 100 tick 重置倍率。时序敏感场景先用观察。 |

### 活塞

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.piston.action` | `'off'` | 文本 `'off', observe, critical, busy` | 仅处理伸出。取消可能破坏时序，红石机械建议先测完整循环。 |
| `machines.piston.side` | `8` | 整数 `1, 2, 4, 8, 16` | 活塞网格边长。按布局选边长以隔离相邻活塞组。 |
| `machines.piston.rate` | `12` | 整数 `1…100000` | 每格每 20 tick 补充次数。按完整伸缩周期中的伸出次数校准。 |
| `machines.piston.burst` | `18` | 整数 `1…100000` | 每格满额时的突发容量。为同一时刻多活塞联动预留余量。 |

### 发射动作

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.dispenser.action` | `'off'` | 文本 `'off', observe, critical, busy` | 在 `BlockPreDispenseEvent` 阶段处理，范围比烟花限制更广。测试物品消耗和触发顺序。 |
| `machines.dispenser.side` | `8` | 整数 `1, 2, 4, 8, 16` | 发射动作网格边长。按布局选边长以隔离相邻发射阵列。 |
| `machines.dispenser.rate` | `16` | 整数 `1…100000` | 每格每 20 tick 补充次数。按连续发射频率校准。 |
| `machines.dispenser.burst` | `24` | 整数 `1…100000` | 每格满额时的突发容量。为多台同步触发预留余量。 |

### 音符盒

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.note.action` | `'off'` | 文本 `'off', observe, critical, busy` | 针对音符播放事件。取消会漏音，音乐电路宜只观测。 |
| `machines.note.side` | `16` | 整数 `1, 2, 4, 8, 16` | 音符盒网格边长。按布局选边长以分开不同乐段的装置。 |
| `machines.note.rate` | `48` | 整数 `1…100000` | 每格每 20 tick 补充次数。按持续节拍密度校准。 |
| `machines.note.burst` | `96` | 整数 `1…100000` | 每格满额时的突发容量。为和弦与叠音预留余量。 |

### 钟

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.bell.action` | `'off'` | 文本 `'off', observe, critical, busy` | 只计无触发实体的敲钟。取消可能改变村庄响应，先观察。 |
| `machines.bell.side` | `1` | 整数 `1, 2, 4, 8, 16` | 钟网格边长。按布局选边长以逐钟计量。 |
| `machines.bell.rate` | `6` | 整数 `1…100000` | 每格每 20 tick 补充次数。按日常无实体敲钟次数校准。 |
| `machines.bell.burst` | `12` | 整数 `1…100000` | 每格满额时的突发容量。为多钟同响预留余量。 |

### 红石信号

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.redstone.action` | `'off'` | 文本 `'off', observe` | 仅观测电流值变化，保留原信号。排查高频时钟时启用。 |
| `machines.redstone.side` | `1` | 整数 `1, 2, 4, 8, 16` | 红石信号网格边长。按布局选边长以定位单个信号源。 |
| `machines.redstone.rate` | `24` | 整数 `1…100000` | 每格每 20 tick 模拟补充次数。按每轮时钟跳变数校准。 |
| `machines.redstone.burst` | `32` | 整数 `1…100000` | 每格满额时的模拟突发容量。为同 tick 连续信号变化预留余量。 |

### 漏斗

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.hopper.action` | `'off'` | 文本 `'off', observe` | 仅观测库存查找，无法据此推断成功搬运量。建议短期定位。 |
| `machines.hopper.side` | `8` | 整数 `1, 2, 4, 8, 16` | 漏斗网格边长。按布局选边长以按漏斗阵列分组。 |
| `machines.hopper.rate` | `250` | 整数 `1…100000` | 每格每 20 tick 模拟补充次数。按持续查找次数校准。 |
| `machines.hopper.burst` | `500` | 整数 `1…100000` | 每格满额时的模拟突发容量。为整排同时查找预留余量。 |

### 流体

| 配置路径 | 默认值 | 类型和范围 | 作用、影响与建议 |
| --- | --- | --- | --- |
| `machines.fluid.action` | `'off'` | 文本 `'off', observe` | 仅观测水或熔岩流动的起始方块。保留流动，排查时再启用。 |
| `machines.fluid.side` | `8` | 整数 `1, 2, 4, 8, 16` | 流体网格边长。按布局选边长以区分相邻水道。 |
| `machines.fluid.rate` | `140` | 整数 `1…100000` | 每格每 20 tick 模拟补充次数。按连续流动事件数校准。 |
| `machines.fluid.burst` | `280` | 整数 `1…100000` | 每格满额时的模拟突发容量。为放水时的集中更新预留余量。 |

## 同一事件内合并掉落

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

### 掉落合批的完整白名单

以下是代码内置的匹配条件，无法通过 `limits.mob-types` 修改。每次还会检查堆栈能否完全放进前面已有的同类堆栈。例如同一次普通掉落中有三堆各 40 件且上限 64，第三堆可以分给前两堆，结果为 64 和 56。已有自定义物品、满堆和不匹配的物品保持原样。

| 检查对象 | 允许值 |
| --- | --- |
| 死亡生物 | `ZOMBIE`, `HUSK`, `DROWNED`, `SKELETON`, `STRAY`, `BOGGED`, `SPIDER`, `CAVE_SPIDER`, `CREEPER`, `SLIME`, `MAGMA_CUBE`, `BLAZE`, `ENDERMAN`, `WITCH`, `GUARDIAN`, `ZOMBIFIED_PIGLIN`, `CHICKEN`, `COW`, `PIG`, `SHEEP`, `RABBIT`, `COD`, `SALMON`, `SQUID`, `GLOW_SQUID` |
| 死亡掉落 | `ROTTEN_FLESH`, `BONE`, `ARROW`, `GUNPOWDER`, `STRING`, `SPIDER_EYE`, `SLIME_BALL`, `MAGMA_CREAM`, `BLAZE_ROD`, `ENDER_PEARL`, `REDSTONE`, `GLOWSTONE_DUST`, `GLASS_BOTTLE`, `STICK`, `SUGAR`, `GOLD_NUGGET`, `PRISMARINE_SHARD`, `PRISMARINE_CRYSTALS`, `FEATHER`, `LEATHER`, `RABBIT_HIDE`, `BEEF`, `COOKED_BEEF`, `PORKCHOP`, `COOKED_PORKCHOP`, `MUTTON`, `COOKED_MUTTON`, `CHICKEN`, `COOKED_CHICKEN`, `RABBIT`, `COOKED_RABBIT`, `COD`, `COOKED_COD`, `SALMON`, `COOKED_SALMON`, `INK_SAC`, `GLOW_INK_SAC` |
| 方块来源，另含所有以 `_ORE` 结尾的方块 | `WHEAT`, `CARROTS`, `POTATOES`, `BEETROOTS`, `NETHER_WART`, `COCOA`, `MELON`, `GLOWSTONE`, `SEA_LANTERN`, `CLAY`, `AMETHYST_CLUSTER`, `GRAVEL`, `BOOKSHELF`, `NETHER_GOLD_ORE`, `NETHER_QUARTZ_ORE`, `GILDED_BLACKSTONE` |
| 方块掉落 | `WHEAT`, `WHEAT_SEEDS`, `CARROT`, `POTATO`, `BEETROOT`, `BEETROOT_SEEDS`, `NETHER_WART`, `COCOA_BEANS`, `MELON_SLICE`, `GLOWSTONE_DUST`, `PRISMARINE_CRYSTALS`, `CLAY_BALL`, `AMETHYST_SHARD`, `FLINT`, `BOOK`, `GOLD_NUGGET`, `QUARTZ`, `REDSTONE`, `LAPIS_LAZULI`, `COAL`, `DIAMOND`, `EMERALD`, `RAW_COPPER`, `RAW_IRON`, `RAW_GOLD` |
| 手动采摘，自甜浆果丛或洞穴藤蔓 | `SWEET_BERRIES`, `GLOW_BERRIES` |
| 玩家或发射器为羊剪毛 | 材料名以 `_WOOL` 结尾 |
