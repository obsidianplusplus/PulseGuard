# 原生配置、区域文件抽样与静态装饰
[简体中文](../zh-CN/tools.md) · [English](../en/tools.md)

PulseGuard 7.1.0 可在宿主机上预览九项原生设置、逐项应用或回退，也能只读抽样区域文件。游戏内的装饰命令只处理管理员当前区块中的盔甲架。应用原生设置、冻结和解冻都会留下持久变更，切换观察模式或移走 JAR 不会自动撤销。建议先备份配置和世界。

## 离线配置工具

### 预览和应用

在包含 `server.properties` 和 `config` 目录的**服务端根目录**打开终端。使用服务端所属账户和相同的 Java 环境。以下命令按原始 JAR 文件名编写。游戏内 `/pulse engine` 只显示帮助和区块状态接口能力。

```sh
java -jar plugins/PulseGuard-7.1.0.jar plan
```

`plan` 只读。核对文件、设置项、当前值和建议值。如果目标已经符合或有自定义值，就保持原样。先测量当前开销，再选择一项进行对比。

下例适用于区块压缩占用较高、存储有余量且地图工具支持 LZ4 的服务器。**先正常停服并确认面板不会自动重启。** `--offline` 表示操作者已确认停服，工具不会代为停服或检测正在运行的实例。

```sh
java -jar plugins/PulseGuard-7.1.0.jar apply lz4 --offline
```

再次运行 `plan` 并检查文件差异，启动后复现相同操作，比较 CPU、磁盘占用和保存延迟。应用其他选项时替换 `lz4` 即可。每次只改一项，便于判断哪一项产生了收益。

### 九项允许的变更

| 选项 | 文件和字段 | 唯一允许的变更 | 作用与代价 |
|---|---|---|---|
| `lz4` | `server.properties` 的 `region-file-compression` | `deflate → lz4` | 降低新写入或更新区块的压缩与解压 CPU 成本，通常需要更多磁盘空间。先确认备份和编辑工具能读取该格式 |
| `explosions` | `config/paper-world-defaults.yml` 的 `environment.optimize-explosions` | `false → true` | 复用爆炸过程中的实体查询。复制世界后验证 TNT 连锁、瞬时方块变化与保护插件。单世界配置可以覆盖默认值 |
| `cache` | `config/paper-global.yml` 的 `misc.region-file-cache-size` | `256 → 512` | 频繁跨区域访问时可减少反复开关文件，可能增加常驻内存和文件句柄。先核对系统配额 |
| `send` | `config/paper-global.yml` 的 `chunk-loading-advanced.auto-config-send-distance` | `false → true` | 客户端视距低于服务端发送距离时，减少额外区块发送。已经启用时无须操作 |
| `transport` | `server.properties` 的 `use-native-transport` | `false → true` | 在受支持的平台使用原生网络传输，主要适用于 Linux。已开启或平台不支持时不要预期额外提升 |
| `threshold` | `server.properties` 的 `network-compression-threshold` | `256 → 512` | 原本达到 256 字节但不足 512 字节的数据包不再压缩。适合这类包很多且压缩占 CPU 的服务器。流量可能增加 |
| `compression` | `config/paper-global.yml` 的 `misc.compression-level` | `default → 1` | 对达到压缩阈值的网络包使用显式低压缩级别。实际成本取决于压缩实现和原默认值。检查 CPU 与出站带宽 |
| `palette` | `config/paper-global.yml` 的 `misc.use-map-color-cache`，旧版为 `bukkit.yml` 的 `settings.use-map-color-cache` | `false → true` | 用 RGB 到地图调色板的查表结果减少重复颜色匹配。适合大量调用地图颜色匹配接口的图片插件。需要额外内存和缓存构建时间 |
| `usercache` | `config/paper-global.yml` 的 `players.save-user-cache-on-stop-only`，旧版为 `spigot.yml` 的 `settings.save-user-cache-on-stop-only` | `false → true` | 将玩家名和 UUID 缓存的常规写入推迟至正常停服，减少频繁更新时的文件写入。崩溃或强制终止可能丢失新增缓存 |

### 按工作负载验证效果

