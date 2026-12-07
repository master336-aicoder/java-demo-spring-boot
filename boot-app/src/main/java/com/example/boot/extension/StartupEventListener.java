package com.example.boot.extension;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationFailedEvent;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.boot.context.event.ApplicationStartingEvent;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 监听 Spring Boot 启动全流程事件的监听器。
 *
 * <p><b>Spring Boot 的启动事件序列</b>（源码 {@code SpringApplication.run} 中依次发布）：</p>
 * <ol>
 *   <li>{@link ApplicationStartingEvent} —— run() 一开始，环境还没准备好；</li>
 *   <li>{@code ApplicationEnvironmentPreparedEvent} —— Environment 已就绪，
 *       但容器还没创建；</li>
 *   <li>{@code ApplicationContextInitializedEvent} —— 容器已创建，
 *       但 Bean 定义还没加载；</li>
 *   <li>{@code ApplicationPreparedEvent} —— 上下文已 refresh，
 *       Bean 定义加载完毕，但单例还没实例化；</li>
 *   <li>{@link ApplicationStartedEvent} —— 上下文已 refresh，
 *       单例已实例化，但 Runner 还没执行；</li>
 *   <li>{@link ContextRefreshedEvent} —— 上下文 refresh 完成；</li>
 *   <li>{@link ApplicationReadyEvent} —— 应用"就绪"，Runner 已执行完毕，
 *       这是接受外部流量的信号；</li>
 *   <li>{@code ApplicationFailedEvent} —— 启动失败时发布。</li>
 * </ol>
 *
 * <p><b>时机选择：</b>业务代码应该放在 {@link ApplicationReadyEvent}，
 * 而不是 {@code ContextRefreshedEvent}。前者保证 Runner 已执行完、
 * Web 容器已完全启动。</p>
 *
 * <p><b>★ 一个必须注意的陷阱（实测发现）：</b>本类<b>没有</b>加 {@code @Component}，
 * 而是通过 {@code application.addListeners(...)} 显式注册。
 * 如果同时加上 {@code @Component}，监听器会被注册两次
 * （一次来自组件扫描，一次来自 addListeners），
 * 导致<b>每个事件被打印两遍</b>。这类"重复注册"问题在生产中很常见：
 * 一个监听器被执行两次，可能导致重复的副作用。</p>
 */
public class StartupEventListener implements ApplicationListener<ApplicationEvent>, Ordered {

    private static final Logger log = LoggerFactory.getLogger(StartupEventListener.class);

    private static final long START = System.currentTimeMillis();

    @Override
    public void onApplicationEvent(ApplicationEvent event) {
        long cost = System.currentTimeMillis() - START;
        String detail = describe(event);

        if (event instanceof ApplicationFailedEvent failed) {
            log.error("[启动事件] ApplicationFailedEvent  cost={}ms  {}",
                    cost, detail, failed.getException());
        } else {
            log.info("[启动事件] {}  cost={}ms  {}", event.getClass().getSimpleName(), cost, detail);
        }
    }

    /**
     * 提取事件中的关键信息，便于观察启动过程。
     */
    private String describe(ApplicationEvent event) {
        if (event instanceof ApplicationStartingEvent) {
            return "run() 开始，SpringApplication 已创建，Environment 未就绪";
        }
        if (event instanceof org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent e) {
            org.springframework.core.env.ConfigurableEnvironment env = e.getEnvironment();
            return "Environment 就绪，activeProfiles=" + java.util.Arrays.toString(env.getActiveProfiles())
                    + ", propertySources=" + env.getPropertySources().size();
        }
        if (event instanceof org.springframework.boot.context.event.ApplicationContextInitializedEvent e) {
            return "容器已创建: " + e.getApplicationContext().getClass().getSimpleName()
                    + ", Bean 定义数=" + e.getApplicationContext().getBeanDefinitionCount();
        }
        if (event instanceof org.springframework.boot.context.event.ApplicationPreparedEvent e) {
            return "上下文已 refresh，Bean 定义数=" + e.getApplicationContext().getBeanDefinitionCount()
                    + "，但单例尚未全部实例化";
        }
        if (event instanceof ApplicationStartedEvent) {
            return "单例已实例化完毕，Runner 即将执行";
        }
        if (event instanceof org.springframework.boot.web.context.WebServerInitializedEvent) {
            return "Web 服务器已初始化（Tomcat 已就绪，开始接受请求）";
        }
        if (event instanceof ContextRefreshedEvent e) {
            return "上下文 refresh 完成: " + e.getApplicationContext().getDisplayName();
        }
        if (event instanceof ApplicationReadyEvent e) {
            return "应用就绪，Runner 已执行完毕，可以接受外部流量";
        }
        if (event instanceof ContextClosedEvent) {
            return "上下文关闭";
        }
        return "";
    }

    /**
     * 监听器顺序：越小越先收到事件。
     */
    @Override
    public int getOrder() {
        return 0;
    }
}
