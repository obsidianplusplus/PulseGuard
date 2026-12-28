# 区块、地形与光照 · 50
[简体中文](../zh-CN/worldops.md) · [English](../en/worldops.md)

先读[计算接口与安全边界](compute.md)。本页各项均默认关闭，供其他插件显式调用。只传入稳定快照和符合方法约定的数据。最后一列是核对过名称的 Paper 26.4.1 #90 相关方法，供定位场景。PulseGuard 不会自动改写这些方法。

实现与参数边界见源码 `src/main/java/io/pulseguard/lab/WorldKernels.java`。对应测试为 `verify/lab/WorldCheck.java`。

各组索引 · [实体、寻路与村庄](entityops.md) · [发包、NBT 与界面](networkops.md) · [容器、红石与碰撞](machineops.md)

## W001 – W010

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| W001 | 重叠区块请求计数 · `requestCoverage` | 矩形四角记差再按行求和，适合有界密集请求网格。 | `ChunkHolderManager.addTicketAndLoadWithRadius` |
| W002 | 区块票等级传播 · `ticketLevels` | 双向扫描求八邻域最小等级，仅适合无阻隔的快照。 | `ChunkHolderManager.performTicketUpdates` |
| W003 | 相邻区块就绪筛选 · `completeCenters` | 列缺口计数配合滑动窗口检查整圈依赖，边界外视为缺失。 | `ChunkTaskScheduler.checkNeighbour` |
| W004 | 同行区块任务分组 · `stripeLanes` | 按起点排序后复用最早结束的工作组，限同行独立任务。 | `ChunkTaskScheduler.scheduleChunkTask` |
| W005 | 移动窗口快照 · `moveWindow` | 按行搬移重叠数据，只读取新暴露部分，旧区域必须仍有效。 | `RegionizedPlayerChunkLoader.updatePlayer` |
| W006 | 最少定长区块租期 · `leaseStarts` | 按已排序的访问时刻在首个未覆盖点开启租期，求定长租期最少起点。只作规划，不改变票据。 | `ChunkHolderManager.addTicketAtLevel` |
| W007 | 依赖失效传播 · `dirtyDependents` | 位集配合单次入队，沿共享依赖和环路找全受影响项。 | `ChunkHolderManager.addChangedStatuses` |
| W008 | 生成阶段最早启动时间 · `stageStarts` | 拓扑扫描累计关键路径，限无环图和不计工作线程争用的规划估算。 | `ChunkTaskScheduler.scheduleChunkLoad` |
| W009 | 有界磁盘读取合并 · `readExtents` | 在间隙和总跨度上限内合并已排序的独立读区间，仅返回计划。 | `RegionFile.readFully` |
| W010 | 连续空闲扇区查找 · `freeSectorRun` | 按位图跳过占用区并保留两个头扇区，不修改位图或磁盘。 | `RegionBitmap.allocate` |

### 调用签名

~~~java
// W001
int[] requestCoverage(int w, int h, Rect[] requests);
// W002
int[] ticketLevels(int w, int h, int[] initial);
// W003
BitSet completeCenters(int w, int h, boolean[] present, int radius);
// W004
int[] stripeLanes(int[] from, int[] to);
// W005
int[] moveWindow(int w, int h, int[] old, int dx, int dz, IntBinaryOperator readNew);
// W006
long[] leaseStarts(long[] accesses,long duration);
// W007
BitSet dirtyDependents(int[][] dependents, BitSet changed);
// W008
long[] stageStarts(int[][] dependents, long[] durations);
// W009
Span[] readExtents(Span[] ordered, int maxGap, int maxLength);
// W010
int freeSectorRun(BitSet used, int capacity, int length);
~~~

## W011 – W020

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| W011 | 无引用槽位压实 · `compactPalette` | 一次建立旧槽到新槽的映射，保留槽位次序，限独立调色板副本。 | `PalettedContainer.reencodeContents` |
| W012 | 快照写入去冗余 · `survivingEdits` | 从后向前标记已覆盖位置，只保留每格末次写入。不能用于有事件的世界写入。 | `PalettedContainer.setUnchecked` |
| W013 | 相同区段归并 · `sectionRepresentatives` | 先按内容哈希分组，再逐值排除哈希碰撞，返回首个代表索引。 | `SerializableChunkData.copyOf` |
| W014 | 重复地层编码 · `layerRuns` | 把相邻同值层编码为末端和取值对，适合长连续地层。 | `NoiseBasedChunkGenerator.getBaseColumn` |
| W015 | 同心层稳定排序 · `ringOrder` | 用有界半径计数分配输出位置，同层保留原请求顺序。 | `ChunkPos.getChessboardDistance` |
| W016 | 区域文件分组 · `groupRegions` | 把区块归入对应区域并以连续索引表达各批次，保留负坐标和请求顺序。 | `MoonriseRegionFileIO.loadChunkData` |
| W017 | 区域文件最优复用 · `minimumRegionOpens` | 按未来最远访问淘汰，估算冷启动定容量下最少开文件次数。仅限已知的等成本访问序列，最多 262144 项。 | `RegionFileStorage.getRegionFile` |
| W018 | 最大就绪矩形 · `largestReadyArea` | 用逐行高度和单调栈求完整可用的最大矩形，限固定快照。 | `ChunkGenerator.getWritableArea` |
| W019 | 对齐方形覆盖 · `alignedCover` | 递归归并全部选中的四个子方块，限边长为二次幂的方形选择区。 | `ChunkPos.rangeClosed` |
| W020 | 有序区块清单求交 · `commonChunks` | 两条升序区块清单双指针前进并抑制重复，不创建散列表。 | `ChunkHolderManager.getPluginChunkTickets` |

