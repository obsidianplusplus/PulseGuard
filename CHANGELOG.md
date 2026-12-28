# PulseGuard 7.1.0 · 更新记录

[简体中文](CHANGELOG.md) · [English](CHANGELOG.en.md)　/　[Wiki HTML](Wiki.html#zh-CN/changelog) · [Wiki Markdown](wiki/zh-CN/changelog.md)

[Paper 服务器性能优化](README.md) · [命令与配置手册](REFERENCE.md) · [服主操作手册](OPERATIONS.md) · [底层原理与验证](TECHNICAL.md) · [200 项计算接口手册](COMPUTE.md)

<a id="pg-changelog"></a>

## 版本更新与升级检查

### 7.1.0

- [200 个计算接口](wiki/zh-CN/compute.md)通过主插件的服务提供。全部默认关闭。示例命令显式使用四个，其余按调用方接入。普通插件无需新增配置。保留旧的 Core 7.0.0 及其启动参数。
- 新增独立验证器和只读示例。只有主插件放入 plugins。更新验证参数后重启，不使用接口时移除对应参数即可。

#### 7.0 的升级说明

7.0.0 保留 4.x–6.x 的单文件配置与命令。原有干预开关不会因为升级被重置。请保留旧 JAR、旧启动命令和配置备份，先在世界副本验收。

### 7.0.0

- 增加[51 项服务端优化](wiki/zh-CN/directions.md)。八个构建各支持 50 或 51 项。主插件包含 P01–P03、P05 和 P06，离线 P04 和八项条件改写另列。未增加配置方案和常驻统计任务。
- [实体与寻路](wiki/zh-CN/mob7.md) 13 项，[世界与区段](wiki/zh-CN/world7.md) 9 项，[发包与编码](wiki/zh-CN/network7.md) 12 项，[基础算法](wiki/zh-CN/foundation7.md) 12 项。四个新组可独立排除。
- 同步升级插件与 Core，保留 `settings.yml` 和旧断点。先在同一份世界副本检查视野边缘、地图渲染、实体行为、物品数量和世界生成。异常时按[安装与回退](wiki/zh-CN/core.md)排查。
- [实测记录](wiki/zh-CN/performance.md)单列新旧版本证据，含微基准、各版本跳过原因与复验程序。

### 6.0.0

- [实体 AI 和寻路](wiki/zh-CN/brainpaths.md)增加按需选择可见物品、单次读取活动条件和线性路径回溯。[碰撞](wiki/zh-CN/collision.md)减少无效投影、布尔查询的多余搜索和临时向量。
- [漏斗与红石](wiki/zh-CN/hopperwire.md)增加混合槽位提前结束、接收容器判空省略、邻接导电判断复用和粉线形状复用。
- [区段与网络](wiki/zh-CN/networkio.md)增加位存储解包、编号转换复用、变长整数宽写入、长度计算以及位集去复制。`/pulse core` 显示七个方向，可用 JVM 属性逐组排除。
- [预生成](wiki/zh-CN/chunks.md)增加 `circle` 和 `ring`。新圆形断点 `PG6D` 需要 6.0 或更高版本读取。降级前先完成任务或单独保存其进度文件。已有方形断点继续兼容。
- 同步更新中英文完整手册、离线 Wiki、源码验证程序与[计时记录](wiki/zh-CN/performance.md)。

### 5.0.0

- Core 从每版 38–39 处增加到 104–110 处。增加 32–36 处水平遍历、26 处空监听分支、5–6 处对象哈希和 3 处短路查询。`/pulse core` 分开显示五类计数。
- 主插件按来源订阅掉落事件。关闭合并统计后释放经验球和物品合并监听。农场按实际限额注册干预，关闭整个模块释放寻路与活动索引。仅启用无目标寻路间隔时省去热点表。
- 原生设置从五项扩展至九项，新增 `threshold`、`compression`、`palette`、`usercache`。增加 `regions` 只读区域抽样。支持地图调色板和姓名缓存的两类配置位置。
- README 内含完整功能、命令、配置、逐方法位置、实验与研究。增加独立手册与十二个服主操作案例。中英文页面同步，HTML 支持离线搜索、语言、主题与复制。插件消息与离线工具输出仍是中文。

### 4.x 及更早版本

4.0 引入独立 Core、只读枚举复用和寻路与刷怪两种空监听分支，整合 settings.yml，增加区域状态前瞻，移除运行方案切换。1.x–3.x 配置首次迁移时按旧有效值合并。详见[配置与迁移](wiki/zh-CN/config.md)。

### 升级顺序

1. 保存预生成进度并导出需保留的报告。停服，备份世界与配置。将旧主插件移出 plugins，放入 7.0.0 主插件。
2. 已使用 Core 时同步更换文件并更新启动参数，避免同时加载两个版本。无需 Core 时移除相关参数。保留原有 `settings.yml`，先核对各模块是否已开启。
3. 正常启动后检查 `/pulse status`、`/pulse core` 和 `/pulse worlds`。按[实操指南](wiki/zh-CN/fieldguide.md)核对关键机器、保护、传送与产量。出现异常先退出 Core 试验。
4. 插件和 Core 可以停服撤回。离线原生设置与已冻结装饰需要分别撤销。重启不会撤回已生成地图。参阅[完整卸载](wiki/zh-CN/faq.md)。
