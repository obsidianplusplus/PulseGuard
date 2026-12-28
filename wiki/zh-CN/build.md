# 从源码构建与复核
[简体中文](../zh-CN/build.md) · [English](../en/build.md)

源码包内的 PulseGuard 目录是工程根目录。使用 JDK 25、Gradle 9.9.4、Python 3.10 或更高版本。测试使用 JUnit 与 MockBukkit。首次构建需要访问 Maven Central 和 PaperMC。日常安装只需要已构建的 JAR。

## 构建命令

~~~sh
gradle clean test jar coreClasses verifyExample
python verify/pack_core.py
python verify/check.py --jar build/libs/PulseGuard-7.1.0.jar
python verify/generate_compute.py --check
python verify/build_compute_pages.py --check
python verify/build_wiki.py wiki Wiki.html
python verify/build_readme.py wiki .
python verify/check_directions.py
~~~

- `build/libs/PulseGuard-7.1.0.jar` 为插件和离线工具。`build/libs/PulseGuard-Core-7.0.0.jar` 为可选组件。打包程序对 Gradle 缓存的 ASM、ASM Tree 和 ASM Analysis 9.9.1 三个 JAR 核对固定摘要，再重定位到私有包名。BSD 许可随 Core 提供。
- `verify/check.py` 校验固定 Paper API 和编译依赖，逐类对照主插件。它不验证运行中的世界。更换编译器或依赖后，类指纹可能变化。
- `verify/build_wiki.py` 从成对的 Markdown 文件生成两种语言共用的 HTML。同一页面的文件名、标题层级和次序须对应。`wiki/order.txt` 定义页面顺序。

## Core 变更审核

`src/core` 保存转换器和输入、输出指纹。`verify/Inspect.java` 用于维护者在审查目标代码后对本地 Paper 核心类做变更点分析，`verify/Linkage.java` 在独立 JVM 里加载列出的类。需使用合法取得、已核对的 Paper 运行类和依赖，不能只传入 API JAR 或启动器。工程未分发 Minecraft、Paper 服务端或其他插件。

`evidence/core` 包含各构建类、方法、枚举或事件类型清单和 JVM 验证结果。审核时应逐一核对控制流、局部变量、异常与栈映射、动态监听器和类加载器，并重新做真实插件组合对照。新增构建不能只更新摘要就视为通过。

## 内容与项目边界

