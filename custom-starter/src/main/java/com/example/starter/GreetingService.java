package com.example.starter;

import com.example.starter.properties.GreetingProperties;

/**
 * Starter 提供的核心业务 Bean。
 *
 * <p>这是一个"普通"的 POJO，不依赖 Spring 容器 API，
 * 因此可以被任意方式创建（new），易于单元测试。</p>
 */
public class GreetingService {

    private final GreetingProperties properties;

    public GreetingService(GreetingProperties properties) {
        this.properties = properties;
    }

    /**
     * 生成问候语。
     */
    public String greet(String name) {
        return properties.getPrefix() + ", " + name + properties.getSuffix();
    }

    /**
     * 生成全部问候语。
     */
    public java.util.List<String> greetAll() {
        return properties.getNames().stream().map(this::greet).toList();
    }

    public GreetingProperties getProperties() {
        return properties;
    }
}
