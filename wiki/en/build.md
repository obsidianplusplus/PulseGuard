# Build and verification
[简体中文](../zh-CN/build.md) · [English](../en/build.md)

Use the PulseGuard directory in the source archive as the project root. Requirements are JDK 25, Gradle 9.9.4 and Python 3.10 or later. Tests use JUnit and MockBukkit. The first build needs Maven Central and PaperMC. Normal installation only requires the compiled JARs.

## Build commands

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

- `build/libs/PulseGuard-7.1.0.jar` is the plugin and offline tool. `build/libs/PulseGuard-Core-7.0.0.jar` is optional. Packaging verifies the pinned digests of ASM, ASM Tree and ASM Analysis 9.9.1 from the Gradle cache and relocates them into a private namespace. The BSD notice is included.
- `verify/check.py` verifies pinned API and compilation dependencies and compares the plugin class by class. It does not check running worlds. Different compiler or dependency versions can affect fingerprints.
- `verify/build_wiki.py` turns paired Markdown files into one bilingual HTML file. Keep matching file names, heading levels and order across translations. Page order comes from `wiki/order.txt`.

## Reviewing Core changes

`src/core` contains the transformer and input/output fingerprints. Maintainers can use `verify/Inspect.java` to analyze local Paper core classes after reviewing the targeted code. `verify/Linkage.java` loads the listed classes in a separate JVM. This requires a legally obtained, verified Paper runtime and dependencies. The API or launcher alone is insufficient. No Minecraft, Paper server or other plugin artifacts are distributed.

`evidence/core` lists classes, methods, enum or event types, and JVM results for each build. Review control flow, locals, exceptions, stack maps, dynamic listeners and class loaders. Repeat tests with real plugin combinations. Changing fingerprints alone is insufficient to qualify a new build.

## Project scope and attribution

The plugin, Core, offline tool and Wiki can be inspected independently. They use [Java Instrumentation](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/package-summary.html), the [Paper API](https://jd.papermc.io/paper/) and [ASM](https://asm.ow2.io/). Synthetic test classes are excluded from the release JARs. This is an independent project with no official affiliation to Mojang, Microsoft or PaperMC.

## Synchronize Markdown and verify outputs

Edit the paired wiki pages, run both documentation scripts and check README, REFERENCE, OPERATIONS, TECHNICAL, CHANGELOG and their translations. README contains all topics. The handbooks collect relevant subsets. The source archive includes file-level references in evidence/research.tsv. See [allocation experiments](performance.md).

## Replaying implementation checks

Set `PAPER_CP` to a matching Paper implementation, API and runtime dependency classpath. This Unix-like shell example compares two binary outputs in a temporary directory. Windows uses a semicolon as classpath separator. Compare within a single build and dependency set.

~~~sh
probe_dir=$(mktemp -d)
javac -proc:none --release 21 -cp "$PAPER_CP" -d "$probe_dir" verify/CodecProbe.java verify/TestPaths.java
java -Xverify:all -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/plain.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/core.bin"
cmp "$probe_dir/plain.bin" "$probe_dir/core.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-7.0.0.jar -cp "$probe_dir:$PAPER_CP" TestPaths
~~~

`CodecProbe` should move from `packet=0 chunk=0` to `packet=4 chunk=2`. `TestPaths` should show 12 checks and one path transformation. Run it again without the agent as well. See [geometry checks](collision.md) for `GeometryProbe` and [timing and allocation](performance.md) for `Costs` and `Workload`. On Windows run `verify/hopperwire/Compare.ps1 -PaperClasspath $env:PAPER_CP -CoreJar build/libs/PulseGuard-Core-7.0.0.jar`. Separate JVMs compare digests using in-memory blocks and containers without a world.

In `evidence/core` see `.check` for linkage, `.probe` for binary comparisons, `.paths` for node checks, `.cost` for timings and `*-hopper.compare` for the inventory and dust fixtures. These programs run separately from the plugin.

## Auditing the 51 entries

`verify/check_directions.py` checks 51 unique IDs in both Wiki languages and READMEs, deduplicates the inspected sites by ID and checks JVM linkage counts per build. Plugin tests cover P01–P03, P05 and P06 through merge order, pregeneration coordinates and resume points, cancellation and slot reuse, decorations and player rotation. The script verifies consistency of recorded evidence. Repeating bytecode checks requires matching server classes.

| Program | Isolated runtime class comparisons |
|---|---|
| `MobProbe` | 101,365 cases at each endpoint. See [entities](mob7.md) for inputs and mocked world state |
| `ProbeWorld` | 12 groups including 80,000 biome coordinates. W12 is absent on the old endpoint. See [world](world7.md) |
| `NetworkProbe` | 2,048 views, 195 ASCII cases, 131,072 enum cases and 512 NBT groups per endpoint. Another 65,536 rectangles on the newer one. See [network](network7.md) |
| `FoundationProbe` | 945 cuboids, 150,000 numeric and color inputs, 10,000 text cases, 5,000 queue cases and 5,806 weighted tickets, among others. Map pixels use synthetic tests. See [foundations](foundation7.md) |

Check the transformation counters as well as the matching outputs in `evidence/core/*-MobProbe.compare`, `*-ProbeWorld.compare` and `*.probe`. These checks did not start the Paper main loop. See [measurements](performance.md) for `MethodCosts` parameters, warmup and raw samples.

### Static caller inspection

Use the project's ASM 9.9.1 dependency. In Bash set `ASM_JAR` to the ASM core library, `PAPER_IMPL` to the verified implementation JAR and `API_ID` to the api field in `evidence/core/release-report.json`. The program only parses bytes. Counts group overloads by name and may include interface dispatch that never executes. Reflection and external plugin calls are absent.

~~~sh
javac -proc:none --release 21 -cp "$ASM_JAR" -d build/probe verify/Callers.java
java -cp "build/probe:$ASM_JAR" Callers "$PAPER_IMPL" "evidence/core/$API_ID.txt"
~~~

## Offline verification for 7.1

`gradle verifyCompute` runs all four groups. `gradle verifyExample` compiles the example and compares 800 seeded inputs with the fallback. Service tests also cover bad settings, mismatches, registration, removal and rejection across 200 methods after close. Use `build/libs/PulseGuard-Checks-7.1.0.jar` offline only. The optional example is in `build/examples`. Keep the verifier outside plugins.

`evidence/compute/catalog.tsv` records 200 IDs, methods, both languages and reference methods. Edit the kernels and tests first, then run `python verify/generate_compute.py` and `python verify/build_compute_pages.py` before rebuilding the books. Repeat the measurements below from a built source checkout. On Windows use a semicolon for classpath separation.

~~~sh
java -ea -Xmx384m -jar build/libs/PulseGuard-Checks-7.1.0.jar build/libs/PulseGuard-7.1.0.jar M002,E017,W003,N014
java -ea -Xms384m -Xmx384m -cp "build/libs/PulseGuard-7.1.0.jar:build/libs/PulseGuard-Checks-7.1.0.jar" io.pulseguard.lab.WorldBench
~~~
