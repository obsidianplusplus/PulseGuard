# 发包、NBT 与界面 · 50
[简体中文](../zh-CN/networkops.md) · [English](../en/networkops.md)

先读[计算接口与安全边界](compute.md)。本页各项均默认关闭，供其他插件显式调用。只传入稳定快照和符合方法约定的数据。最后一列是核对过名称的 Paper 26.4.1 #90 相关方法，供定位场景。PulseGuard 不会自动改写这些方法。

实现与参数边界见源码 `src/main/java/io/pulseguard/lab/NetworkKernels.java`。对应测试为 `verify/lab/NetworkCheck.java`。

各组索引 · [实体、寻路与村庄](entityops.md) · [区块、地形与光照](worldops.md) · [容器、红石与碰撞](machineops.md)

## N001 – N010

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| N001 | 短变长整数读取 · `readVarInt` | 一到两字节直接解码，偏移与数值合并返回，截断或超长报错 | `VarInt.read` |
| N002 | 连续帧零拷贝分段 · `scanFrames` | 只提交完整非空帧的区间，分片尾部留给下次，并校验长度上限 | `Varint21FrameDecoder.decode` |
| N003 | 文本编码容量预估 · `utf8Length` | 按代理对直接计算标准 UTF-8 所需字节，孤立代理按 JDK 问号替换处理 | `Utf8String.write` |
| N004 | 预留帧头回填 · `prependFrame` | 在调用者预留的三个字节内反向定位长度头，无需搬移已完成的包体 | `Varint21LengthFieldPrepender.encode` |
| N005 | 多段压缩输出 · `deflateSlices` | 将同一消息的多个缓冲区顺序送入专用压缩器，复用有限工作区，不跨消息合并 | `CompressionEncoder.encode` |
| N006 | 追踪订阅变更 · `watcherDelta` | 严格递增的旧新观察者编号线性归并，直接输出离开和加入项 | `ServerEntity.sendPairingData` |
| N007 | 稀疏元数据遍历 · `dirtyMetadata` | 255 个有效字段按位提取脏项，保留协议顺序，不清除原标记 | `SynchedEntityData.packDirty` |
| N008 | 光照切片分类 · `lightMasks` | 区分缺省、全零和有数据的光层，最多处理 64 层已展开快照 | `ClientboundLightUpdatePacketData.prepareSectionData` |
| N009 | 区段局部范围筛选 · `sectionWindow` | 把局部坐标扩为三个隔离字节并行比较边界，保留重复与顺序，只查插件快照，不拦截服务端更新 | `ClientboundSectionBlocksUpdatePacket.runUpdates` |
| N010 | 批量身份标识写入 · `writeUuids` | 直接按大端写入非对齐目标区间，避免逐个构造缓冲视图，长度头由调用方提供 | `FriendlyByteBuf.writeUUID` |

### 调用签名

~~~java
// N001
long readVarInt(byte[] data, int at, int limit) throws EOFException;
// N002
int scanFrames(byte[] src, int begin, int end, int maxPayload, Slice sink);
// N003
long utf8Length(String text);
// N004
int prependFrame(byte[] output, int body, int length);
// N005
void deflateSlices(ByteBuffer[] slices, Deflater deflater, byte[] scratch, OutputStream out) throws IOException;
// N006
void watcherDelta(int[] oldIds, int[] newIds, IntConsumer removed, IntConsumer added);
// N007
int dirtyMetadata(long[] words, IntConsumer field);
// N008
LightMasks lightMasks(byte[][] layers, long requested);
// N009
int sectionWindow(short[] local, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int[] indices);
// N010
int writeUuids(UUID[] values, byte[] dst, int offset);
~~~

