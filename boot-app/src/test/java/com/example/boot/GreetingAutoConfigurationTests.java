package com.example.boot;

import com.example.starter.GreetingService;
import com.example.starter.autoconfigure.GreetingAutoConfiguration;
import com.example.starter.properties.GreetingProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 自定义 Starter 的自动装配测试。
 *
 * <p><b>为什么用 {@code ApplicationContextRunner}：</b></p>
 * <ul>
 *   <li>不启动完整 Spring Boot 应用（不启动 Web 容器），速度快；</li>
 *   <li>可以精确控制自动配置类、用户配置类与属性，验证条件装配的每个分支；</li>
 *   <li>这是 Spring Boot 官方测试自动配置的标准做法。</li>
 * </ul>
 *
 * <p>{@code @AutoConfigurations} 会像真实应用一样走一遍
 * "AutoConfiguration.imports → 条件评估 → Bean 注册"的完整链路，
 * 而不是直接 {@code new} 自动配置类，所以能真正验证自动装配机制。</p>
 */
class GreetingAutoConfigurationTests {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(GreetingAutoConfiguration.class));

    @Test
    void 应该创建默认的GreetingService() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(GreetingService.class);
            assertThat(context.getBean(GreetingService.class).greet("Spring"))
                    .isEqualTo("Hello, Spring!");
        });
    }

    @Test
    void 应该绑定配置属性() {
        contextRunner
                .withPropertyValues("demo.greeting.prefix=你好", "demo.greeting.suffix=！")
                .run(context -> {
                    GreetingProperties properties = context.getBean(GreetingProperties.class);
                    assertThat(properties.getPrefix()).isEqualTo("你好");
                    assertThat(properties.getSuffix()).isEqualTo("！");
                    assertThat(context.getBean(GreetingService.class).greet("世界"))
                            .isEqualTo("你好, 世界！");
                });
    }

    @Test
    void enabled为false时不应该装配() {
        contextRunner
                .withPropertyValues("demo.greeting.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(GreetingService.class));
    }

    @Test
    void 用户自定义Bean时应该退让() {
        // 验证 @ConditionalOnMissingBean 的作用：
        // 用户提供了自己的 GreetingService，自动配置应当退让
        contextRunner
                .withUserConfiguration(UserProvidedGreetingConfiguration.class)
                .run(context -> {
                    assertThat(context).hasSingleBean(GreetingService.class);
                    assertThat(context.getBean(GreetingService.class).greet("x"))
                            .isEqualTo("user-provided");
                });
    }

    @Test
    void 应该绑定列表类型的配置() {
        contextRunner
                .withPropertyValues("demo.greeting.names[0]=A", "demo.greeting.names[1]=B")
                .run(context -> {
                    GreetingProperties properties = context.getBean(GreetingProperties.class);
                    assertThat(properties.getNames()).containsExactly("A", "B");
                });
    }

    /**
     * 用户自定义配置：提供自己的 GreetingService Bean。
     */
    @Configuration(proxyBeanMethods = false)
    static class UserProvidedGreetingConfiguration {

        @org.springframework.context.annotation.Bean
        GreetingService greetingService(GreetingProperties properties) {
            return new GreetingService(properties) {
                @Override
                public String greet(String name) {
                    return "user-provided";
                }
            };
        }
    }
}
