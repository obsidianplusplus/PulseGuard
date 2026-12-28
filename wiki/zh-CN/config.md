# 一份配置与升级迁移
[简体中文](../zh-CN/config.md) · [English](../en/config.md)

7.1 增加了[200 个可调用算法和分项启用说明](compute.md)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

7.0 的常规插件设置保存在 `plugins/PulseGuard/settings.yml`。无需选择运行方案。按需要启用文件中的独立功能，保存后执行 `/pulse reload`。插件命令的参数和字段名在中英文说明中相同。

7.0 新增四组。要排查所有涉及同一子系统的改动，先读[清单](directions.md)。例如旧的物品感知在 `ai`，新的完整邻居排名在 `mob`。同时排查可用 `-Dpulseguard.core.disable=ai,mob`。旧的整数编码在 `packet`，新视野差集在 `network`。禁用其中一组不会自动禁用另一组。

## 从旧版本升级

| 环境 | 首次加载的行为 |
|---|---|
| 新安装 | 创建带注释的 settings.yml。默认不改变距离、实体、物品和机器 |
| 1.0，仅有 config.yml | 沿用老的基本开关与统计，新增的网络、农场、掉落调节默认关闭 |
| 2.0 或 3.0，有两份旧配置 | 先展开旧版方案的实际参数，再把结果写入新文件。原文件保留 |
| 已有 settings.yml | 新文件优先，之后修改旧文件无效。新文件不能包含 profile |

升级前请在测试服备份整个插件目录。原先启用 dense 等干预时，迁移后这些设置仍可能影响玩法。只有 advanced.yml 而缺少 config.yml、旧方案拼写错误或配置校验失败时，请查看日志并恢复完整备份。切勿把旧版方案名当作新开关。旧 `/pulse profile` 仅提示迁移位置，不能再切换方案。

## 常用开关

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

## 圆形与环形预生成

形状由每次命令指定，无需添加 YAML 键。`/pulse pregen circle world 0 0 8` 检查半径 8 的完整圆盘。已确认内半径 4 覆盖完整时，`/pulse pregen ring world 0 0 8 4` 只检查外侧 148 个目标。内半径必须小于外半径。两者都使用区块坐标。见[坐标、形状与恢复](chunks.md)。

五种预生成方式都受以下条件约束，即便 `chunks.adaptive` 关闭也会检查。`observe` 下的手动任务仍可继续，用 `/pulse pregen pause` 明确暂停。

| 设置 | 默认值 | 何时暂停新请求 |
|---|---|---|
| `chunks.pregen-max-players` | 0 | 正数时在线人数超过上限，0 表示不检查人数 |
| `chunks.heap-percent` | 88 | 堆占用达到阈值 |
| `chunks.loads-per-window` | 1,800 | 本个 200 tick 窗口内受监测世界的累计加载数达到阈值 |
| `chunks.new-per-window` | 240 | 同一窗口累计新生成数达到阈值 |

负载预热、短时尖峰和持续区块压力也会暂停派发。用 `/pulse chunks` 确认原因，其他范围与校验规则见[设置速查](settings.md)。

## Core 的 11 个启动排除组

普通插件可独立运行。安装 [Core 7.0.0](core.md) 后，默认尝试全部匹配的优化。若要排查冲突，在现有启动命令的 `-jar` 前加入 `-Dpulseguard.core.disable=组名`。下面同时排除寻路、碰撞和交叉涉及这两类逻辑的 mob 组，多个组名用英文逗号连接。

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
| `mob` | [近邻感知、属性、碰撞、寻路与漏斗](mob7.md) |
| `world` | [世界生成、天光、区段、流体与结构](world7.md) |
| `network` | [视野追踪、发包、NBT 与标识符](network7.md)，与普通插件 `network.enabled` 独立 |
| `foundation` | [空间、文本、容器、计划刻、地图与权重](foundation7.md) |

- 命中排除组时保留**整个原始类**，同类中的其他改动也不输出。未命中的通用优化仍可运行。`chunk` 不会暂停手动预生成，`packet` 不会更改 `network.enabled`。
- 出现未知组名时，本次启动的 Core 停用。核对日志和 `/pulse core` 显示的排除组、保留原类数、指纹不符及异常数。
- 改变排除组需要完整重启。移除 `-Dpulseguard.core.disable=…` 可恢复默认行为。需要完全停用 Core 时，同时去掉 `-javaagent:PulseGuard-Core-7.0.0.jar`。插件重载和模式切换不会改变这些开关。

## 仅检查红石活动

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

## 临时暂停与回退

- `/pulse mode observe` 暂停自动干预并尝试归还视距，`/pulse mode adaptive` 恢复已配置的功能。它们不持久化。不能恢复先前取消过的事件。
- 重载重新预热、清空本轮统计、停止慢栈采样并取消未完成的对照轮次。尚在进行的预生成独立保留。无效的新配置会被拒绝。
- 停用 Core 需要移除对应 JVM 参数并重启。预生成、装饰编辑与离线设置需分别撤销或停止。见[卸载说明](faq.md)。
