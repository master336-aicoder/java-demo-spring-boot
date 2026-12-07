package com.example.boot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 应用级配置属性。
 *
 * <p><b>两种注册配置属性的方式：</b></p>
 * <ol>
 *   <li>本类：{@code @Component} + {@code @ConfigurationProperties}，
 *       适合应用内部的配置类；</li>
 *   <li>Starter 中：{@code @EnableConfigurationProperties(Xxx.class)}，
 *       由自动配置类触发注册，适合对外暴露的 Starter 属性。</li>
 * </ol>
 *
 * <p><b>注意：</b>{@code @ConfigurationProperties} 默认要求前缀合法（ kebab-case），
 * 且属性名需与配置文件的层级对应：{@code app.lifecycle.injected-value}
 * → {@code app.lifecycle.injected-value}。</p>
 */
@Component
@ConfigurationProperties(prefix = "app.lifecycle")
public class AppLifecycleProperties {

    /**
     * 用于演示 setter 注入的普通字符串。
     */
    private String injectedValue = "default-injected-value";

    public String getInjectedValue() {
        return injectedValue;
    }

    public void setInjectedValue(String injectedValue) {
        this.injectedValue = injectedValue;
    }
}
