package io.pulseguard;
import java.util.List;
/** The startup component publishes only aggregate counters, never keeps plugin references. */
final class CoreInfo {
    static List<String> lines(){
        if(!"7.0.0".equals(System.getProperty("pulseguard.core.version")))
            return List.of("未检测到 PulseGuard Core 7.0.0。普通插件可独立运行。");
        return List.of("Core 7.0.0 · 已输出优化类 "+n("classes")+" · 指纹不符 "+n("skip")+" · 转换异常 "+n("errors"),
                "只读枚举循环 "+n("loops")+" 处 · 无监听事件捷径 "+n("guards")+" 处",
                "水平遍历 "+n("planes")+" 处 · 对象哈希 "+n("scalar")+" 处 · 短路查询 "+n("streams")+" 处",
                "AI "+n("ai")+" · 寻路 "+n("path")+" · 碰撞 "+n("collision")+" · 漏斗 "+n("hopper")+" · 红石 "+n("wire")+" · 区块 "+n("chunk")+" · 网络 "+n("packet"),
                "基础与调度 "+n("foundation")+" · 世界生成与光照 "+n("world")+" · 生物与容器 "+n("mob")+" · 网络与 NBT "+n("network"),
                "启动排除组 ["+System.getProperty("pulseguard.core.disabled","")+"] · 保留原类 "+n("excluded"),
                "以上为类加载时的处理点数，不代表运行次数或节省的耗时。");
    }
    private static int n(String key){return Integer.getInteger("pulseguard.core."+key,0);}
}