## N011 – N020

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| N011 | 整层半字节打包 · `packLight` | 每八个亮度值一次写入四字节，限定按原顺序展开的 4096 个合法值 | `DataLayer.getData` |
| N012 | 地图像素变更范围 · `mapDamage` | 按行查找首个差异并收缩反向搜索范围，只返回两张 128 方图的最小包围框 | `MapItemSavedData.setColorsDirty` |
| N013 | 相对移动基点 · `movementBase` | 在同一位置基点复用定点坐标，将三轴差值合入长整数，超出短整数时回退绝对移动 | `VecDeltaCodec.tryEncode` |
| N014 | 半径广播范围查找 · `nearbyReceivers` | 在同一世界按 X 排序的快照上二分定位起点，再严格验球距，权限需另行过滤 | `PlayerList.broadcast` |
| N015 | 连续写入分组 · `gatherRanges` | 按字节和向量上限规划相邻缓冲区，保持顺序、刷出边界和超大包完整 | `Connection.flushQueue` |
| N016 | 槽位版本差分 · `slotChanges` | 对不可变内容的精确版本数组跳过稳定区间，只复核变动项，不得使用可能碰撞的哈希 | `AbstractContainerMenu.broadcastChanges` |
| N017 | 按接收上下文复用广播 · `broadcastVariants` | 在单次授权广播中按完整上下文惰性构造不可变负载，严禁跨个性化上下文复用 | `ServerBossEvent.broadcast` |
| N018 | 文本遮罩连续段 · `maskRuns` | 按 UTF-16 遮罩连续段填充替代符，整个消息的阻止策略另行执行 | `FilterMask.apply` |
| N019 | 区段输出布局 · `encodeSections` | 先在上限内求各段偏移，再直接写入最终数组，写入长度不符则拒绝交付 | `ClientboundLevelChunkPacketData.calculateChunkSize` |
| N020 | 多组接收者去重 · `uniqueAudience` | 对已授权且编号稠密的接收者按首见顺序求并集，不能合并独立组事件 | `PlayerList.broadcastAll` |

### 调用签名

~~~java
// N011
void packLight(byte[] source, byte[] payload, int offset);
// N012
Rectangle mapDamage(byte[] before, byte[] after);
// N013
MovementBase movementBase(double x, double y, double z);
// N014
void nearbyReceivers(double[] xs, double[] ys, double[] zs, double x, double y, double z, double radius, IntConsumer emit);
// N015
void gatherRanges(int[] sizes, BitSet barriers, int bytes, int vectors, Slice emit);
// N016
<T> int slotChanges(long[] previous, long[] current, IntFunction<T> oldValue, IntFunction<T> newValue, BiPredicate<T,T> equivalent, IntConsumer changed);
// N017
<T> void broadcastVariants(int[] variantByViewer, int variants, IntFunction<T> encode, BiConsumer<Integer,T> send);
// N018
String maskRuns(String text, BitSet filter);
// N019
byte[] encodeSections(int count, IntUnaryOperator size, int maxBytes, SectionWriter writer);
// N020
int uniqueAudience(int[][] groups, int[] dst, BitSet marked);
~~~

