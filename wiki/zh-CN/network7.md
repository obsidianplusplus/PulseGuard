# 区块追踪、网络与 NBT
[简体中文](../zh-CN/network7.md) · [English](../en/network7.md)

**适用范围**　N01 / N02 仅作条件路径展示，未计入 51 项。调用入口或触发条件的限制见[排除说明](directions.md)。

这组优化面向区块可见性计算、出站字段、NBT 数据与资源标识符。安装 [Core](core.md) 并重启后，执行 `/pulse core` 检查 `network` 组。基础插件可以独立运行。6.0 的区段和变长整数改动仍归 [chunk 与 packet](networkio.md)。每个编号表示独立的计算或存储方式，同一方式应用到不同数组类型仍共用一个编号。

## 区块追踪

### N01 按列计算视野差集

玩家切换区块时，`ChunkTrackingView.difference` 要按顺序告诉调用方哪些坐标开始进入视野、哪些离开。原实现对相交视野的联合包围矩形逐格检查两次。对于标准 `Positioned` 视野，固定 X 后，满足距离条件的 Z 必为一个连续区间。Core 计算新旧区间的两个端点，按坐标顺序只发出两者不重叠的部分。半径为 d 时使用 `d² − 1` 处理严格小于号，同时保留两格边距与原 X、Z 遍历顺序。

| 相同视距，向东移动一个区块 | 原逐格包含判断次数 | 新算法处理列数 | 两者相同的增减回调数 |
|---|---|---|---|
| 8 | 760 | 20 | 38 |
| 16 | 2,520 | 36 | 70 |
| 32 | 9,112 | 68 | 134 |

这是指定几何输入的操作数。仍需计算每列的范围和执行全部增减回调。只处理 1 到 128 的视距、中心各轴绝对值不超过 2,000,000 且包围框相交的标准视野。其他情况回原方法。小半径和大幅跳跃的收益可能很小。

### N02 用最近点判断矩形邻域

当 `containsChunkAround` 查询一个矩形内是否至少有一个可见区块时，将视野中心的两轴分别夹到矩形边界内。可见性随每轴距离单调变化，所以只需调用一次原始 `contains`。例如完全位于视野外的 9×9 区域从 81 次检查减少到 1 次。已核对的构建中，仅 26.4 #71、26.4.1 #74 与 #90 有这个入口。非标准视野、负数扩展、超过 1,024 格的单侧扩展或异常坐标仍按原逻辑处理。