普通插件、Core、离线工具和 Wiki 都可独立检查。使用 [Java Instrumentation](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/package-summary.html)、[Paper API](https://jd.papermc.io/paper/) 及 [ASM](https://asm.ow2.io/)。测试中生成的模拟类不进入发行 JAR。此项目为独立工具，与 Mojang、Microsoft 或 PaperMC 无官方隶属关系。

## 同步 Markdown 与复核清单

以 wiki 子目录中的成对页面为准。运行上述两个文档脚本后，重新检查 README、REFERENCE、OPERATIONS、TECHNICAL、CHANGELOG 和英文副本。主 README 包含所有主题，单册仅选取对应章节。源码中的 evidence/research.tsv 提供文件级研究出处。微基准见[性能实验](performance.md)。

## 重放真实类对照

准备与目标版本一致的服务端实际类、API 和运行依赖，将其类路径设为 `PAPER_CP`。下例使用类 Unix shell，在临时目录生成两个二进制结果并逐字节对照。Windows 的类路径分隔符改用分号。请使用同一构建和依赖比较。

~~~sh
probe_dir=$(mktemp -d)
javac -proc:none --release 21 -cp "$PAPER_CP" -d "$probe_dir" verify/CodecProbe.java verify/TestPaths.java
java -Xverify:all -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/plain.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/core.bin"
cmp "$probe_dir/plain.bin" "$probe_dir/core.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" TestPaths
~~~

`CodecProbe` 应从 `packet=0 chunk=0` 变为 `packet=4 chunk=2`，`TestPaths` 对应 12 项检查与一项路径转换。还应去掉启动参数单独运行一次 `TestPaths`。`GeometryProbe` 见[碰撞实验](collision.md)，`Costs` 与 `Workload` 见[计时和分配](performance.md)。Windows 可运行 `verify/hopperwire/Compare.ps1 -PaperClasspath $env:PAPER_CP -CoreJar build/libs/PulseGuard-Core-7.0.0.jar`。它启动独立进程并比较两份结果摘要，测试中使用内存方块和容器，不加载世界。

源码包 `evidence/core` 中的 `.check` 为类链接结果，`.probe` 为二进制对比摘要，`.paths` 为节点检查，`.cost` 为计时，`*-hopper.compare` 为漏斗与红石夹具结果。测试程序不随插件执行。

## 复核 51 项清单

`verify/check_directions.py` 校验中英文 Wiki 与 README 的 51 个唯一编号，再把各构建的检查清单按编号去重，并与 JVM 类加载记录交叉核对。P01–P03、P05、P06 走普通插件的测试，用例覆盖掉落合并顺序、预生成坐标与断点、共享读取的取消与回收、装饰状态和玩家轮询。此脚本检查记录的一致性，重新验证字节码需要对应服务端类。

| 程序 | 真实实现类的独立对照范围 |
|---|---|
| `MobProbe` | 在两个端点分别对照 101,365 项，具体输入与模拟世界边界见[实体篇](mob7.md) |
| `ProbeWorld` | 12 组场景，含 80,000 个生物群系坐标。旧端点没有 W12 转换，见[世界篇](world7.md) |
| `NetworkProbe` | 各 2,048 组视野、195 项 ASCII、131,072 项枚举与 512 组 NBT。另对新版检查 65,536 个矩形，见[网络篇](network7.md) |
| `FoundationProbe` | 945 个长方体、150,000 组数值和颜色、10,000 组文本、5,000 组队列、5,806 个权重票号等。地图像素依赖模拟测试，见[基础篇](foundation7.md) |

核对 `evidence/core/*-MobProbe.compare`、`*-ProbeWorld.compare` 和 `*.probe` 时，除输出相同外还需确认计数器确实记录了转换。真实类对照未运行 Paper 主循环。`MethodCosts` 的参数、预热和原始计时见[性能实验](performance.md)。

### 静态调用复核

使用项目依赖中的 ASM 9.9.1。在 Bash 中将 `ASM_JAR` 设为 asm 核心库，`PAPER_IMPL` 设为已核验的运行实现 JAR，`API_ID` 设为 `evidence/core/release-report.json` 中的 api 字段。程序只解析输入字节，不启动服务器。统计合并了同名重载，可能包含不会实际执行的接口分派，也无法发现反射及外部插件调用。

~~~sh
javac -proc:none --release 21 -cp "$ASM_JAR" -d build/probe verify/Callers.java
java -cp "build/probe:$ASM_JAR" Callers "$PAPER_IMPL" "evidence/core/$API_ID.txt"
~~~

## 7.1 的离线验证

`gradle verifyCompute` 运行四组算法对照。`gradle verifyExample` 编译示例并在 800 份固定输入上比较示例与回退分支。服务测试还覆盖错误参数、版本不匹配、注册、注销和关闭后 200 个入口的拒绝路径。`build/libs/PulseGuard-Checks-7.1.0.jar` 仅供离线使用。可选示例生成在 `build/examples`。不要复制验证器到插件目录。

`evidence/compute/catalog.tsv` 提供 200 个编号、方法、两种语言和参考方法。更新时先改各组算法和测试，运行 `python verify/generate_compute.py` 与 `python verify/build_compute_pages.py`，再构建手册。重新计时可在源码目录运行下面的命令。Windows 类路径改用分号。

~~~sh
java -ea -Xmx384m -jar build/libs/PulseGuard-Checks-7.1.0.jar build/libs/PulseGuard-7.1.0.jar M002,E017,W003,N014
java -ea -Xms384m -Xmx384m -cp "build/libs/PulseGuard-7.1.0.jar:build/libs/PulseGuard-Checks-7.1.0.jar" io.pulseguard.lab.WorldBench
~~~