## N021 – N030

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| N021 | 标签字符串直接编码 · `writeModifiedUtf` | 先检查 65535 字节上限，再向目标数组直接写入修改版 UTF，保留零字符和代理单元 | `StringTag.write` |
| N022 | 有界跳过标签载荷 · `skipTagPayload` | 对已验证快照按宽度跳过数值列表和数组，容器深度受限，不能替代原配额检查 | `TagType.skip` |
| N023 | 整数标签局部读取 · `intArraySlice` | 验证声明长度后批量解码连续窗口，不分配整个整数数组 | `IntArrayTag.getAsIntArray` |
| N024 | 无序标量匹配 · `matchScalars` | 把多个标量条件归入待命中集合，同值可重复满足，不适用于嵌套对象 | `NbtUtils.compareNbt` |
| N025 | 直接标签路径编译 · `directTagPath` | 预编译只含键与正负下标的路径，跳过分支结果列表，复杂谓词仍需完整求值器 | `NbtPathArgument.parse` |
| N026 | 共享未改动标签分支 · `mergeTags` | 不可变无环复合标签只在受影响的分支复制，列表作为整体替换 | `CompoundTag.merge` |
| N027 | 标量列表预分类 · `collectTagList` | 先判断同型字节、整数、长整数，再一次填充目标数组，混合输入维持顺序 | `NbtOps.createList` |
| N028 | 路径键区间扫描 · `unquotedKeyEnd` | 仅为未加引号的键返回结束偏移，避免创建临时子串和游标对象 | `NbtPathArgument.readUnquotedName` |
| N029 | 注册表标签倒排 · `invertTags` | 按持有者编号数两遍构建连续标签区间，输入每组需无重复，重载后重建 | `MappedRegistry.refreshTagsInHolders` |
| N030 | 稀疏编号分页 · `registryPages` | 针对相距很远的非负编号按需分配 256 项页，单个注册表周期内使用 | `IdMapper.byId` |

### 调用签名

~~~java
// N021
int writeModifiedUtf(String value, byte[] dst, int at) throws UTFDataFormatException;
// N022
int skipTagPayload(byte[] src, int start, int limit, int type, int depthBudget) throws IOException;
// N023
void intArraySlice(byte[] src, int lengthOffset, int first, int count, int[] dst, int out);
// N024
<T> boolean matchScalars(List<T> pattern, List<T> actual);
// N025
Function<Object,Object> directTagPath(Object... steps);
// N026
Map<String,Object> mergeTags(Map<String,Object> base, Map<String,Object> overlay);
// N027
Object collectTagList(Object[] values);
// N028
int unquotedKeyEnd(String input, int from);
// N029
TagRows invertTags(int holders, int[][] membership);
// N030
<T> IntFunction<T> registryPages(int[] ids, T[] values);
~~~

## N031 – N040

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| N031 | 组件查找扁平化 · `componentView` | 将稠密原型和唯一覆盖项编成一份只读快照，空值表示删除，适合多次访问 | `PatchedDataComponentMap.get` |
| N032 | 组件补丁稳定分区 · `patchOrder` | 用有效位数量确定删除区起点，单次填入添加与删除两组源下标，保留组内顺序 | `DataComponentPatch.split` |
| N033 | 已确认资源包筛选 · `registryPayloads` | 只省略客户端确切确认的包载荷，保留所有注册项位置，无包归属时照常编码 | `RegistrySynchronization.packRegistry` |
| N034 | 资源标识符语法扫描 · `identifierBoundary` | 单次检查路径和命名空间字符并返回冒号位置，失败时不产生子串 | `Identifier.tryBySeparator` |
| N035 | 持有者连续区间 · `holderRuns` | 把有序唯一编号压成闭区间并二分判定归属，适合连续片段较长的注册表 | `HolderSet.contains` |
| N036 | 命令图编号 · `commandOrder` | 在已授权的稠密命令图上用线性队列建立双向编号，子节点置于重定向之前 | `ClientboundCommandsPacket.enumerateNodes` |
| N037 | 命令依赖判环 · `acyclicLinks` | 用入度和可复用队列线性判环，子节点与重定向必须分开验证 | `ClientboundCommandsPacket.validateEntries` |
| N038 | 字面命令前缀范围 · `literalRange` | 在已授权、按自然序排序的字面命令表上二分查找精确前缀区间，区分大小写 | `SuggestionBox.fillUsableCommands` |
| N039 | 计分板名次增量索引 · `scoreRanks` | 在预先确定的分值域上用树状数组增量维护并列名次，分值域改变时重建 | `Scoreboard.listPlayerScores` |
| N040 | 初始队伍分组 · `teamRosters` | 从每名玩家的最终队伍一次整理初始成员批次，按首次出现分组，不合并运行中的队伍事件 | `ServerScoreboard.addPlayersToTeam` |

