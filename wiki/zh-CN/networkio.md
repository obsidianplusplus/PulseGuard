# 区块解包、调色板与发包编码
[简体中文](../zh-CN/networkio.md) · [English](../en/networkio.md)

开新区时先分清等待磁盘、生成地形、转换区段和发送网络包这四段时间。前两段可用[预生成与断点](chunks.md)或[合并读取](travel.md)减少重复请求。以下两组 Core 改动只针对转换和编码。启用方法见 [Core](core.md)，执行 `/pulse core` 核对 `chunk`、`packet` 组。

## 区段如何少算一次

方块状态有两层编号。区段内的小编号指向调色板，调色板再给出方块状态对象。换调色板时，原来的 7 可能变成 2。把上一次遇到的编号记下来，对连续相同的方块很有效。花纹地面和相互交错的方块常常会让这种办法失效。

| 环节 | 进入条件 | 减少的工作与代价 |
|---|---|---|
| `SimpleBitStorage.unpack` | 每个值占 4 到 16 位 | 一个完整的 64 位字只读一次，按固定位移及掩码拆开，减少循环控制和依赖前一次移位的计算。增加方法体积 |
| 尾字与其他位宽 | 剩余不足一个字，或位宽不在上面范围 | 在有效长度内按通用逻辑读取。保留每个字末尾的空位规则，不碰目标数组多余部分 |
| `PalettedContainer.reencodeContents` | 4,096 项且前 64 项至少切换编号 12 次 | 每次转换临时分配 256 个 int，约 1 KiB，记录已换算的 0–255 编号。首次遇到时才调用原调色板，保留首次登记顺序 |
| 其他调色板 | 大编号、连续段多、小区段或特殊实现 | 大编号不进表，稀疏输入和未知调色板只记住紧邻的上一个编号。不会跨区段共享映射 |

例如 4,096 格按 A、B 交替且目标编号互换时，单测中的来源读取与目标查找各从 4,096 次下降到 2 次。额外表只用于不同的、类型精确匹配的来源 `LinearPalette / HashMapPalette` 和目标 `HashMapPalette / GlobalPalette`。没有拦截磁盘读写或直接改动存档。已使用其他区段序列化逻辑的版本可能不会经过这个方法。

## 写入网络缓冲区

| 数据 | 做法 | 保留的规则 |
|---|---|---|
| VarInt 与 VarLong | 将连续的七位载荷与续位组合成宽写入。保留当前 Paper 对一字节和两字节 VarInt 的处理 | 仅在大端视图、可写空间分别至少为 5 或 10 字节时使用批量写入。空间不足或小端视图仍按字节写入 |
| VarLong 长度 | 用最高有效位换算需要多少组七位数据 | 零占一字节，负数仍占十字节 |
| 定长 BitSet | `toByteArray` 返回的新数组已经等宽时直接交给写入方法 | 仍执行原长度校验，缺位补零，保留空位集处理 |

大端缓冲区空间充足时，写入 -1 的 VarInt 从五次写入变成两次，VarLong 从十次变成三次。这里统计 ByteBuf 方法调用。线上仍是 5 和 10 字节。这个过程不会合并网络包、改变可见实体、压缩阈值、发送顺序或刷新时机。带宽饱和时另查[原生传输、压缩与发送距离](tools.md)。

## 哪些思路来自研究

- [Lithium 的区段压实](https://github.com/CaffeineMC/lithium/blob/ebae7d236cb78b2fbf7b5a67b010da154398bb15/common/src/main/java/net/caffeinemc/mods/lithium/mixin/chunk/serialization/SimpleBitStorageMixin.java)在一次转换中复用编号映射。[旧 Moonrise 补丁](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-archived-patches/removed/1.21.3/server/0060-Moonrise-Bitstorage-optimisations.patch)展示了位存储的其他改法。这里保留服务端的存储对象和字段，只改变解包与特定重编码计算。
- 对照 [Paper 的 VarInt 分支](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/sources/net/minecraft/network/VarInt.java.patch)、[Leaf 的批量写入](https://github.com/Winds-Studio/Leaf/blob/551302c55a744c1cd0880d3848fa57762a8093f2/leaf-server/minecraft-patches/features/0072-Optimize-VarInt-write-and-VarLong-write.patch)和 [Velocity 的入站帧解析](https://github.com/PaperMC/Velocity/blob/e91d99da3b8f62f3e668799ea81037338589d08a/proxy/src/main/java/com/velocitypowered/proxy/protocol/netty/MinecraftVarintFrameDecoder.java)，把本次改动限制在出站数据编码。帧长解析、登录状态和加密管线保持原样。
- [Paper 反矿透](https://github.com/PaperMC/Paper/blob/3e9f9805c77372666feb7ad6dca14d9b50855581/paper-server/patches/features/0024-Anti-Xray.patch)会依照发送环境处理方块数据。[ProtocolLib](https://github.com/dmulloy2/ProtocolLib/blob/239f6b4ce3d1bfb4092c3cc2dce01bf095109ed7/src/main/java/com/comphenix/protocol/injector/packet/internal/IdCodecWrapper.java) 和 [PacketEvents](https://github.com/retrooper/packetevents/blob/cad88330864c6bd5c3a96f56d8bd7588afaa21d8/api/src/main/java/com/github/retrooper/packetevents/util/PacketEventsImplHelper.java) 也提供协议处理入口。不同玩家看到的最终内容可能不同，因此没有按坐标复用整份发包数据。
- [Chunky 的几何选区](https://github.com/pop4959/Chunky/blob/91637c389a84057752bd74c29731c5975ec74d6a/common/src/main/java/org/popcraft/chunky/shape/Circle.java)用于对照预生成范围。[ViewDistanceTweaks](https://github.com/froobynooby/ViewDistanceTweaks/blob/4612810a458b388626b7d4de5af2994ea11a798b/src/main/java/com/froobworld/viewdistancetweaks/util/ChunkCounter.java)关注视距覆盖。显式外圈补图不会自动改变玩家视距。

## 复验和排查

1. 在同一个 Paper 构建上比较有无 Core 的结果。`verify/CodecProbe.java` 覆盖堆缓冲区、直接缓冲区、小端视图、越界时的部分写入、零与负数、固定位宽、尾部边界及调色板对象身份。
2. 1.21.11 #133 和 26.4.1 #90 各比较 600,022 个整数编码、513 个位集、320 组数组和 8 组各 4,096 项的调色板。每个版本前后输出摘要一致。实测耗时见[性能实验](performance.md)。
3. 在世界副本上检查负坐标、跨区块传送、反矿透、不同客户端协议和带插件改包的登录。发现异常时停服，在 `-jar` 前加 `-Dpulseguard.core.disable=packet` 或 `-Dpulseguard.core.disable=chunk`，重启单独复查。
