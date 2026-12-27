# Build and verification
[简体中文](../zh-CN/build.md) · [English](../en/build.md)

Use the PulseGuard directory in the source archive as the project root. Requirements are JDK 25, Gradle 9.9.4 and Python 3.10 or later. Tests use JUnit and MockBukkit. The first build needs Maven Central and PaperMC. Normal installation only requires the compiled JARs.

## Build commands

~~~sh
gradle clean test jar coreClasses
python verify/pack_core.py
python verify/check.py --jar build/libs/PulseGuard-6.0.0.jar
python verify/build_wiki.py wiki Wiki.html
python verify/build_readme.py wiki .
~~~

- `build/libs/PulseGuard-6.0.0.jar` is the plugin and offline tool. `build/libs/PulseGuard-Core-6.0.0.jar` is optional. Packaging verifies the pinned digests of ASM, ASM Tree and ASM Analysis 9.9.1 from the Gradle cache and relocates them into a private namespace. The BSD notice is included.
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
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-6.0.0.jar -cp "$probe_dir:$PAPER_CP" CodecProbe "$probe_dir/core.bin"
cmp "$probe_dir/plain.bin" "$probe_dir/core.bin"
java -Xverify:all -javaagent:build/libs/PulseGuard-Core-6.0.0.jar -cp "$probe_dir:$PAPER_CP" TestPaths
~~~

`CodecProbe` should move from `packet=0 chunk=0` to `packet=4 chunk=2`. `TestPaths` should show 12 checks and one path transformation. Run it again without the agent as well. See [geometry checks](collision.md) for `GeometryProbe` and [timing and allocation](performance.md) for `Costs` and `Workload`. On Windows run `verify/hopperwire/Compare.ps1 -PaperClasspath $env:PAPER_CP -CoreJar build/libs/PulseGuard-Core-6.0.0.jar`. Separate JVMs compare digests using in-memory blocks and containers without a world.

In `evidence/core` see `.check` for linkage, `.probe` for binary comparisons, `.paths` for node checks, `.cost` for timings and `hopperwire.txt` for the inventory and dust fixtures. These programs run separately from the plugin.
