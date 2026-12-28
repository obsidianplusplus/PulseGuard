# 区块准备与传送
[简体中文](../zh-CN/travel.md) · [English](../en/travel.md)

几位管理员同时前往同一处已生成的据点时，PulseGuard 会合并尚未完成的目标区块读取。其他插件也可以接入这个接口。它只处理明确提交的请求，原版 `/tp`、其他插件已有的传送和[预生成](chunks.md)各自照常运行。

P03 在第 65 个调用者尝试加入时先移除已完成或取消的等待者。只剩已取消的调用者时，保留在途读取供后来者加入。完成或超时后如仍无人等待，就不再读取世界、区块和边界状态。原有 64 个有效等待者的上限保持不变。

## 传送到已有地点

需要 `pulseguard.admin` 权限，由玩家本人在游戏中执行。下面的示例将自己的脚部放在 Y 为 90 的方块中心。请替换为事先核对过的目标。

```text
/pulse travel world -310 90 509
```

- 参数是已加载的世界名和三个整数**方块坐标**。可使用带命名空间的世界键。命令不接受其他玩家作为目标。
- 等待期间保持不动。每 tick 核对当前会话、权限、生存状态、世界及位置。移动、退出、死亡或失去权限会取消请求，转头不会。同一 tick 内离开又返回原位置可能无法察觉。
- 目标区块必须已经生成。读取时传入 `gen=false`。如果目标不存在，命令会放弃，不会尝试在周围寻找替代位置。传送成功后，周围区块仍按正常视距规则加载或生成。

### 落点检查

脚部和头部的方块都必须是空气，脚下须是明确允许的完整地面，例如石头、泥土、黑曜石或常见木板。岩浆块、台阶、液体和未列入的地面会被拒绝。整个目标方块要在世界边界内，高度也要合法。睡眠、骑乘、载客、身高超过 2 格或宽度超过 1 格时取消。

确认目标区块仍然加载后，主线程在本次检查中调用一次原生传送，保留当前朝向，原因设为 `COMMAND`。其他插件仍可以取消或更改传送事件。以上检查无法排除附近敌对生物、机关或随后发生的变化。

## 怎样合并读取

共享键由世界 UUID、区块 X、区块 Z 组成。坐标相同但世界不同的请求相互独立。正在读取时，新调用方只增加一个独立的等待结果。如果没有在途请求且目标已加载，接口直接返回 `READY`。其余情况才向 Paper 提交异步读取。

| 数量限制 | 默认行为 |
|---|---|
| 32 个不同的在途目标 | 相同目标仍可加入已有请求，直到该目标的等待名额用完 |
| 同一目标 64 个调用方 | 包含第一个请求。单个等待结果取消后，名额在整组结束时释放 |
| 从首次提交起 200 tick | 新加入者共享原截止时间。超时会结束本组等待，底层读取可能仍在继续 |
| 32 项管理员传送 | 同一玩家最多有 1 项待处理传送 |

插件不长期缓存区块，也不持有强加载票据。`READY` 只代表检查当时可用。卸载世界或停用插件会清理相应请求，不会强制取消由 Paper 管理的工作。

## 接入其他插件

### 声明依赖

把 PulseGuard JAR 作为仅编译依赖，例如在调用方 Gradle 工程的 `dependencies` 中加入 `compileOnly files('libs/PulseGuard-7.0.0.jar')`。运行时让服务端加载独立的 PulseGuard 插件，避免把它的类打入调用方 JAR。调用方的 `plugin.yml` 声明加载顺序。

```yaml
depend: [PulseGuard]
```

### 在主线程发起请求

把下面的方法放进调用方的 `JavaPlugin` 子类，在 Paper 主线程调用。示例接收方块坐标，通过算术右移转换为区块坐标，兼容负数。回调只记录结果，真实业务仍需复核玩家、权限和具体目的地。

```java
private void prepare(org.bukkit.World world, int blockX, int blockZ) {
    var pulse = org.bukkit.plugin.java.JavaPlugin.getPlugin(
        io.pulseguard.PulseGuard.class);
    var id = world.getUID();
    int cx = blockX >> 4;
    int cz = blockZ >> 4;

    pulse.chunks().prepare(world, cx, cz).thenAccept(result -> {
        if (!isEnabled()) return;
        if (result != io.pulseguard.ChunkBroker.Result.READY) {
            getLogger().fine("Chunk request ended with " + result);
            return;
        }
        var current = org.bukkit.Bukkit.getWorld(id);
        if (current == null || !current.isChunkLoaded(cx, cz)) return;
        getLogger().fine("Chunk ready " + cx + ", " + cz);
    });
}
```

`prepare` 在主线程以外调用会抛出 `IllegalStateException`。立即命中或拒绝时，`thenAccept` 可能在当前调用中执行。上例的异步读取完成后，结果由服务器主线程分发。请保持回调简短，避免阻塞 I/O，禁止在主线程等待 `get()` 或 `join()`。每次调用都有独立的 future，取消自己的等待不会取消同组其他调用方。

### 处理返回值

| 结果 | 含义与处理 |
|---|---|
| `READY` | 目标区块当时可用。操作前复核世界和加载状态 |
| `UNAVAILABLE` | 没有可用区块。核对是否已经生成，或是否刚好被卸载 |
| `OUTSIDE` | 区块超出支持范围或与世界边界不相交。接口只检查区块相交，调用方须自行检查具体方块 |
| `BUSY` | 在途目标或等待名额用完。稍后重试，避免循环提交 |
| `TIMEOUT` | 该组在截止时间仍未就绪。检查磁盘与服务器负载 |
| `UNLOADED` | 世界无效、已替换或正在卸载。重新获取有效世界 |
| `FAILED` | 读取异常或返回错误坐标。检查服务端日志和目标 |
| `CLOSED` | 插件已关闭。停止提交新任务 |

## 检验合并效果

用 `/pulse status` 的“区块准备”行对比测试前后的在途数、已加载命中、异步提交、合并、满载拒绝和超时。选择一个已生成但当前未加载的区块，在首个读取完成前连续发起请求。若目标已在内存中，增加的会是已加载命中。

在 `ChunkBrokerTest` 的模拟中，同一目标的 64 个请求共提交 1 次 Paper API 调用，每个调用方都收到 `READY`。Paper 自身也可能合并底层操作，因此不能由提交次数推算物理磁盘读取次数或 TPS 增益。

[返回首页](home.md) · [查看配置](config.md)
