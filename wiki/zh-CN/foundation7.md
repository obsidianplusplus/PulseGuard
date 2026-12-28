# 空间扫描、计划刻与常用算法
[简体中文](../zh-CN/foundation7.md) · [English](../en/foundation7.md)

**适用范围**　F07 / F09 / F15 仅作条件路径展示，未计入 51 项。调用入口或触发条件的限制见[排除说明](directions.md)。

本页 15 项属于 `foundation` 组。前提是装有匹配的 [Core](core.md)。在服务端启动行加入 `-Dpulseguard.core.disable=foundation` 并重启可撤回这一组。改动只作用于列出的内部方法。建议用 [spark](https://docs.papermc.io/paper/profiling/) 先确认对应路径是否占用 CPU 或分配内存。

## 从方块扫描到坐标转换

| 编号 | 原理 | 需要核对的边界 |
|---|---|---|
| F01 | `Cursor3D.advance` 逐格沿 X 前进，到行尾才向 Y 进位，平面结束再向 Z 进位。原先每个位置都要做两次整数除法和两次取余 | 扫描次序、边角分类与终止位置不变。宽高异常或计数溢出时回到原路径 |
| F02 | `SectionPos.blockToSection` 直接保留高 22 位 X，将 Z 的有效位组整体移到目标位置，单独扩展带符号的 Y | 负高度必须保留符号。测试覆盖全部 4,096 种打包高度和随机水平坐标 |
| F03 | `Mth.wrapDegrees` 输入在左闭右开区间 [-180,180) 内时直接返回，省去浮点余数运算 | 180 仍归一为 -180。负零、无穷和 NaN 与原实现对照，不降低角度精度 |
| F04 | `Mth` 用前导零计数求整数位宽。向上取整使用 n−1 的位宽。向下取整直接取最高有效位 | 非正数的对数交给原方法，容量上界保留 32 位溢出规则。三个相关入口归为同一项 |
| F05 | `ARGB.average` 保留两个颜色共同的位，只将不同位向右移动，并屏蔽四个通道的最低位 | 等于分别对四个通道求整数平均，包含透明度。不使用近似色表 |

## 纯文本、换行与过滤

- **F06 格式码预检**。`StringUtil.stripColor` 用字符串搜索定位格式引导符。找不到时直接返回，有标记时保留 Paper 的完整正则替换。包含大量样式的文本可能需要额外搜索。
- **F07 换行语法**。行数扫描将 CRLF 合作一次，保留单独的 CR、LF、垂直制表、换页、NEL 与两个 Unicode 分隔符。判尾只看最后一个字符。空字符串仍为零行。
- **F08 文本过滤**。逐字符调用相同的字符许可方法，遇到第一个被剔除字符才建立构建器，随后整段追加有效内容。保留允许换行参数以及 UTF-16 代理项，不绕过聊天验证或协议长度检查。

## 容器和队列

- **F09 动态列表清空**。仅限实际类型为 `NonNullList`、底层为普通 `ArrayList` 且没有默认值的动态列表。直接清空底层数组，省去逐个从头删除产生的搬移。固定槽位、子类、自定义后端走原方法。不能据此推断所有箱子的清空都加速。
- **F10 环形队列**。`ArrayListDeque` 常见下标用一次范围检查或减法处理回绕，超出范围仍取余。扩容时从队头开始按最多两段拷贝。队头可能超过数组长度，先归一化再计算分段。自定义子类保留逐项读取。
- **F11 计划刻查询**。`LevelChunkTicks` 的位置集合为空且位置恰好为普通 `BlockPos` 时直接返回 false。可变坐标和子类仍会执行原有坐标复制，避免漏掉定制行为。非空索引仍执行完整查询。
- **F12 计划刻保存**。零个或一个活动条目时，先复制待恢复记录，然后按需转换唯一条目。保留 `lastSaved`、相对延迟和原队列内容。多个活动条目仍使用该构建自己的顺序。与 [Lithium 调度索引](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/world/tick_scheduler/LevelChunkTicksMixin.java) 和 [Moonrise 脏状态](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/chunk_system/LevelChunkTicksMixin.java) 相比，本组不更换队列和存档协议。

## 地图、抽样与实体分类

- **F13 地图像素**。服务端为一个观察者构造变更矩形时，在当前像素缓冲区按行复制，整宽矩形一次复制，单列直接跨行读取。仍创建独立结果，保留每名玩家自己的渲染结果。与 [Paper 地图补丁](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/world/level/saveddata/maps/MapItemSavedData.java.patch) 和 [Lithium 展示框地图](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/entity/framed_maps/MapItemSavedData$HoldingPlayerMixin.java) 对照后，没有共享最终地图包。自动化测试覆盖 3,000 个矩形，未模拟自定义地图渲染插件。
- **F14 大型权重表**。`WeightedList.Compact` 在构造时为至少 128 项的合法权重建立累计上界，每项多用一个 int。抽中第一项时直接返回，否则二分找第一个严格大于票号的上界。保留零权重、随机调用次数与票号对应关系。小表、异常权重和越界票号沿用原始循环。[Paper 选择器](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/util/random/WeightedList.java.patch) 和 [Leaf 成员查询](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/work/server/minecraft-patches/features/0239-Use-HashedList-on-WeightedList.patch) 展示了不同的使用场景。新索引适用于大量重复抽取，构造一次只抽一次时可能不划算。
- **F15 实体分类桶**。只有基础类型桶时，`ClassInstanceMultiMap` 直接检查基础类型并修改原列表。创建第二种索引后恢复通用更新流程，保留每个桶的内容和次序。对照 [Lithium 实体分类](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/chunk/entity_class_groups/ClassInstanceMultiMapMixin.java)，本版不持久缓存世界实体。

## 复验

在[构建环境](build.md)中使用 `verify/FoundationProbe.java`，命令与 `CodecProbe` 相同，替换类名和输出文件名即可。两端分别覆盖 945 个扫描范围、15 万组数值与坐标、1 万组文本、5,000 次环形操作和 5,806 个抽取票号。另校验动态列表、固定列表、分类索引及计划刻。探针载入 20 个改写位置，地图像素独立通过 `FoundationTest` 测试。计时详见[性能实验](performance.md)。