### 调用签名

~~~java
// N031
<T> IntFunction<T> componentView(T[] prototype, int[] ids, T[] overrides);
// N032
int patchOrder(BitSet present, int count, int[] index);
// N033
<P,T> List<Optional<T>> registryPayloads(List<P> origins, Set<P> confirmed, IntFunction<T> encode);
// N034
int identifierBoundary(String text);
// N035
IntPredicate holderRuns(int[] ids);
// N036
int commandOrder(int[][] links, int root, int[] byNode, int[] byWire);
// N037
boolean acyclicLinks(int[][] edges, int[] degree, int[] queue);
// N038
long literalRange(String[] sorted, String prefix);
// N039
ScoreRanks scoreRanks(int[] possibleScores, int[] playerScores);
// N040
void teamRosters(int[] teamByPlayer, BiConsumer<Integer,List<Integer>> emit);
~~~

## N041 – N050

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| N041 | 配方展示保序复用 · `stableRecipeRows` | 按旧位置求最长递增子序列，复用最多的保序展示行，仅限插件界面中内容不可变且编号唯一的行 | `RecipeManager.listDisplaysForRecipe` |
| N042 | 配方书展示展开 · `recipeDisplays` | 对已按功能筛选的展示表，仅遍历已知配方位，一次读取高亮标记供所有对应展示使用 | `ServerRecipeBook.sendInitialRecipeBook` |
| N043 | 进度条件编译 · `advancementTest` | 将最多 64 个条件编成按组或、组间与的位测试，空条件组始终不满足 | `AdvancementRequirements.test` |
| N044 | 进度祖先合流 · `dirtyAncestors` | 对父节点编号较小的树，到已标记祖先即停止回溯，仍需单独判可见性 | `PlayerAdvancements.markForVisibilityUpdate` |
| N045 | 相邻样式段 · `styleRuns` | 只合并完整解析样式相同的相邻字面内容区间，样式编号包括点击和悬停事件 | `FormattedText.composite` |
| N046 | 反向码点窗口 · `suffixStart` | 从尾部只扫描需要的 Unicode 码点，返回 UTF-16 起点，不解析字素或格式码 | `StringDecomposer.iterateBackwards` |
| N047 | 翻译占位符编译 · `translation` | 预编译普通文本的顺序参数、编号参数和百分号转义，拒绝其他格式及富文本语义 | `TranslatableContents.decomposeTemplate` |
| N048 | 宏参数重复绑定 · `macroArguments` | 对纯快照的同名参数仅查询一次，再按原位置恢复参数，不解析或执行命令 | `MacroFunction.lookupValues` |
| N049 | 书页字面字符串容量检查 · `jsonLiteralFits` | 对指定转义规则的 JSON 字符串提前判超限，不序列化整页，保留完整书籍校验 | `WrittenBookContent.isPageTooLarge` |
| N050 | 有界文本树遍历 · `boundedText` | 按父先子后编号用显式栈遍历纯文本树，达到 UTF-16 上限即停止，不处理富文本样式 | `Component.getString` |

### 调用签名

~~~java
// N041
int[] stableRecipeRows(int[] previous, int[] desired);
// N042
void recipeDisplays(int[][] byRecipe, BitSet known, BitSet highlights, DisplaySink emit);
// N043
LongPredicate advancementTest(int[][] anyOf);
// N044
BitSet dirtyAncestors(int[] parents, int[] changed);
// N045
void styleRuns(int[] resolvedStyles, Slice consume);
// N046
int suffixStart(String text, int maxCodePoints);
// N047
Function<String[],String> translation(String template);
// N048
Function<Function<String,String>,String[]> macroArguments(String[] placeholders);
// N049
boolean jsonLiteralFits(String text, int bytes);
// N050
String boundedText(String[] text, int[][] children, int root, int maxChars, int[] path, int[] cursor);
~~~
