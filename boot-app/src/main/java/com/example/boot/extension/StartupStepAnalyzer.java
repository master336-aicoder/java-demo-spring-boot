package com.example.boot.extension;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;
import org.springframework.boot.context.metrics.buffering.StartupTimeline;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 启动耗时分析器。
 *
 * <p><b>原理：</b>Spring Framework 6 / Spring Boot 3.x 引入
 * {@link org.springframework.core.metrics.ApplicationStartup} 抽象，
 * 在容器 refresh 的关键节点调用 {@code start(name)} 开启一个"步骤"，
 * 用完调用 {@link org.springframework.core.metrics.StartupStep#end()} 结束，
 * 由实现类负责记录每个阶段的耗时。</p>
 *
 * <p>Boot 自带 {@link BufferingApplicationStartup}（包路径
 * {@code org.springframework.boot.context.metrics.buffering}），
 * 它把数据缓存在内存中，可以配合 actuator 的 {@code /actuator/startup} 端点暴露。</p>
 *
 * <p><b>★ 一个必须注意的时机问题（实测踩坑）：</b>
 * {@code ApplicationStartup} 必须在 {@code SpringApplication.run()} <b>之前</b>
 * 通过 {@code application.setApplicationStartup(...)} 设置，
 * 因为容器 refresh 过程中的启动步骤采集发生在容器创建阶段，
 * 那时组件扫描还没发生。</p>
 * <p>因此：把"采集器"做成 {@code @Component} 是<b>无效的</b>——
 * 它的 {@code start()} 根本不会被 Boot 调用。
 * 正确做法是在 {@code BootApplication} 中创建 {@code BufferingApplicationStartup}
 * 实例并持有引用，应用启动后再 dump 出来（见 {@code BootApplication#main}）。</p>
 */
@Component
public class StartupStepAnalyzer {

    private static final Logger log = LoggerFactory.getLogger(StartupStepAnalyzer.class);

    /**
     * 打印启动耗时明细。
     *
     * @param timeline Boot 在启动过程中采集到的时间线
     */
    public void dump(StartupTimeline timeline) {
        if (timeline == null) {
            log.warn("启动耗时数据不可用");
            return;
        }
        List<StartupTimeline.TimelineEvent> events = timeline.getEvents();
        log.info("========== 启动阶段耗时明细（Boot 内置 BufferingApplicationStartup 采集）==========");
        events.stream()
                .filter(e -> e.getDuration() != null)
                .sorted((a, b) -> Long.compare(b.getDuration().toMillis(), a.getDuration().toMillis()))
                .limit(15)
                .forEach(e -> log.info("  {} ms  |  {}", e.getDuration().toMillis(),
                        e.getStartupStep().getName()));
        log.info("总计 {} 个启动阶段，采集时间点 {}", events.size(), timeline.getStartTime());
    }
}