### 调用签名

~~~java
// W011
Palette compactPalette(int[] ids, int[] slots);
// W012
int[] survivingEdits(int[] positions, int cells);
// W013
int[] sectionRepresentatives(int[][] sections);
// W014
int[] layerRuns(int[] values);
// W015
int[] ringOrder(int[] dx,int[] dz,int radius);
// W016
RegionGroups groupRegions(int[] cx,int[] cz);
// W017
int minimumRegionOpens(long[] requests,int capacity);
// W018
Rect largestReadyArea(int w,int h,boolean[] present);
// W019
Rect[] alignedCover(int side,boolean[] selected);
// W020
long[] commonChunks(long[] first, long[] second);
~~~

## W021 – W030

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| W021 | 密度格插值 · `interpolateCell` | 按层和行共享三线性插值的中间结果，适用于半开采样网格。 | `DensityFunctions.linearUpscale` |
| W022 | 密度分段定位 · `densityBands` | 二分寻找第一个严格大于样值的阈值，阈值必须非降序。 | `DensityFunctions.intervalSelect` |
| W023 | 有序样条采样 · `splineLine` | 查询点递增时单向移动样条区间游标，限结点内插值。 | `CubicSpline.sample` |
| W024 | 有效噪声层采样 · `sampleOctaves` | 逐层积累，跳过权重为零的整层。采样器须无状态且不消耗随机序列。 | `NormalNoise.buildOctaves` |
| W025 | 地基中位高度 · `foundationMedian` | 按字节筛选带符号高度的下中位数，不排序原始列。 | `NoiseBasedChunkGenerator.getBaseColumn` |
| W026 | 山脊跨度最高点 · `ridgeMaxima` | 固定宽度分块，合并块内前缀和后缀最大值，线性求各窗口的最高点。 | `NoiseChunk.findColumnMaxY` |
| W027 | 悬空地形顶面提取 · `exposedTops` | 跨字移位并组合占用位，找出整列上方为空的固体顶面，须指定上方边界。 | `ChunkAccess.findBlocks` |
| W028 | 地形平滑卷积 · `smoothHeights` | 横纵分离计算整数卷积并只在最后取整，边缘复制端点。限需要平滑的地图。 | `GaussianSampler.sample` |
| W029 | 群系距离场 · `biomeDistances` | 按列构造抛物线下包络，在线性时间求最近匹配群系的距离平方，限二维采样图。 | `BiomeSource.findBiomeHorizontal` |
| W030 | 群系缩略图提取 · `tileBiomes` | 用代次标记复用每片的计数桶，平票取最小编号。仅限整齐分块的采样图。 | `ChunkAccess.collectBiomesInPalette` |

### 调用签名

~~~java
// W021
double[] interpolateCell(int w,int h,int depth,double[] corners);
// W022
int[] densityBands(double[] values,double[] thresholds);
// W023
double[] splineLine(double[] knots,double[] values,double[] slopes,double[] xs);
// W024
double[] sampleOctaves(int cells,double[] weights,Octave sampler);
// W025
int foundationMedian(int[] heights);
// W026
int[] ridgeMaxima(int[] heights,int width);
// W027
long[] exposedTops(long[] solid,boolean solidAbove);
// W028
int[] smoothHeights(int w,int h,int[] heights);
// W029
long[] biomeDistances(int w,int h,boolean[] matches);
// W030
int[] tileBiomes(int w,int h,int[] ids,int types,int tile);
~~~

## W031 – W040

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| W031 | 稀疏结构候选扫描 · `structureCandidates` | 每个相交布局区域只求一次确定落点，单次最多查询 262144 个区域。 | `RandomSpreadStructurePlacement.getPotentialStructureChunk` |
| W032 | 拼图连接口索引 · `connectorCandidates` | 按名称与方向反查候选，每侧最多 65536 项，总配对不超过 1048576。接合类型与旋转仍须检查。 | `JigsawBlock.canAttach` |
| W033 | 模板批量定向 · `orientTemplate` | 为整批水平坐标预合成镜像和旋转变换，仅变换坐标，不改方块状态。 | `StructureTemplate.transform` |
| W034 | 椭球按行栅格化 · `carveMask` | 由整数椭球截面直接置位行区间，半径限一至五百一十二格，不触碰世界。 | `WorldCarver.carveEllipsoid` |
| W035 | 矿脉冗余球剔除 · `visibleVeinSpheres` | 按半径递减处理整数矿脉球，先按轴排除再判严格包含，相切保留。 | `OreFeature.doPlace` |
| W036 | 房间外壳成批填充 · `roomShell` | 区分边界行与内部行按连续段填充模板数组，不代替事件驱动的放置。 | `StructurePiece.generateBox` |
| W037 | 结构影响核局部累积 · `structureInfluence` | 将有限半径的奇数方核裁剪到目标区域，逐行累积并保留中心顺序。 | `Beardifier.sampleVolume` |
| W038 | 模板对称方向去重 · `footprintSymmetries` | 用位掩码求八种旋转镜像的不同占地形状，限最大八格见方的二值平面，不判方块朝向。 | `StructureTemplate.calculateRelativePosition` |
| W039 | 模板标高可行区间 · `fittingOffsets` | 将各锚点上下限换算为统一偏移约束并求交，要求模板只作垂直平移。 | `JigsawPlacement.isStartTooCloseToWorldHeightLimits` |
| W040 | 地形接缝局部混合 · `seamLine` | 沿接缝移动左右边界，只累积半径内的逆平方权重，输入位置严格递增。 | `Blender.blendOffsetAndFactor` |