- **发送与压缩**。`send` 减少不必要的区块发送，不调整模拟距离。`transport` 影响底层网络传输。`threshold` 决定哪些包参与压缩，`compression` 影响需要压缩的包。两项都不改区域文件。用相同的玩家数、客户端视距和飞行路线比较网络线程 CPU、每秒出站字节和延迟。代理到玩家是另一段连接，需分别观察。带宽紧张时先保留原值。
- **压缩级别的版本差异**。在核对的两个版本中，连接初始化将 `default` 对应的 `-1` 交给底层压缩实现。不同实现对默认值的处理可能不同。不要把它与 `network-compression-threshold=-1` 混淆，后者关闭网络包压缩，此时调整压缩级别无益。工具会保留自定义阈值。若级别 1 没有降低 CPU、增加了流量或导致代理异常，停服后执行 `undo compression --offline`。
- **地图颜色匹配**。调用 Paper 的颜色匹配接口时，缓存可按 24 位 RGB 直接查找最接近的地图色。查找表本身约 16 MiB，另有加载、构建和写缓存的成本。比较同一组图片第一次和后续渲染的耗时与堆占用。插件已有调色板索引或自行匹配颜色时通常用不到这项。回退不会替你清理已生成的缓存文件。
- **玩家名缓存**。`usercache` 适合 `usercache.json` 更新写入确实频繁的服。比较相同批次玩家登录、名称查询和正常停服时的文件写入次数及停服用时。异常退出后可能需要重新查询玩家资料。该设置不修改玩家存档、权限、白名单或认证规则。撤销只恢复今后的保存时机，不能找回已丢失的缓存。
- **区块读写和爆炸**。`lz4` 在新写入或更新后才逐渐影响读取成本。`cache` 缓存打开的区域文件，不会让所有相关区块常驻。分别记录重复跑图后的保存耗时、磁盘增长、句柄数和常驻内存。`explosions` 应在副本中对比同一 TNT 布局的耗时、伤害和方块结果。出现机制差异就回退。

### 如何选择新旧配置位置

已对照 Paper 1.21.11 构建 133 与 26.4.1 构建 90 的配置实现。`palette` 和 `usercache` 在这两个版本使用不同位置。工具读取已有的 `config/paper-global.yml` 来定位字段。发现新字段时优先选用全局配置，若已出现新版顶层 `players` 节而目标键缺失，就拒绝修改。旧结构才查找对应的 Bukkit 或 Spigot 文件。注释里提到同名键也可能导致保守跳过。不要在多个文件中补写同一字段。

这两项的回退记录绑定当时的文件和配置节。若计划恢复旧值，请在升级或迁移配置前回退。迁移后若原有记录与新位置不符，工具会拒绝操作。请用备份对照实际生效的配置，不要改写回退记录来绕过检查。

### 回退和故障处理

需要恢复原值时，重新停服，在相同服务器根目录使用对应选项。

```sh
java -jar plugins/PulseGuard-7.1.0.jar undo lz4 --offline
```

- 每次应用会在根目录创建 `.pulseguard-选项名.undo`，保存字段标识、前后值和原文件摘要。回退时检查该项记录格式和当前字段，保留其他字段的后续编辑。记录不能恢复整个文件，也无法识别同一字段先被改动又被改回的情况。不要跨服务器复制记录。
- **撤销 LZ4 只影响之后的写入。** 更改配置或恢复旧值都不会自动重压整张地图。旧格式和新格式的区块可能同时存在。
- 工具只接受预定位置上不超过 2 MiB 的普通 UTF-8 文件和唯一的已有字段。使用标准两空格 YAML 缩进或普通单行属性。缺失键、重复键、链接文件、复杂语法、自定义值或已存在的回退记录可能使操作被拒绝。不要为了通过检查删除自定义配置。
- 工具先写入同目录临时文件，校验内容并复核原文件是否改变，再原子替换。文件系统不支持原子移动或权限不匹配时应保留原始备份并检查错误。替换后复核文件权限、扩展属性和实际生效值。

## 只读区域文件抽样

**P04 文件头访问顺序**　复用位置表，按物理扇区检查记录头和重叠区间。用 1,000 份合成位置表与旧算法对照，包括重叠、越界和外置标记。只改善离线检查，不计入服务端优化数量。

在停服后的服务端根目录运行。选择一个真实存在的目录，不同世界与版本的存档结构可能不同。下列路径是两种示例，含空格的路径加引号。

```sh
java -jar plugins/PulseGuard-7.1.0.jar regions world/region --offline
java -jar plugins/PulseGuard-7.1.0.jar regions "world/dimensions/minecraft/overworld/region" --offline
```

