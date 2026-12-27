package io.pulseguard;

import java.util.*;
import java.util.function.ToDoubleFunction;

/** Built exclusively from immutable data after leaving the server thread. */
final class LocalReport {
    static String escape(String s) {
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
                .replace("\"","&quot;").replace("'","&#39;");
    }
    static String render(Map<String,List<String>> groups,List<Vitals.Point> stats,String time) {
        StringBuilder b=new StringBuilder("""
            <!DOCTYPE html><html lang="zh-CN"><meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <meta http-equiv="Content-Security-Policy" content="default-src 'none';style-src 'unsafe-inline'">
            <title>PulseGuard · 性能记录</title>
            <style>
            *{box-sizing:border-box}body{margin:0;background:#eef3f5;color:#193343;font:15px/1.7 system-ui,"Microsoft YaHei",sans-serif}
            main{margin:auto;width:min(1260px,94%);padding:30px 0}header{background:#102f40;padding:30px;color:white;border-radius:15px}
            h1{font-size:32px;margin:5px 0}small{letter-spacing:1px;color:#8ee4cb}h2{font-size:18px;margin:0 0 10px}p{margin:4px 0;overflow-wrap:anywhere}
            article,section{margin-top:16px;background:white;border-radius:12px;padding:20px;border:1px solid #dce6e9}
            div.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,450px),1fr));gap:0 16px}
            .plot{color:#405f70}svg{width:100%;height:180px;display:block;background:#f7fafb;margin:14px 0}
            .scroll{max-height:500px;overflow:auto}table{border-collapse:collapse;min-width:920px;width:100%;text-align:right;font:14px/1.8 Consolas,monospace}
            td,th{padding:6px;border-bottom:1px solid #dce6e9}th{position:sticky;top:0;background:#e7eff4}
            .BUSY{color:#995704}.CRITICAL{color:#bd402e}.NORMAL{color:#087c68}
            </style><main><header><small>PULSEGUARD 2.0  /  PAPER</small><h1>服务器性能记录</h1>
            """);
        b.append(escape(time)).append(" · 本地快照 · 按服务器 tick 采样</header>");
        if(!stats.isEmpty()) {
            double scale=50;
            for(var p:stats)scale=Math.max(scale,Math.ceil(p.p99()/10)*10);
            b.append("<section class='plot'><h2>主线程耗时 · 最近 ").append(stats.size())
                    .append(" 个窗口</h2><b style='color:#058370'>平均</b>　<b style='color:#225bab'>P95</b>　<b style='color:#bd402e'>P99</b>")
                    .append("　纵轴 0 – ").append((long)scale).append(" ms　虚线为 50 ms")
                    .append("<svg viewBox='0 0 1000 170' preserveAspectRatio='none' role='img' aria-label='采样趋势'>");
            double y=165-160*50/scale;
            b.append("<path d='M0 ").append(y).append(" H1000' stroke='#7d8e9c' stroke-dasharray='6 6'/>");
            draw(b,stats,Vitals.Point::p99,"#bd402e",scale);
            draw(b,stats,Vitals.Point::p95,"#225bab",scale);
            draw(b,stats,Vitals.Point::mean,"#058370",scale);
            b.append("</svg>每 100 tick 采一次，耗时统计覆盖最近 200 tick。区块计数每 200 tick 更新。相邻样本有重叠。</section>");
        }
        b.append("<div class='grid'>");
        groups.forEach((name,lines)->{
            b.append("<article><h2>").append(escape(name)).append("</h2>");
            for(String l:lines)b.append("<p>").append(escape(l)).append("</p>");
            b.append("</article>");
        });
        b.append("</div><section><h2>采样明细 · 最新在前</h2><div class='scroll'><table><thead><tr>");
        for(String k:"Tick 档位 均值 P95 P99 峰值 超50ms 堆% GC毫秒 玩家 区块 载入 新建".split(" "))b.append("<th>").append(k).append("</th>");
        b.append("</tr></thead><tbody>");
        for(var p:stats.reversed()) {
            b.append(String.format(Locale.ROOT,"<tr><td>%d</td><td class='%s'>%s</td><td>%.2f</td><td>%.2f</td><td>%.2f</td><td>%.2f</td><td>%d</td><td>%d</td><td>%d</td><td>%d</td><td>%d</td><td>%d</td><td>%d</td></tr>",
                    p.tick(),escape(p.stage()),escape(p.stage()),p.mean(),p.p95(),p.p99(),p.max(),p.late(),p.heap(),p.gc(),p.players(),p.chunks(),p.loads(),p.created()));
        }
        return b.append("</tbody></table></div></section></main></html>").toString();
    }
    private static void draw(StringBuilder b,List<Vitals.Point> rows,ToDoubleFunction<Vitals.Point> fn,String color,double max) {
        b.append("<polyline fill='none' stroke-width='2.4' stroke-linecap='round' stroke='").append(color).append("' points='");
        for(int i=0;i<Math.max(2,rows.size());i++){
            double v=fn.applyAsDouble(rows.get(Math.min(i,rows.size()-1)));
            b.append(1000*i/Math.max(1,rows.size()-1)).append(',').append(165-160*v/max).append(' ');
        }
        b.append("'/>");
    }
}