两项都保留发送目标、可见半径和回调顺序，不更改区块票据、模拟距离与地形生成。部分 Paper 路径通过 Moonrise 维护区块，可能不会进入这两个方法。核对是否适用时可从 [Paper 的 ChunkMap 接入点](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/server/level/ChunkMap.java.patch#L72-L94) 与当前负载调用栈开始。

## 出站编码

### N03 短 ASCII 文本直接写入

`Utf8String.write` 原先申请临时 ByteBuf，编码后再复制进目标缓冲区。纯 ASCII 的 UTF-8 字节数等于字符串长度。对于长度不超过 4,096 的不可变 String，在字符限制和 UTF-8 字节限制均满足、目标可写且至少有长度加 5 的可用空间时，直接写 VarInt 长度和 ASCII 数据。中文、表情、可变字符序列、过长输入、只读或紧边界缓冲区仍由原编码器处理。用额外的字符判定换取一次临时缓冲区申请与复制的消除。

### N04 枚举集合直接生成掩码

`FriendlyByteBuf.writeEnumSet` 仍按枚举声明顺序测试成员。直接向最终字节数组的相应位写 1，避免创建 BitSet、其内部 long 数组及后续转换。首个枚举占第一字节的最低位，最后一个字节多余的高位保持为零。仅对标准 FriendlyByteBuf 和 RegistryFriendlyByteBuf 启用，其他子类继续调用原来的可覆盖方法。

[Velocity 的出站字符串](https://github.com/PaperMC/Velocity/blob/e91d99da3b8f62f3e668799ea81037338589d08a/proxy/src/main/java/com/velocitypowered/proxy/protocol/ProtocolUtils.java#L317-L321) 展示了先得到长度再写入的方式。这里没有改动帧边界、压缩阈值、加密流程、入站检查或跨玩家共享数据。两项都只减少构造数据包的 CPU 和临时内存，网络字节数保持不变。

## NBT 容器

### N05 复用单次遍历的键值游标

`CompoundTag.sizeInBytes` 和普通 `write(DataOutput)` 对实际类型恰为 fastutil Object2ObjectOpenHashMap 的表使用可复用游标。大小统计无需每项创建独立条目，写入时直接得到值，消除逐键再查表。游标在下一项前消费完毕，保留顺序、按名称写入与结束标记。普通 Map 和子类保留其原遍历。参见 [Paper 的复制路径](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/nbt/CompoundTag.java.patch#L27-L35) 和 [Moonrise 的写入路径](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/nbt_rw/CompoundTagMixin.java#L38-L65)。

### N06 不可变标量列表整批复制

`ListTag.copy` 检查底层恰为 ArrayList、长度至少 8 的列表。若全部元素实际类型相同，且为 IntTag、ByteTag、LongTag 或 StringTag，逐项调用 `copy` 只会返回原对象。直接复制引用数组，返回独立可修改的新列表。检查类型仍需线性时间，省去逐项复制调用与逐次追加。含可变数组、嵌套容器、空引用或混合元素的列表保留深复制。

### N07 直接取得指定类型的子容器

`getCompoundOrEmpty` 和 `getListOrEmpty` 在原表查询后直接检查实际类型，命中返回该子容器本身。原先成功路径要先构造 Optional 再解包。缺失或类型错误时仍创建全新的空容器。不会把多个调用的默认值合并到同一个对象。

## SNBT 与二进制数据

### N08 单次扫描判断键名是否需要引号

`StringTagVisitor` 处理键名时，保留原始 true 与 false 的大小写检查，将已核对的固定 ASCII 正则替换成一次字符扫描。首字符只允许英文字母、点和下划线，后续额外允许数字、加号和减号。省去每个键的 Matcher 分配。空键、非 ASCII 键和特殊符号仍会进入转义流程。

### N09 将字符串直接追加到输出

`StringTagVisitor.visitString` 直接把输出构建器交给 `StringTag.quoteAndEscape`。无控制字符、引号和反斜线的普通文本一次追加整个字符串，避免中间构建器和字符串。转义字符仍按原有引号选择和编码方式处理。若特殊字符接近结尾，预检查本身也有成本。

### N10 按绝对位置读取字节缓冲区

`NbtOps.createByteList` 读取的是完整容量。若 limit 已等于 capacity，按绝对下标直接读入新数组，省去 duplicate 视图。limit 较小时仍复制视图后清除该视图的限制。保留原缓冲区的位置、标记和限制，返回数组继续独立持有数据。

## 资源标识符

### N11 复用短标识符文本

`Identifier.toString` 对长度不超过 128 的 `namespace:path` 延迟保存一次拼接结果，后续可直接返回。标识符本身不可变。增加一个实例引用字段，短文本可能保留到标识符回收。没有全局缓存，多个线程首次访问时允许重复计算。对照 [Leaf 标识符补丁](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0272-Cache-identifier-toString-and-hash.patch#L27-L38)，这里只保留短文本，不缓存哈希。

### N12 合并本地化键拼接

带前缀或前后缀的 `Identifier.toLanguageKey` 从两层字符串拼接改为单次拼接，直接使用命名空间和路径。保留点号和空值转换语义。避免创建中间的 `namespace.path`，无需保留任何语言或玩家状态。只改写符合预期分隔符和参数签名的调用。

## 列表写出与数组编辑

### N13 内联混合列表的匿名复合标签

普通 `ListTag.write(DataOutput)` 在混合列表中用空键复合标签包装非复合元素。现在按相同次序直接写类型、空键、值和结束标记，省去临时 CompoundTag 和单条目 Map。已有空键包装的元素仍再包一层，普通复合标签直接传递。参照 [Moonrise 的列表写出](https://github.com/Tuinity/Moonrise/blob/137501be6ca0ef35643e8159950a4fcf32f24411/src/main/java/ca/spottedleaf/moonrise/mixin/nbt_rw/ListTagMixin.java#L65-L89)。已走 Moonrise 专用写入的路径不会重复经过这项优化。

### N14 直接搬移原始数组切片

删除 ByteArrayTag、IntArrayTag 或 LongArrayTag 中的一项时，在原先取出该项并完成下标检查后，直接建立已知类型的目标数组，复制前后两段有效数据。省去通用数组删除工具的类型分派。仍需分配新数组并搬移其余元素，删除顺序、返回值及原数组持有者看到的数据保持不变。

## 复核与回退

- `NetworkPassTest` 对照逐格视野算法、矩形边界、所有 UTF-16 单元作为首字符和后续字符的键名、转义、缓冲区标记、容器回退与数组删除顺序。
- 使用 1.21.11 #133 和 26.4.1 #90 的实际类，分别比较未修改与改写后的结果。每端 2,048 组视野差分、195 组 UTF-8 输入、17 个枚举的全部 131,072 个子集、512 轮 NBT 与标识符组合。26.4.1 另测 65,536 个矩形。各版本前后结果文件逐字节一致。
- `verify/NetworkProbe.java` 需要与构建匹配的实现类和运行依赖。按[复核步骤](build.md)编译，传一个输出文件名。测试只引导注册表，不启动服务器主程序。分别加和不加 Core 参数运行，比较二进制文件，检查日志中 `transformed` 是否从 false 变为 true。
- 在服务器副本测试跨区块移动、传送、物品存档、计分板和协议转换。需排除该组时在 `-jar` 前加 `-Dpulseguard.core.disable=network` 并重启。按类整体保留，可能连带排除 FriendlyByteBuf 中的其他改动。实服吞吐量、MSPT 和带宽仍需在相同负载下独立测量。