- **范围**。接受根目录内最多 12 层、以 `region`、`entities` 或 `poi` 结尾的相对目录，分别对应地形、实体和兴趣点。禁止绝对路径、`.`、`..` 和链接路径。按文件系统枚举顺序检查最多 4096 个目录项、64 个形如 `r.-1.2.mca` 的候选文件。单文件上限 512 MiB。跳过的候选也占名额。不递归，也不自动切换世界。
- **读取方式**。读取每个文件的 4096 字节位置表，按位置查阅每条记录开头的 5 个字节。每个区域最多 1024 条记录。只统计头部，不解压 NBT、不加载区块、不读取外置 `.mcc` 内容、不写文件。偏移越界、扇区重叠、长度矛盾或读取期间检测到变化时，整份文件排除。文件过大、链接、非普通文件及读取异常也会跳过。
- **读懂输出**。记录总数含外部引用。内部记录分为 GZip、Deflate、原始、LZ4、自定义或未知。内部负载字节不含长度、编码标记、填充和外部文件。有效区域文件字节包含文件头和填充。未引用扇区数乘以 4096 是样本内未被位置表使用的字节数，后续保存可能复用，不代表可以直接回收的容量。
- **实际决策**。同一目录存在 Deflate 与 LZ4 通常可由分批改写解释。若 Deflate 仍多且采样分析显示压缩 CPU 较高，再考虑单独对照测试 `lz4`。若文件打开和关闭才是热点，结合句柄余量测试 `cache`。样本不能推算全图收益。遇到异常先检查停服状态、目录和备份。本命令不验证 NBT 完整性，也不修复或整理存档。

## 静态装饰

**P05 同格检测复用**　预览和冻结时，只在本次同步命令内用 32 个槽记录当前世界、当前区块中精确方块坐标的气泡柱结果。冲突或跨界重新读取，遇到异常后退回逐架查询。解冻不建表。128 个模拟盔甲架交错占用 4 个位置时，气泡柱检查从 128 次降为 4 次。64 架仍符合资格。没有减少其他实体状态检查，离散布置的命中率可能很低。

### 选择并预览

只选择自己维护、长期静止、不参与动画或玩法的展示盔甲架。由拥有 `pulseguard.admin` 权限的玩家到现场执行。原版 `/tag` 另需相应权限。先记录世界和区块坐标，将下面的占位符替换为核对过的单个实体 UUID。

```text
/tag <UUID> add pulse.static
/pulse decor preview
```

预览检查所在的一个已加载且实体就绪的区块，显示符合条件数、已持有标记数、冲突和失败数，不改实体。`pulse.static` 区分大小写。合格盔甲架必须有效、存活、可持久化、正在 tick，具有 marker 和无敌属性、关闭重力，且完全静止。

骑乘、载客、被牵引、下落、游泳、滑翔、着火或有视觉火焰、冰冻计时、水中、熔岩中、气泡柱内或带药水效果的盔甲架会被跳过。不要为通过检查临时改造载具、NPC、机关或其他插件管理的模型。

### 冻结和解冻

确认数量后执行 `/pulse decor freeze`。该命令会再次检查当前区块内**所有符合条件**的盔甲架。插件把每个实体自己的 UUID 写入持久键 `pulseguard:decor_tick_v1`，然后调用 Paper 的 `setCanTick(false)`。这可以省去大部分常规 tick，装备更新和死亡处理仍可能发生，客户端也仍会渲染实体。

**卸载插件或改变装饰用途前，到每个处理过的区块执行解冻并检查结果。**

```text
/pulse decor thaw
/pulse decor preview
```

恢复只认本插件保存且 UUID 匹配的标记。即使原标签已移除或实体属性改变，仍可解冻。如果实体被移动，前往其新位置。确认插件持有数、冲突数和失败数均为零，然后按需用 `/tag <UUID> remove pulse.static` 移除标签。

第三方停用且无本插件归属标记的实体不会被接管。若 UUID 不一致、归属键类型错误或其他插件也在控制 tick，请先核对备份和第三方设置。解冻将 tick 显式设为 `true`，公开接口没有清除该覆盖并重新继承世界默认值的操作。

## 参考资料

- [Mojang 的区域文件压缩说明](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-20-5)解释 LZ4 的存储代价和已有区块的处理。
- Paper 的[服务器属性](https://docs.papermc.io/paper/reference/server-properties/)、[全局配置](https://docs.papermc.io/paper/reference/global-configuration/)和[世界配置](https://docs.papermc.io/paper/reference/world-configuration/)列出对应字段。以实际安装版本的配置为准。
- [Bukkit 配置](https://docs.papermc.io/paper/reference/bukkit-configuration/)和 [Spigot 配置](https://docs.papermc.io/paper/reference/spigot-configuration/)解释旧版地图颜色、玩家名缓存字段。[Paper 全局配置源码](https://github.com/PaperMC/Paper/blob/main/paper-server/src/main/java/io/papermc/paper/configuration/GlobalConfiguration.java)可以核对新版本字段，主分支会变化。
- [区域文件格式说明](https://minecraft.wiki/w/Region_file_format)介绍位置表、扇区和外部引用。
- [Paper ArmorStand 接口](https://jd.papermc.io/paper/1.21.11/org/bukkit/entity/ArmorStand.html)提供 `canTick` 与 `setCanTick`。

[返回首页](home.md) · [插件配置](config.md) · [核心优化](core.md)
