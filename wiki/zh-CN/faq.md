# 常见问题与卸载
[简体中文](../zh-CN/faq.md) · [English](../en/faq.md)

7.1 增加了[200 个可调用算法和分项启用说明](compute.md)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

先记录 Paper 构建号、Java 版本、插件版本和最近一次改动。保留首次出错时的完整堆栈。重复热加载可能隐藏原始错误。

## 安装后为什么没有明显变化

首次安装不会主动减少模拟量，也不会开图或冻结实体。Core 需要单独的启动参数，且只能优化已匹配并实际执行的路径。如果瓶颈在数据库、其他插件或网络，收益可能很小。按[验证指南](compatibility.md)分别对照。

## 启动失败或显示零个修改点

- 确认 Java 版本、文件名和工作目录。启动参数必须在 `-jar` 前。带空格的路径请引用整个参数。找不到 Core 文件时先移除该参数启动。
- `/pulse core` 未检测到组件时，核对启动日志及面板实际传入的参数。一些类要等世界载入或对应机制首次运行后才会加载。
- 指纹不符时保持原类，不要手工替换校验值。核对支持矩阵，确认没有重复代理。若出现 `VerifyError`、`ClassFormatError`、`LinkageError` 或奇怪的事件行为，去掉启动参数，重启后重测。

## 如何单独排查某组 Core 改动

在 `-jar` 前保留 `-javaagent:PulseGuard-Core-7.0.0.jar` 并加入 `-Dpulseguard.core.disable=path,collision,mob`，重启后用 `/pulse core` 核对 path、collision 和 mob 三组已排除。可用组名为 `ai`、`path`、`collision`、`hopper`、`wire`、`chunk`、`packet`、`mob`、`world`、`network`、`foundation`。复测时固定地图、插件和操作步骤，逐组缩小范围。

- 启动排除按整个类执行，可能连带减少同一类中的其他优化点。排除计数只在匹配的类实际加载后增加。即便排除全部 11 组，其他类仍可应用通用优化。
- 日志出现 `Unknown disabled group` 时，组名有误会使本次 Core 停用。修正拼写或移除 `-Dpulseguard.core.disable=…` 后重启。`/pulse reload` 与 `observe` 不会重新载入 JVM 启动组件。见[启动开关](config.md)。

## 原来的方案和指令去了哪里

只修改 `settings.yml`。`/pulse profile` 提供迁移提示。`/pulse mode observe` 是临时暂停，不会改写文件。控制台命令可省略斜线。没有权限时检查 `pulseguard.admin`，不要把精确坐标和管理权限开放给普通玩家。

## 为什么预生成在等待

先看 `/pulse pregen status` 和 `/pulse chunks`。检查预热、短时尖峰、在线人数、堆占用、区块压力和手动暂停。恢复进度后仍需 `/pulse pregen resume`。世界边界变小或加载失败会终止任务。不要直接编辑进度数字跳过缺口。

## 为什么半径相同，目标总数却不同

`/pulse pregen start world 0 0 8` 从中心向外覆盖 289 个方形目标。`/pulse pregen circle world 0 0 8` 只选圆盘内的 197 个目标。`/pulse pregen ring world 0 0 8 4` 把已覆盖的 49 个内圈目标也去掉，剩下 148 个。最后两个参数依次是外半径和已覆盖内半径，单位都是区块。内半径为 0 时排除中心区块。

`ring` 跳过内边界及全部内部区块。怀疑内圈有缺口时，重新执行 `circle`。Paper 生成依赖地形时可能写入范围外的区块。存档 `PG6D` 记录形状与连续完成进度，恢复后先查看 `/pulse pregen status`。详见[预生成与恢复](chunks.md)。

## 如何完整卸载

1. 停止预生成，导出需要的报告。用 `/pulse mode observe` 尝试还原距离，并检查 `/pulse worlds` 与 `/pulse network`。
2. 逐个前往曾冻结装饰的区块执行 `/pulse decor thaw`。解冻不依赖实体仍保留标签，但需要原实体与归属记录。
3. 正常停服，按[工具说明](tools.md)逐项撤回需要恢复的原生设置。移除 Core 的 `-javaagent` 与 `-Dpulseguard.core.disable=…` 参数后再将 Core 与插件移出。保留数据和日志备份。
4. 重启并验证。已经生成的地图、已写出的压缩格式和已取消过的事件不会自动回退。世界级恢复需使用原备份。

## 问题报告和隐私

附复现步骤、启用的开关、实际与预期行为、是否装 Core 以及禁用后的结果。分享前隐藏玩家身份、坐标、世界名、地址、令牌和安全配置。不要发送完整服务器目录。