### 调用签名

~~~java
// W031
Cell[] structureCandidates(Rect area,int spacing,CellOffset source);
// W032
int[][] connectorCandidates(int[] targets,int[] facing,int[] names,int[] incoming);
// W033
int[] orientTemplate(int[] xz, int px,int pz,int turns,boolean mirrorX);
// W034
BitSet carveMask(int w,int h,int depth,int cx,int cz,int cy,int rx,int rz,int ry);
// W035
BitSet visibleVeinSpheres(Sphere[] balls);
// W036
int[] roomShell(int w,int h,int depth,int border,int inside);
// W037
double[] structureInfluence(int w,int h,Cell[] centers,int side,double[] kernel);
// W038
int footprintSymmetries(int side,long occupied);
// W039
Optional<HeightRange> fittingOffsets(int[] localY,int[] lower,int[] upper);
// W040
double[] seamLine(int length,int[] positions,double[] heights,int radius,double fallback);
~~~

## W041 – W050

| 编号 | 方向与方法 | 节省的工作与使用条件 | 参考入口 |
|---|---|---|---|
| W041 | 地形光照地平线扫描 · `sunlightMask` | 用有理斜率投影维护每行最高遮挡线，代替逐点回溯光线，仅用于沿横轴照射的地图绘图。 | `StarLightInterface.getSkyLightValue` |
| W042 | 直射天光衰减 · `skyColumns` | 按列自顶向下计算，光照归零即跳过余下部分。仅用于不含侧向补光的快照。 | `SkyStarLightEngine.tryPropagateSkylight` |
| W043 | 紧凑亮度合成 · `brightness` | 每轮读取两格光照并合并天光扣减与方块光强，不展开整张光照图。 | `StarLightInterface.getRawBrightness` |
| W044 | 跨边接缝候选 · `lightSeams` | 只比较两侧相邻面及各自的光损耗，筛选可能增亮的位置。降光和遮挡另判。 | `StarLightEngine.checkChunkEdge` |
| W045 | 光照变化位定位 · `changedLights` | 利用连续数组差异查找跳过相同字节串，精确标出变化的半字节位置。 | `SWMRNibbleArray.updateVisible` |
| W046 | 风暴时长批量查询 · `stormExposure` | 先把重复天气时段归并为不相交区间，再以累计时长求各查询的交集时长。 | `ServerLevel.prepareWeather` |
| W047 | 降水遮挡批量判定 · `uncoveredSamples` | 按需解析每列最高遮挡位，复用同柱阈值。限六十四层静态遮挡掩码。 | `ServerLevel.tickPrecipitation` |
| W048 | 周期环境刻积分 · `periodicTicks` | 将完整周期和跨界余段分开计算，适合固定循环的环境预览，不预测随机天气。 | `ServerLevel.tickTime` |
| W049 | 积雪变化合成 · `snowHistory` | 把相同降雪与融雪历史合成为一次有界平移，限各列共享增减量的模拟图。 | `SnowAndFreezeFeature.place` |
| W050 | 世界边界路径裁剪 · `borderPaths` | 求线段参数区间并丢弃边界外部分，仅用于地图绘图，闭边界不替代移动判定。 | `WorldBorder.isWithinBounds` |

### 调用签名

~~~java
// W041
BitSet sunlightMask(int w,int h,int[] heights,int rise,int run);
// W042
byte[] skyColumns(int columns,int depth,byte[] absorption);
// W043
byte[] brightness(byte[] blocks,byte[] sky,int dark);
// W044
BitSet lightSeams(byte[] first,byte[] second,byte[] enterFirst,byte[] enterSecond);
// W045
BitSet changedLights(byte[] before,byte[] after);
// W046
long[] stormExposure(Span[] events,Span[] queries);
// W047
BitSet uncoveredSamples(long[] opaque,int[] columns,int[] y);
// W048
long[] periodicTicks(boolean[] pattern,long[] begins,long[] lengths);
// W049
int[] snowHistory(int[] initial,int[] changes,int maximum);
// W050
Segment[] borderPaths(Segment[] paths,double minX,double minZ,double maxX,double maxZ);
~~~
