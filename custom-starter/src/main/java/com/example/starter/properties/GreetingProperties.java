package com.example.starter.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 自定义 Starter 的配置属性。
 *
 * <p><b>关键点 1：为什么用 {@code @ConfigurationProperties} 而不是 {@code @Value}：</b></p>
 * <ul>
 *   <li>{@code @ConfigurationProperties} 支持松散绑定（relaxed binding）：
 *       配置里写 {@code demo.greeting-prefix}、{@code demo.greetingPrefix}、
 *       环境变量 {@code DEMO_GREETING_PREFIX} 都能绑定到同一字段；</li>
 *   <li>支持复杂类型（List/Map/嵌套对象）、默认值、JSR-303 校验；</li>
 *   <li>配合 {@code spring-boot-configuration-processor} 可生成
 *       {@code META-INF/spring-configuration-metadata.json}，让 IDE 有补全提示。</li>
 * </ul>
 *
 * <p><b>关键点 2：类上不加 {@code @Component}：</b>
 * 在 Starter 里配置类由自动装配类通过
 * {@code @EnableConfigurationProperties(XxxProperties.class)} 触发注册，
 * 这样只有当自动装配条件满足时才会创建，语义更准确。</p>
 */
@ConfigurationProperties(prefix = "demo.greeting")
public class GreetingProperties {

    /**
     * 欢迎语前缀。
     */
    private String prefix = "Hello";

    /**
     * 欢迎语后缀。
     */
    private String suffix = "!";

    /**
     * 是否启用该 Starter 的功能。
     */
    private boolean enabled = true;

    /**
     * 参与轮询的问候名单。
     */
    private java.util.List<String> names = new java.util.ArrayList<>(java.util.List.of("world"));

    public String getPrefix() {
        return prefix;
    }

    public void setPrefix(String prefix) {
        this.prefix = prefix;
    }

    public String getSuffix() {
        return suffix;
    }

    public void setSuffix(String suffix) {
        this.suffix = suffix;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public java.util.List<String> getNames() {
        return names;
    }

    public void setNames(java.util.List<String> names) {
        this.names = names;
    }
}
