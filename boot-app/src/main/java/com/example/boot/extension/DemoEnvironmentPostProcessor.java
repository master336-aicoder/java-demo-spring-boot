package com.example.boot.extension;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.HashMap;
import java.util.Map;

/**
 * 环境后置处理器（EnvironmentPostProcessor）。
 *
 * <p><b>执行时机：</b>在 {@code prepareEnvironment()} 阶段，
 * 即 Environment 创建完成、{@code ApplicationEnvironmentPreparedEvent} 发布<b>之前</b>。</p>
 *
 * <p><b>能做什么：</b>修改 Environment —— 添加/替换 PropertySource、设置 Profile、
 * 改写配置值。这是"在配置加载阶段注入自定义配置"的标准位置，
 * 典型用途是：接入配置中心、注入启动期才知道的信息（如启动随机端口）。</p>
 *
 * <p><b>注册方式：</b>必须通过 {@code META-INF/spring.factories} 注册，
 * 键为 {@code org.springframework.boot.env.EnvironmentPostProcessor}。
 * Spring Boot 3.x 起也支持在 {@code META-INF/spring/...} 下用
 * {@code EnvironmentPostProcessor.imports} 声明，但 {@code spring.factories} 仍受支持。</p>
 */
public class DemoEnvironmentPostProcessor implements EnvironmentPostProcessor {

    /**
     * 自定义 PropertySource 的名称。名称越靠前（如以 {@code "boot-"} 开头）优先级越高。
     */
    private static final String PROPERTY_SOURCE_NAME = "demoEnvironmentPostProcessor";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> props = new HashMap<>();
        props.put("demo.env.post-processed", "true");
        props.put("demo.env.processed-by", DemoEnvironmentPostProcessor.class.getSimpleName());

        // 加到最前面 → 优先级最高，会覆盖 application.yml 中的同名配置
        environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, props));

        // ★ 这里必须用 System.out 而不是 log.info：
        //   EnvironmentPostProcessor 在 Environment 准备阶段执行，
        //   此时 Logback 的配置（logging.level.*）尚未生效，
        //   通过 SLF4J 打出的日志会被丢弃。
        //   Boot 自己解决这个问题的办法是 DeferredLogFactory（延迟日志），
        //   简单场景直接用 System.out 即可。
        System.out.println("[EnvironmentPostProcessor] 已注入 PropertySource '" + PROPERTY_SOURCE_NAME + "'，"
                + "当前 PropertySource 顺序: "
                + environment.getPropertySources().stream().map(ps -> ps.getName()).toList());
    }
}
