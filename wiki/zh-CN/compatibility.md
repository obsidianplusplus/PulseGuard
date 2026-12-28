# 兼容性与验证
[简体中文](../zh-CN/compatibility.md) · [English](../en/compatibility.md)

7.1 增加了[200 个可调用算法和分项启用说明](compute.md)。服务默认关闭。只使用原版 7.0 功能无需开启此服务。

PulseGuard 7.1.0 用 JDK 25 构建，目标字节码版本为 Java 21。按 [Paper 运行要求](https://docs.papermc.io/paper/getting-started/)，1.21.11 推荐 Java 21，表中的 26.x 使用 Java 25。主插件没有必需的前置插件。可选 [Core](core.md) 内含独立命名空间的 ASM 9.9.1。

## 实际核对的构建

| 编号 | Paper 构建 | 目标类 | 既有位置 | 本次位置 | 全部位置 | 额外跳过类 |
|---|---|---|---|---|---|---|
| A | [1.21.11 #133](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/133) stable | 139 | 120 | 65 | 185 | 1 |
| B | [26.1.1 #29](https://fill.papermc.io/v3/projects/paper/versions/26.1.1/builds/29) alpha | 139 | 120 | 65 | 185 | 1 |
| C | [26.1.2 #74](https://fill.papermc.io/v3/projects/paper/versions/26.1.2/builds/74) stable | 139 | 120 | 65 | 185 | 1 |
| D | [26.2 #135](https://fill.papermc.io/v3/projects/paper/versions/26.2/builds/135) stable | 140 | 121 | 65 | 186 | 0 |
| E | [26.3 #278](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/278) stable | 142 | 123 | 66 | 189 | 1 |
| F | [26.4 #71](https://fill.papermc.io/v3/projects/paper/versions/26.4/builds/71) alpha | 143 | 126 | 67 | 193 | 1 |
| G | [26.4.1 #74](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/74) alpha | 143 | 126 | 67 | 193 | 1 |
| H | [26.4.1 #90](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/90) beta | 143 | 126 | 67 | 193 | 1 |

点击版本号可查看 Paper 构建元数据。G 和 H 同属 26.4.1，分属 alpha 与 beta。每行记录一次完整的离线检查，未排除任何组。通用位置包括枚举、水平遍历、事件、对象哈希和短路查询。合计按代码替换位置计数。详见[逐方法清单](sites.md)。

## 十一个可排除组

下表列出每个构建可改写的位置，组内有多少种机制见[新增清单](directions.md)。前七组沿用 6.0。每次只需排除要定位的组，见 [Core 设置](core.md)。

| 组 | 每版位置 | 对应操作与说明 |
|---|---|---|
| `ai` | 2 | [实体决策](brainpaths.md)中的活动条件检查和最近物品选择 |
| `path` | 1 | [路径回溯](brainpaths.md)时组装节点 |
| `collision` | 3 | [碰撞](collision.md)中的射线裁剪、布尔扫掠和最近点 |
| `hopper` | 2 | [漏斗](hopperwire.md)槽位状态与接收方冷却检查 |
| `wire` | 2 | [红石粉](hopperwire.md)连接和相邻导电检查 |
| `chunk` | 2 | [区块存储](networkio.md)位解包和调色板重编码 |
| `packet` | 4 | [网络写入](networkio.md)的可变长整数、长度计算和固定位集 |
| `mob` | 14 | [实体与寻路](mob7.md) |
| `world` | 11–12 | [世界与光照](world7.md) |
| `network` | 19–20 | [追踪与协议](network7.md) |
| `foundation` | 21 | [基础与调度](foundation7.md) |

## 如何理解验证结果

- 主插件用八套 Paper API 独立编译，每套生成的 139 个类均与发布 JAR 逐一匹配。34 组共 244 项 JUnit 测试通过。覆盖配置迁移、监听器重载、事件取消、权限、区块调度与字节码改写等场景。
- 用 JDK 25 加载实际 Core 与每个构建的 Paper 类，再解析目标类的声明方法。A 另用 Java 21 复核。每行成功链接的类数与目标类数一致，转换错误和缺失依赖均为 0。
- A–C 额外加载的 `Vec2` 没有后续版本的 `hashCode` 方法，E–H 额外加载的 `Feature` 缺少早期版本的目标循环。这些类都在对应目标清单之外，按指纹保留原类。D 没有额外跳过。
- A 和 H 各自对照了原始与启用 Core 的 JVM 输出。每版 `GeometryProbe` 检查 100,000 组几何输入。`CodecProbe` 检查 600,022 次整数编码、513 个固定位集、320 组压缩数组及 8 组各 4,096 项调色板映射。两项实验在各自版本内的输出摘要分别一致。复测步骤见[碰撞](collision.md)与[编解码](networkio.md)。
- 7.0 的 A、H 还分别运行了 `FoundationProbe`、`ProbeWorld`、`MobProbe` 与 `NetworkProbe`。按同版原始类和启用代理后的结果核对。部分测试在内存中模拟状态，范围见[性能实验](performance.md)。
- 以上检查未启动 Paper 主程序，也未模拟多人负载。B–G 完成了链接检查，表中的两端样本实验仅覆盖 A 与 H。

## 部署后核对与回退

1. 记录 `/version` 的完整 Paper 构建号。先在相同的世界副本、插件组合和 JVM 配置下，分别测试原始服务端、仅主插件、主插件加 Core。每轮重启预热，再重放同一条操作路线，交替测试顺序。
2. 执行 `/pulse core`。类按需加载，数字可能低于离线表。排除组时保留整个原始类，相关通用改写也会减少。遇到意外跳过或错误时先保存启动日志和构建号，再按[安装说明](core.md)停服移除代理参数、重新启动。
3. 用 [Paper spark](https://docs.papermc.io/paper/profiling/) 记录热点，结合分配率、GC、平均与 P99 MSPT 对照[性能实验](performance.md)。在相近玩家数下验证寻路终点、碰撞边界、漏斗到货刻、活塞次序、区块内容、客户端解码和事件取消。20 TPS 仍可能对应不同的每刻成本。

## 范围限制

未列出的历史构建和后续构建需单独验证。Folia 不受支持。修改过核心类的服务端分支、其他字节码代理、第三方生成器和各种保护插件的组合仍需在副本中测试。即使 Core 匹配为零，主插件也可以独立工作。
